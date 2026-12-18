package com.example.ui.client

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pix
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PixConfig
import com.example.data.model.PixKeyType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.domain.LoanCalculator
import com.example.domain.LoanSimulation
import com.example.domain.PixKeyValidator
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FintechCard
import com.example.ui.components.HeroGradientCard
import com.example.ui.theme.PixMint300
import com.example.ui.theme.PixTeal500
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SimulatorScreen(
    profileState: UiState<UserProfile?>,
    pixConfig: PixConfig,
    isBusy: Boolean,
    onSubmitRequest: (
        profile: UserProfile,
        simulation: LoanSimulation,
        purpose: String,
        pixKeyType: PixKeyType,
        pixKey: String
    ) -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    val minAmount = pixConfig.minLoanAmount.coerceAtLeast(100.0)
    val maxAmount = pixConfig.maxLoanAmount.coerceAtLeast(minAmount + 500.0)
    val maxInst = pixConfig.maxInstallments.toInt().coerceIn(2, 48)

    var selectedAmount by remember(minAmount, maxAmount) {
        mutableDoubleStateOf(2000.0.coerceIn(minAmount, maxAmount))
    }
    var selectedInstallments by remember(maxInst) {
        mutableIntStateOf(6.coerceIn(1, maxInst))
    }
    var purpose by remember { mutableStateOf("Capital de giro / uso pessoal") }
    var pixKeyType by remember { mutableStateOf(PixKeyType.CPF) }
    var pixKey by remember { mutableStateOf("") }
    var showSchedule by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(profile?.pixKey, profile?.pixKeyType) {
        if (profile != null && pixKey.isBlank() && profile.pixKey.isNotBlank()) {
            pixKeyType = PixKeyType.fromRaw(profile.pixKeyType)
            pixKey = profile.pixKey
        }
    }

    val simulation = remember(selectedAmount, pixConfig.defaultMonthlyRate, selectedInstallments) {
        LoanCalculator.simulatePrice(
            principalAmount = selectedAmount,
            monthlyRatePercent = pixConfig.defaultMonthlyRate,
            installmentsCount = selectedInstallments
        )
    }

    val installmentOptions = remember(maxInst) {
        listOf(1, 3, 6, 9, 12, 18, 24, 36, 48).filter { it <= maxInst }
    }

    val quickAmounts = remember(minAmount, maxAmount) {
        listOf(500.0, 1000.0, 2000.0, 5000.0, 10000.0).filter { it in minAmount..maxAmount }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Simulation Result Hero
        item {
            HeroGradientCard {
                Column {
                    Text(
                        text = "Parcela estimada (Tabela Price)",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.75f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "${simulation.installmentsCount}x de ",
                            style = MaterialTheme.typography.headlineMedium,
                            color = PixMint300
                        )
                        Text(
                            text = LoanCalculator.formatBrl(simulation.installmentAmount),
                            style = MaterialTheme.typography.displayMedium,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Taxa nominal", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.65f))
                            Text(
                                "${LoanCalculator.formatPercent(simulation.monthlyRatePercent)} a.m.",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("CET Anual", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.65f))
                            Text(
                                "${LoanCalculator.formatPercent(simulation.cetAnnualPercent)} a.a.",
                                style = MaterialTheme.typography.titleSmall,
                                color = PixMint300
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Total a pagar", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.65f))
                            Text(
                                LoanCalculator.formatBrl(simulation.totalPayable),
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Amount Slider Card
        item {
            FintechCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Quanto você precisa?", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = LoanCalculator.formatBrl(selectedAmount),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Slider(
                        value = selectedAmount.toFloat(),
                        onValueChange = { raw ->
                            val step = 100.0
                            val rounded = (raw / step).roundToInt() * step
                            selectedAmount = rounded.coerceIn(minAmount, maxAmount)
                        },
                        valueRange = minAmount.toFloat()..maxAmount.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = PixTeal500,
                            activeTrackColor = PixTeal500
                        ),
                        modifier = Modifier.testTag("loan_amount_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(LoanCalculator.formatBrl(minAmount), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(LoanCalculator.formatBrl(maxAmount), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    if (quickAmounts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            quickAmounts.forEach { amt ->
                                FilterChip(
                                    selected = selectedAmount == amt,
                                    onClick = { selectedAmount = amt },
                                    label = { Text(LoanCalculator.formatBrl(amt).replace(",00", "")) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Em quantas parcelas?", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        installmentOptions.forEach { count ->
                            FilterChip(
                                selected = selectedInstallments == count,
                                onClick = { selectedInstallments = count },
                                label = { Text("${count}x") },
                                modifier = Modifier.testTag("installments_chip_$count")
                            )
                        }
                    }
                }
            }
        }

        // Transparency Breakdown Card
        item {
            FintechCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = null,
                            tint = PixTeal500,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Detalhamento e transparência (CET)", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    SummaryLine("Valor líquido via Pix", LoanCalculator.formatBrl(simulation.principalAmount))
                    SummaryLine("IOF estimado", LoanCalculator.formatBrl(simulation.iofEstimate))
                    SummaryLine("Juros totais estimados", LoanCalculator.formatBrl(simulation.totalInterest))
                    SummaryLine("Multa por atraso", "${LoanCalculator.formatPercent(pixConfig.lateFeePercent)} + ${LoanCalculator.formatPercent(pixConfig.dailyInterestPercent)}/dia")
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    SummaryLine(
                        "Total a pagar em ${simulation.installmentsCount}x",
                        LoanCalculator.formatBrl(simulation.totalPayable),
                        bold = true
                    )

                    TextButton(
                        onClick = { showSchedule = !showSchedule },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(if (showSchedule) "Ocultar parcelas" else "Ver cronograma de parcelas")
                        Icon(
                            if (showSchedule) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null
                        )
                    }

                    AnimatedVisibility(visible = showSchedule) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            simulation.schedule.forEach { inst ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                "${inst.number}/${simulation.installmentsCount} • ${LoanCalculator.formatDate(inst.dueDateMillis)}",
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                            Text(
                                                "Amort. ${LoanCalculator.formatBrl(inst.principalPart)} • Juros ${LoanCalculator.formatBrl(inst.interestPart)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            LoanCalculator.formatBrl(inst.amount),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Request Details & Borrower Pix Key
        item {
            FintechCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Pix, contentDescription = null, tint = PixTeal500, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Dados para recebimento via Pix", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = purpose,
                        onValueChange = { purpose = it.take(120) },
                        label = { Text("Finalidade do empréstimo") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("loan_purpose_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Tipo de chave Pix", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PixKeyType.entries.forEach { type ->
                            FilterChip(
                                selected = pixKeyType == type,
                                onClick = { pixKeyType = type; validationError = null },
                                label = { Text(type.label) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = pixKey,
                        onValueChange = { pixKey = it.take(100); validationError = null },
                        label = { Text("Sua chave Pix (${pixKeyType.label})") },
                        placeholder = { Text(pixKeyType.hint) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("borrower_pix_key_input")
                    )

                    validationError?.let {
                        Spacer(modifier = Modifier.height(10.dp))
                        ErrorBanner(it)
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            val activeProfile = profile
                            if (activeProfile == null) {
                                validationError = "Aguarde o carregamento do seu perfil."
                                return@Button
                            }
                            if (purpose.trim().isEmpty()) {
                                validationError = "Informe a finalidade do empréstimo."
                                return@Button
                            }
                            val keyErr = PixKeyValidator.validate(pixKeyType, pixKey)
                            if (keyErr != null) {
                                validationError = keyErr
                                return@Button
                            }
                            validationError = null
                            onSubmitRequest(activeProfile, simulation, purpose, pixKeyType, pixKey)
                        },
                        enabled = !isBusy && profile != null,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PixTeal500,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("submit_loan_request_button")
                    ) {
                        Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isBusy) "Enviando solicitação..." else "Solicitar ${LoanCalculator.formatBrl(selectedAmount)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun SummaryLine(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
