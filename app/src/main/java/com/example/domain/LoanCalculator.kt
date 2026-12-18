package com.example.domain

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToLong

data class SimulatedInstallment(
    val number: Int,
    val dueDateMillis: Long,
    val amount: Double,
    val principalPart: Double,
    val interestPart: Double,
    val remainingBalance: Double
)

data class LoanSimulation(
    val principalAmount: Double,
    val monthlyRatePercent: Double,
    val installmentsCount: Int,
    val iofEstimate: Double,
    val installmentAmount: Double,
    val totalInterest: Double,
    val totalPayable: Double,
    val cetAnnualPercent: Double,
    val schedule: List<SimulatedInstallment>
)

object LoanCalculator {

    private val brLocale = Locale("pt", "BR")
    private val currencyFormatter: NumberFormat
        get() = NumberFormat.getCurrencyInstance(brLocale)

    fun formatBrl(amount: Double): String = currencyFormatter.format(amount)

    fun formatPercent(percent: Double): String =
        String.format(brLocale, "%.2f%%", percent)

    fun formatDate(millis: Long): String {
        if (millis <= 0L) return "—"
        return SimpleDateFormat("dd/MM/yyyy", brLocale).format(Date(millis))
    }

    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return "—"
        return SimpleDateFormat("dd/MM/yyyy HH:mm", brLocale).format(Date(millis))
    }

    /**
     * Calcula simulação completa pelo sistema Tabela Price com transparência
     * de IOF estimado e CET anual equivalente.
     */
    fun simulatePrice(
        principalAmount: Double,
        monthlyRatePercent: Double,
        installmentsCount: Int,
        startDateMillis: Long = System.currentTimeMillis()
    ): LoanSimulation {
        val principal = principalAmount.coerceAtLeast(50.0)
        val n = installmentsCount.coerceIn(1, 48)
        val i = (monthlyRatePercent.coerceAtLeast(0.0)) / 100.0

        // IOF estimado simplificado (PF): 0,38% fixo + 0,0082%/dia (teto 365 dias)
        val approxDays = (n * 30).coerceAtMost(365)
        val iof = round2(principal * (0.0038 + 0.000082 * approxDays))
        val financedAmount = principal + iof

        val pmt = if (i <= 0.0) {
            round2(financedAmount / n)
        } else {
            val factor = (1.0 + i).pow(n)
            round2(financedAmount * (i * factor) / (factor - 1.0))
        }

        val schedule = mutableListOf<SimulatedInstallment>()
        var balance = financedAmount
        val calendar = Calendar.getInstance().apply { timeInMillis = startDateMillis }

        for (month in 1..n) {
            calendar.add(Calendar.DAY_OF_YEAR, 30)
            val interestPart = round2(balance * i)
            val principalPart = if (month == n) {
                round2(balance)
            } else {
                round2((pmt - interestPart).coerceAtLeast(0.0))
            }
            val actualAmount = if (month == n) round2(principalPart + interestPart) else pmt
            balance = round2((balance - principalPart).coerceAtLeast(0.0))

            schedule.add(
                SimulatedInstallment(
                    number = month,
                    dueDateMillis = calendar.timeInMillis,
                    amount = actualAmount,
                    principalPart = principalPart,
                    interestPart = interestPart,
                    remainingBalance = balance
                )
            )
        }

        val totalPayable = round2(schedule.sumOf { it.amount })
        val totalInterest = round2((totalPayable - principal).coerceAtLeast(0.0))
        val monthlyCet = computeMonthlyIrr(principal, schedule.map { it.amount })
        val cetAnnualPercent = round2(((1.0 + monthlyCet).pow(12) - 1.0) * 100.0)

        return LoanSimulation(
            principalAmount = round2(principal),
            monthlyRatePercent = round2(monthlyRatePercent),
            installmentsCount = n,
            iofEstimate = iof,
            installmentAmount = pmt,
            totalInterest = totalInterest,
            totalPayable = totalPayable,
            cetAnnualPercent = cetAnnualPercent,
            schedule = schedule
        )
    }

    /**
     * Newton-Raphson para calcular taxa mensal efetiva (CET mensal) considerando o valor líquido recebido.
     */
    private fun computeMonthlyIrr(netReceived: Double, cashFlows: List<Double>): Double {
        if (netReceived <= 0.0 || cashFlows.isEmpty()) return 0.0
        var rate = 0.03
        repeat(40) {
            var npv = -netReceived
            var dNpv = 0.0
            cashFlows.forEachIndexed { idx, cf ->
                val t = idx + 1
                val denom = (1.0 + rate).pow(t)
                npv += cf / denom
                dNpv -= (t * cf) / ((1.0 + rate).pow(t + 1))
            }
            if (kotlin.math.abs(dNpv) < 1e-10) return rate.coerceAtLeast(0.0)
            val next = rate - npv / dNpv
            if (kotlin.math.abs(next - rate) < 1e-7) return next.coerceAtLeast(0.0)
            rate = next.coerceIn(0.0, 2.0)
        }
        return rate.coerceAtLeast(0.0)
    }

    fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0
}
