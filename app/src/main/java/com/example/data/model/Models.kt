package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AppMode {
    CLIENT,
    ADMIN
}

enum class PixKeyType(val label: String, val hint: String) {
    CPF("CPF", "000.000.000-00"),
    CNPJ("CNPJ", "00.000.000/0001-00"),
    EMAIL("E-mail", "seu@email.com"),
    PHONE("Celular", "+5511999999999"),
    RANDOM("Aleatória", "Chave EVP (UUID)");

    companion object {
        fun fromRaw(raw: String?): PixKeyType =
            entries.firstOrNull { it.name == raw } ?: CPF
    }
}

enum class LoanStatus(val label: String) {
    PENDING("Em análise"),
    APPROVED("Aprovado"),
    ACTIVE("Ativo"),
    PAID_OFF("Quitado"),
    REJECTED("Recusado"),
    CANCELLED("Cancelado");

    companion object {
        fun fromRaw(raw: String?): LoanStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class InstallmentStatus(val label: String) {
    PENDING("A vencer"),
    AWAITING_CONFIRMATION("Aguardando baixa"),
    PAID("Paga"),
    OVERDUE("Em atraso");

    companion object {
        fun fromRaw(raw: String?): InstallmentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PixPaymentStatus(val label: String) {
    AWAITING_CONFIRMATION("Aguardando confirmação"),
    CONFIRMED("Confirmado"),
    REJECTED("Recusado");

    companion object {
        fun fromRaw(raw: String?): PixPaymentStatus =
            entries.firstOrNull { it.name == raw } ?: AWAITING_CONFIRMATION
    }
}

enum class PixPaymentDirection(val label: String) {
    REPAYMENT("Recebimento de parcela"),
    DISBURSEMENT("Liberação via Pix");

    companion object {
        fun fromRaw(raw: String?): PixPaymentDirection =
            entries.firstOrNull { it.name == raw } ?: REPAYMENT
    }
}

enum class PspMode(val label: String) {
    STATIC_EMV("EMV Pix Direto (Conciliação Manual)"),
    WEBHOOK_READY("Pronto para PSP/Webhook");

    companion object {
        fun fromRaw(raw: String?): PspMode =
            entries.firstOrNull { it.name == raw } ?: STATIC_EMV
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val cpf: String = "",
    val phone: String = "",
    val pixKeyType: String = PixKeyType.CPF.name,
    val pixKey: String = "",
    val monthlyIncome: Double = 0.0,
    val creditLimit: Double = 5000.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PixConfig(
    @DocumentId val id: String = "",
    val companyName: String = "CredPix Financeira",
    val pixKeyType: String = PixKeyType.EMAIL.name,
    val pixKey: String = "recebimentos@credpix.com.br",
    val merchantName: String = "CREDPIX FINANCEIRA",
    val merchantCity: String = "SAO PAULO",
    val defaultMonthlyRate: Double = 2.99,
    val lateFeePercent: Double = 2.0,
    val dailyInterestPercent: Double = 0.033,
    val minLoanAmount: Double = 200.0,
    val maxLoanAmount: Double = 25000.0,
    val maxInstallments: Long = 24L,
    val pspMode: String = PspMode.STATIC_EMV.name,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Loan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val borrowerName: String = "",
    val borrowerEmail: String = "",
    val borrowerCpf: String = "",
    val borrowerPixKeyType: String = PixKeyType.CPF.name,
    val borrowerPixKey: String = "",
    val principalAmount: Double = 0.0,
    val interestRateMonthly: Double = 2.99,
    val installmentsCount: Long = 1L,
    val installmentAmount: Double = 0.0,
    val totalPayable: Double = 0.0,
    val totalPaid: Double = 0.0,
    val paidInstallments: Long = 0L,
    val cetAnnualPercent: Double = 0.0,
    val purpose: String = "",
    val status: String = LoanStatus.PENDING.name,
    val disbursementTxId: String = "",
    val adminNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: LoanStatus get() = LoanStatus.fromRaw(status)
    val pixKeyTypeEnum: PixKeyType get() = PixKeyType.fromRaw(borrowerPixKeyType)
}

@Keep
@IgnoreExtraProperties
data class Installment(
    @DocumentId val id: String = "",
    val loanId: String = "",
    val userId: String = "",
    val borrowerName: String = "",
    val number: Long = 1L,
    val totalCount: Long = 1L,
    val dueDateMillis: Long = 0L,
    val amount: Double = 0.0,
    val principalPart: Double = 0.0,
    val interestPart: Double = 0.0,
    val paidAmount: Double = 0.0,
    val status: String = InstallmentStatus.PENDING.name,
    val pixTxId: String = "",
    val pixPayload: String = "",
    val paymentReference: String = "",
    val paidAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: InstallmentStatus
        get() {
            val parsed = InstallmentStatus.fromRaw(status)
            return if (parsed == InstallmentStatus.PENDING &&
                dueDateMillis > 0L &&
                dueDateMillis < System.currentTimeMillis()
            ) {
                InstallmentStatus.OVERDUE
            } else {
                parsed
            }
        }
}

@Keep
@IgnoreExtraProperties
data class PixPayment(
    @DocumentId val id: String = "",
    val loanId: String = "",
    val installmentId: String = "",
    val installmentNumber: Long = 0L,
    val userId: String = "",
    val borrowerName: String = "",
    val amount: Double = 0.0,
    val pixTxId: String = "",
    val pixPayload: String = "",
    val e2eReference: String = "",
    val direction: String = PixPaymentDirection.REPAYMENT.name,
    val status: String = PixPaymentStatus.AWAITING_CONFIRMATION.name,
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: PixPaymentStatus get() = PixPaymentStatus.fromRaw(status)
    val directionEnum: PixPaymentDirection get() = PixPaymentDirection.fromRaw(direction)
}

object AdminConfig {
    const val PRIMARY_ADMIN_EMAIL = "igordapop2020@gmail.com"
}
