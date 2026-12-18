package com.example.data.repository

import com.example.data.model.AdminConfig
import com.example.data.model.Installment
import com.example.data.model.InstallmentStatus
import com.example.data.model.Loan
import com.example.data.model.LoanStatus
import com.example.data.model.PixConfig
import com.example.data.model.PixKeyType
import com.example.data.model.PixPayment
import com.example.data.model.PixPaymentDirection
import com.example.data.model.PixPaymentStatus
import com.example.data.model.PspMode
import com.example.data.model.UserProfile
import com.example.domain.LoanCalculator
import com.example.domain.LoanSimulation
import com.example.domain.PixBrCodeGenerator
import com.example.domain.PixKeyValidator
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CredPixRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Usuário precisa estar autenticado com Google.")

    private fun isCurrentUserPrimaryAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(AdminConfig.PRIMARY_ADMIN_EMAIL, ignoreCase = true) &&
            user.isEmailVerified
    }

    suspend fun checkIsAdmin(userId: String): Boolean {
        if (isCurrentUserPrimaryAdmin()) return true
        return try {
            val doc = db.collection("admins").document(userId).get().await()
            doc.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/$userId")
            false
        }
    }

    suspend fun ensureUserProfileExists(
        userId: String,
        displayName: String,
        email: String
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Usuário autenticado divergente." }
            val ref = db.collection("users").document(userId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to userId,
                    "displayName" to displayName.trim().ifBlank { "Cliente CredPix" }.take(80),
                    "email" to email.trim().ifBlank { "cliente@credpix.local" }.take(120),
                    "cpf" to "",
                    "phone" to "",
                    "pixKeyType" to PixKeyType.CPF.name,
                    "pixKey" to "",
                    "monthlyIncome" to 0.0,
                    "creditLimit" to 5000.0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snap ->
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.GET, "users/$userId", userId)
                throw error
            }

    fun observeAllUsers(): Flow<List<UserProfile>> =
        db.collection("users")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.displayName.lowercase() }
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.LIST, "users", auth.currentUser?.uid)
                throw error
            }

    suspend fun updateOwnProfile(
        displayName: String,
        cpf: String,
        phone: String,
        pixKeyType: PixKeyType,
        pixKey: String,
        monthlyIncome: Double
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "users/$uid"
        return try {
            val verifiedUid = requireUserId()
            require(displayName.trim().isNotEmpty()) { "Informe seu nome completo." }
            val normalizedKey = if (pixKey.isNotBlank()) {
                PixKeyValidator.normalizeForPayload(pixKeyType, pixKey)
            } else ""
            val payload = mapOf<String, Any>(
                "displayName" to displayName.trim().take(80),
                "cpf" to cpf.filter { it.isDigit() }.take(14),
                "phone" to phone.trim().take(20),
                "pixKeyType" to pixKeyType.name,
                "pixKey" to normalizedKey.take(100),
                "monthlyIncome" to monthlyIncome.coerceIn(0.0, 10_000_000.0),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(verifiedUid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateClientLimit(clientUserId: String, newLimit: Double): Result<Unit> {
        val docPath = "users/$clientUserId"
        return try {
            requireUserId()
            require(newLimit in 0.0..500_000.0) { "Limite deve estar entre R$ 0 e R$ 500.000." }
            db.collection("users").document(clientUserId).update(
                mapOf(
                    "creditLimit" to LoanCalculator.round2(newLimit),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observePixConfig(): Flow<PixConfig> =
        db.collection("settings").document("pix_config")
            .snapshots()
            .map { snap ->
                snap.toObject(PixConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: PixConfig()
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.GET, "settings/pix_config", auth.currentUser?.uid)
                throw error
            }

    suspend fun savePixConfig(config: PixConfig): Result<Unit> {
        val docPath = "settings/pix_config"
        return try {
            val uid = requireUserId()
            require(config.pixKey.isNotBlank()) { "Informe a chave Pix recebedora." }
            require(config.minLoanAmount >= 50.0) { "Valor mínimo deve ser >= R$ 50." }
            require(config.maxLoanAmount >= config.minLoanAmount) { "Valor máximo deve ser >= mínimo." }
            val keyType = PixKeyType.fromRaw(config.pixKeyType)
            val normalizedKey = PixKeyValidator.normalizeForPayload(keyType, config.pixKey)

            val payload = mapOf<String, Any>(
                "companyName" to config.companyName.trim().ifBlank { "CredPix Financeira" }.take(60),
                "pixKeyType" to keyType.name,
                "pixKey" to normalizedKey.take(100),
                "merchantName" to config.merchantName.trim().ifBlank { "CREDPIX FINANCEIRA" }.take(25),
                "merchantCity" to config.merchantCity.trim().ifBlank { "SAO PAULO" }.take(15),
                "defaultMonthlyRate" to LoanCalculator.round2(config.defaultMonthlyRate.coerceIn(0.0, 25.0)),
                "lateFeePercent" to LoanCalculator.round2(config.lateFeePercent.coerceIn(0.0, 10.0)),
                "dailyInterestPercent" to config.dailyInterestPercent.coerceIn(0.0, 1.0),
                "minLoanAmount" to LoanCalculator.round2(config.minLoanAmount.coerceIn(50.0, 500_000.0)),
                "maxLoanAmount" to LoanCalculator.round2(config.maxLoanAmount.coerceIn(config.minLoanAmount, 500_000.0)),
                "maxInstallments" to config.maxInstallments.coerceIn(1L, 48L),
                "pspMode" to PspMode.fromRaw(config.pspMode).name,
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("settings").document("pix_config").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeMyLoans(userId: String): Flow<List<Loan>> =
        db.collection("loans")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Loan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.LIST, "loans", userId)
                throw error
            }

    fun observeAllLoans(): Flow<List<Loan>> =
        db.collection("loans")
            .snapshots()
            .map { snap ->
                snap.toObjects(Loan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.LIST, "loans", auth.currentUser?.uid)
                throw error
            }

    suspend fun createLoanRequest(
        profile: UserProfile,
        simulation: LoanSimulation,
        purpose: String,
        pixKeyType: PixKeyType,
        pixKey: String
    ): Result<String> {
        val colRef = db.collection("loans")
        val docRef = colRef.document()
        return try {
            val uid = requireUserId()
            val normalizedKey = PixKeyValidator.normalizeForPayload(pixKeyType, pixKey)
            val validationError = PixKeyValidator.validate(pixKeyType, pixKey)
            require(validationError == null) { validationError ?: "Chave Pix inválida." }
            require(purpose.trim().isNotEmpty()) { "Informe a finalidade do empréstimo." }

            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "borrowerName" to profile.displayName.trim().ifBlank { "Cliente CredPix" }.take(80),
                "borrowerEmail" to profile.email.trim().ifBlank { auth.currentUser?.email ?: "cliente@credpix.local" }.take(120),
                "borrowerCpf" to profile.cpf.take(14).ifBlank { null },
                "borrowerPixKeyType" to pixKeyType.name,
                "borrowerPixKey" to normalizedKey.take(100),
                "principalAmount" to simulation.principalAmount,
                "interestRateMonthly" to simulation.monthlyRatePercent,
                "installmentsCount" to simulation.installmentsCount.toLong(),
                "installmentAmount" to simulation.installmentAmount,
                "totalPayable" to simulation.totalPayable,
                "totalPaid" to 0.0,
                "paidInstallments" to 0L,
                "cetAnnualPercent" to simulation.cetAnnualPercent,
                "purpose" to purpose.trim().take(120),
                "status" to LoanStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun cancelPendingLoan(loanId: String): Result<Unit> {
        val docPath = "loans/$loanId"
        return try {
            requireUserId()
            db.collection("loans").document(loanId).update(
                mapOf(
                    "status" to LoanStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Aprova e ativa o empréstimo atomicamente: gera o cronograma de parcelas
     * com códigos EMVCo Pix BR Code (Copia e Cola) reais + registro de desembolso Pix.
     */
    suspend fun adminApproveAndActivateLoan(
        loan: Loan,
        pixConfig: PixConfig,
        disbursementTxId: String,
        adminNotes: String
    ): Result<Unit> {
        val docPath = "loans/${loan.id}"
        return try {
            requireUserId()
            val simulation = LoanCalculator.simulatePrice(
                principalAmount = loan.principalAmount,
                monthlyRatePercent = loan.interestRateMonthly,
                installmentsCount = loan.installmentsCount.toInt()
            )
            val txId = disbursementTxId.trim().ifBlank {
                PixBrCodeGenerator.buildDisbursementTxId(loan.id)
            }.take(64)

            val batch = db.batch()
            val loanRef = db.collection("loans").document(loan.id)

            val loanUpdate = mapOf<String, Any>(
                "status" to LoanStatus.ACTIVE.name,
                "disbursementTxId" to txId,
                "adminNotes" to adminNotes.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.update(loanRef, loanUpdate)

            simulation.schedule.forEach { simInst ->
                val instId = "inst_${simInst.number.toString().padStart(2, '0')}"
                val instRef = loanRef.collection("installments").document(instId)
                val pixTxId = PixBrCodeGenerator.buildTxId(loan.id, simInst.number)
                val brCode = PixBrCodeGenerator.generatePayload(
                    pixKey = pixConfig.pixKey,
                    merchantName = pixConfig.merchantName,
                    merchantCity = pixConfig.merchantCity,
                    amount = simInst.amount,
                    txId = pixTxId,
                    description = "Parcela ${simInst.number}/${loan.installmentsCount}"
                )
                val instPayload = mapOf<String, Any>(
                    "loanId" to loan.id,
                    "userId" to loan.userId,
                    "borrowerName" to loan.borrowerName.take(80),
                    "number" to simInst.number.toLong(),
                    "totalCount" to loan.installmentsCount,
                    "dueDateMillis" to simInst.dueDateMillis,
                    "amount" to simInst.amount,
                    "principalPart" to simInst.principalPart,
                    "interestPart" to simInst.interestPart,
                    "paidAmount" to 0.0,
                    "status" to InstallmentStatus.PENDING.name,
                    "pixTxId" to pixTxId,
                    "pixPayload" to brCode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(instRef, instPayload)
            }

            // Registra histórico de liberação Pix ao cliente
            val disbTxId = PixBrCodeGenerator.buildDisbursementTxId(loan.id)
            val disbPayload = PixBrCodeGenerator.generatePayload(
                pixKey = loan.borrowerPixKey,
                merchantName = loan.borrowerName,
                merchantCity = pixConfig.merchantCity,
                amount = loan.principalAmount,
                txId = disbTxId,
                description = "Liberacao emprestimo"
            )
            val paymentRef = db.collection("pix_payments").document("disb_${loan.id}")
            batch.set(
                paymentRef,
                mapOf<String, Any>(
                    "loanId" to loan.id,
                    "installmentId" to "disbursement",
                    "installmentNumber" to 0L,
                    "userId" to loan.userId,
                    "borrowerName" to loan.borrowerName.take(80),
                    "amount" to loan.principalAmount,
                    "pixTxId" to disbTxId.take(25),
                    "pixPayload" to disbPayload.take(512),
                    "e2eReference" to txId.take(100),
                    "direction" to PixPaymentDirection.DISBURSEMENT.name,
                    "status" to PixPaymentStatus.CONFIRMED.name,
                    "adminNote" to adminNotes.trim().ifBlank { "Empréstimo liberado via Pix." }.take(240),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminRejectLoan(loanId: String, reason: String): Result<Unit> {
        val docPath = "loans/$loanId"
        return try {
            requireUserId()
            db.collection("loans").document(loanId).update(
                mapOf(
                    "status" to LoanStatus.REJECTED.name,
                    "adminNotes" to reason.trim().ifBlank { "Não aprovado na análise de crédito." }.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeInstallments(loanId: String, asAdmin: Boolean, userId: String): Flow<List<Installment>> {
        val colRef = db.collection("loans").document(loanId).collection("installments")
        val query = if (asAdmin) colRef else colRef.whereEqualTo("userId", userId)
        return query.snapshots()
            .map { snap ->
                snap.toObjects(Installment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.number }
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.LIST, "loans/$loanId/installments", userId)
                throw error
            }
    }

    suspend fun notifyInstallmentPixPaid(
        installment: Installment,
        e2eReference: String
    ): Result<Unit> {
        val docPath = "loans/${installment.loanId}/installments/${installment.id}"
        return try {
            val uid = requireUserId()
            val cleanRef = e2eReference.trim().ifBlank { "Informado pelo cliente via app" }.take(100)
            val batch = db.batch()
            val instRef = db.collection("loans")
                .document(installment.loanId)
                .collection("installments")
                .document(installment.id)
            batch.update(
                instRef,
                mapOf(
                    "status" to InstallmentStatus.AWAITING_CONFIRMATION.name,
                    "paymentReference" to cleanRef,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val paymentRef = db.collection("pix_payments").document()
            batch.set(
                paymentRef,
                mapOf<String, Any>(
                    "loanId" to installment.loanId,
                    "installmentId" to installment.id,
                    "installmentNumber" to installment.number,
                    "userId" to uid,
                    "borrowerName" to installment.borrowerName.take(80),
                    "amount" to installment.amount,
                    "pixTxId" to installment.pixTxId.take(25),
                    "pixPayload" to installment.pixPayload.take(512),
                    "e2eReference" to cleanRef,
                    "direction" to PixPaymentDirection.REPAYMENT.name,
                    "status" to PixPaymentStatus.AWAITING_CONFIRMATION.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeMyPixPayments(userId: String): Flow<List<PixPayment>> =
        db.collection("pix_payments")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(PixPayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.LIST, "pix_payments", userId)
                throw error
            }

    fun observeAllPixPayments(): Flow<List<PixPayment>> =
        db.collection("pix_payments")
            .snapshots()
            .map { snap ->
                snap.toObjects(PixPayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.LIST, "pix_payments", auth.currentUser?.uid)
                throw error
            }

    /**
     * Admin confirma recebimento do Pix, dá baixa na parcela e recalcula o contrato
     * (quitando automaticamente quando todas as parcelas estiverem pagas).
     */
    suspend fun adminConfirmPixPayment(
        payment: PixPayment,
        loan: Loan,
        adminNote: String
    ): Result<Unit> {
        val docPath = "pix_payments/${payment.id}"
        return try {
            requireUserId()
            val batch = db.batch()
            val payRef = db.collection("pix_payments").document(payment.id)
            batch.update(
                payRef,
                mapOf(
                    "status" to PixPaymentStatus.CONFIRMED.name,
                    "adminNote" to adminNote.trim().ifBlank { "Recebimento Pix confirmado." }.take(240),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val instRef = db.collection("loans")
                .document(payment.loanId)
                .collection("installments")
                .document(payment.installmentId)
            batch.update(
                instRef,
                mapOf(
                    "status" to InstallmentStatus.PAID.name,
                    "paidAmount" to payment.amount,
                    "paidAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val newPaidCount = (loan.paidInstallments + 1L).coerceAtMost(loan.installmentsCount)
            val newTotalPaid = LoanCalculator.round2(loan.totalPaid + payment.amount)
            val newStatus = if (newPaidCount >= loan.installmentsCount) {
                LoanStatus.PAID_OFF.name
            } else {
                LoanStatus.ACTIVE.name
            }
            val loanRef = db.collection("loans").document(payment.loanId)
            batch.update(
                loanRef,
                mapOf(
                    "paidInstallments" to newPaidCount,
                    "totalPaid" to newTotalPaid,
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminRejectPixPayment(payment: PixPayment, reason: String): Result<Unit> {
        val docPath = "pix_payments/${payment.id}"
        return try {
            requireUserId()
            val batch = db.batch()
            val payRef = db.collection("pix_payments").document(payment.id)
            batch.update(
                payRef,
                mapOf(
                    "status" to PixPaymentStatus.REJECTED.name,
                    "adminNote" to reason.trim().ifBlank { "Pagamento não localizado no extrato." }.take(240),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val instRef = db.collection("loans")
                .document(payment.loanId)
                .collection("installments")
                .document(payment.installmentId)
            batch.update(
                instRef,
                mapOf(
                    "status" to InstallmentStatus.PENDING.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminMarkInstallmentPaidManually(loan: Loan, installment: Installment): Result<Unit> {
        val docPath = "loans/${loan.id}/installments/${installment.id}"
        return try {
            requireUserId()
            if (installment.statusEnum == InstallmentStatus.PAID) return Result.success(Unit)
            val batch = db.batch()
            val instRef = db.collection("loans")
                .document(loan.id)
                .collection("installments")
                .document(installment.id)
            batch.update(
                instRef,
                mapOf(
                    "status" to InstallmentStatus.PAID.name,
                    "paidAmount" to installment.amount,
                    "paidAtMillis" to System.currentTimeMillis(),
                    "paymentReference" to "Baixa manual admin",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val newPaidCount = (loan.paidInstallments + 1L).coerceAtMost(loan.installmentsCount)
            val newTotalPaid = LoanCalculator.round2(loan.totalPaid + installment.amount)
            val newStatus = if (newPaidCount >= loan.installmentsCount) {
                LoanStatus.PAID_OFF.name
            } else {
                LoanStatus.ACTIVE.name
            }
            batch.update(
                db.collection("loans").document(loan.id),
                mapOf(
                    "paidInstallments" to newPaidCount,
                    "totalPaid" to newTotalPaid,
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun logIfFirestoreError(
        error: Throwable,
        op: OperationType,
        path: String,
        expectedUid: String?
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception) ?: return
        if (expectedUid != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
