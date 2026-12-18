package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppMode
import com.example.data.model.Installment
import com.example.data.model.Loan
import com.example.data.model.PixConfig
import com.example.data.model.PixKeyType
import com.example.data.model.PixPayment
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.CredPixRepository
import com.example.data.repository.friendlyFirestoreMessage
import com.example.domain.LoanSimulation
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AdminAccessState(
    val isAdmin: Boolean = false,
    val checked: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class CredPixViewModel(
    private val repository: CredPixRepository,
    val currentUserId: String,
    userDisplayName: String,
    userEmail: String
) : ViewModel() {

    private val _adminAccess = MutableStateFlow(AdminAccessState())
    val adminAccess: StateFlow<AdminAccessState> = _adminAccess.asStateFlow()

    private val _appMode = MutableStateFlow(AppMode.CLIENT)
    val appMode: StateFlow<AppMode> = _appMode.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _selectedLoanId = MutableStateFlow<String?>(null)
    val selectedLoanId: StateFlow<String?> = _selectedLoanId.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfileExists(currentUserId, userDisplayName, userEmail)
            val isAdmin = repository.checkIsAdmin(currentUserId)
            _adminAccess.value = AdminAccessState(isAdmin = isAdmin, checked = true)
            if (isAdmin) {
                _appMode.value = AppMode.ADMIN
            }
        }
    }

    fun switchMode(mode: AppMode) {
        if (mode == AppMode.ADMIN && !_adminAccess.value.isAdmin) return
        _appMode.value = mode
        _selectedLoanId.value = null
    }

    fun selectLoan(loanId: String?) {
        _selectedLoanId.value = loanId
    }

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error -> handleStreamError("profile", error, ::emit) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val pixConfig: StateFlow<PixConfig> =
        repository.observePixConfig()
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Using default PixConfig", firestoreError ?: error)
                emit(PixConfig())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = PixConfig()
            )

    val myLoansState: StateFlow<UiState<List<Loan>>> =
        repository.observeMyLoans(currentUserId)
            .map<List<Loan>, UiState<List<Loan>>> { UiState.Success(it) }
            .catch { error -> handleStreamError("myLoans", error, ::emit) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val myPixPaymentsState: StateFlow<UiState<List<PixPayment>>> =
        repository.observeMyPixPayments(currentUserId)
            .map<List<PixPayment>, UiState<List<PixPayment>>> { UiState.Success(it) }
            .catch { error -> handleStreamError("myPixPayments", error, ::emit) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val adminLoansState: StateFlow<UiState<List<Loan>>> =
        _adminAccess
            .flatMapLatest { access ->
                if (!access.isAdmin) {
                    flowOf<UiState<List<Loan>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeAllLoans()
                        .map<List<Loan>, UiState<List<Loan>>> { UiState.Success(it) }
                        .catch { error -> handleStreamError("adminLoans", error, ::emit) }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val adminPixPaymentsState: StateFlow<UiState<List<PixPayment>>> =
        _adminAccess
            .flatMapLatest { access ->
                if (!access.isAdmin) {
                    flowOf<UiState<List<PixPayment>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeAllPixPayments()
                        .map<List<PixPayment>, UiState<List<PixPayment>>> { UiState.Success(it) }
                        .catch { error -> handleStreamError("adminPixPayments", error, ::emit) }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val adminClientsState: StateFlow<UiState<List<UserProfile>>> =
        _adminAccess
            .flatMapLatest { access ->
                if (!access.isAdmin) {
                    flowOf<UiState<List<UserProfile>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeAllUsers()
                        .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
                        .catch { error -> handleStreamError("adminClients", error, ::emit) }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val selectedLoanInstallmentsState: StateFlow<UiState<List<Installment>>> =
        _selectedLoanId
            .flatMapLatest { loanId ->
                if (loanId.isNullOrBlank()) {
                    flowOf<UiState<List<Installment>>>(UiState.Success(emptyList()))
                } else {
                    val asAdmin = _adminAccess.value.isAdmin && _appMode.value == AppMode.ADMIN
                    repository.observeInstallments(loanId, asAdmin, currentUserId)
                        .map<List<Installment>, UiState<List<Installment>>> { UiState.Success(it) }
                        .catch { error -> handleStreamError("installments", error, ::emit) }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Success(emptyList())
            )

    fun saveOwnProfile(
        displayName: String,
        cpf: String,
        phone: String,
        pixKeyType: PixKeyType,
        pixKey: String,
        monthlyIncome: Double,
        onDone: () -> Unit = {}
    ) = runAction(successMessage = "Perfil atualizado com sucesso!", onSuccess = { onDone() }) {
        repository.updateOwnProfile(displayName, cpf, phone, pixKeyType, pixKey, monthlyIncome)
    }

    fun submitLoanRequest(
        profile: UserProfile,
        simulation: LoanSimulation,
        purpose: String,
        pixKeyType: PixKeyType,
        pixKey: String,
        onDone: (String) -> Unit
    ) = runAction(successMessage = "Solicitação enviada para análise!", onSuccess = onDone) {
        repository.createLoanRequest(profile, simulation, purpose, pixKeyType, pixKey)
    }

    fun cancelLoan(loanId: String) =
        runAction(successMessage = "Solicitação cancelada.") {
            repository.cancelPendingLoan(loanId)
        }

    fun notifyPixPaid(installment: Installment, e2eReference: String, onDone: () -> Unit = {}) =
        runAction(
            successMessage = "Comprovante enviado! Aguardando confirmação do administrador.",
            onSuccess = { onDone() }
        ) {
            repository.notifyInstallmentPixPaid(installment, e2eReference)
        }

    fun approveLoan(
        loan: Loan,
        disbursementTxId: String,
        adminNotes: String,
        onDone: () -> Unit = {}
    ) = runAction(
        successMessage = "Empréstimo aprovado e parcelas Pix geradas!",
        onSuccess = { onDone() }
    ) {
        repository.adminApproveAndActivateLoan(loan, pixConfig.value, disbursementTxId, adminNotes)
    }

    fun rejectLoan(loanId: String, reason: String, onDone: () -> Unit = {}) =
        runAction(successMessage = "Solicitação recusada.", onSuccess = { onDone() }) {
            repository.adminRejectLoan(loanId, reason)
        }

    fun confirmPixPayment(payment: PixPayment, loan: Loan, note: String, onDone: () -> Unit = {}) =
        runAction(
            successMessage = "Pagamento Pix confirmado e parcela baixada!",
            onSuccess = { onDone() }
        ) {
            repository.adminConfirmPixPayment(payment, loan, note)
        }

    fun rejectPixPayment(payment: PixPayment, reason: String, onDone: () -> Unit = {}) =
        runAction(successMessage = "Notificação recusada. Parcela voltou para pendente.", onSuccess = { onDone() }) {
            repository.adminRejectPixPayment(payment, reason)
        }

    fun markInstallmentPaidManually(loan: Loan, installment: Installment) =
        runAction(successMessage = "Baixa manual realizada na parcela ${installment.number}!") {
            repository.adminMarkInstallmentPaidManually(loan, installment)
        }

    fun updateClientLimit(clientUserId: String, newLimit: Double, onDone: () -> Unit = {}) =
        runAction(successMessage = "Limite de crédito atualizado!", onSuccess = { onDone() }) {
            repository.adminUpdateClientLimit(clientUserId, newLimit)
        }

    fun savePixConfig(config: PixConfig, onDone: () -> Unit = {}) =
        runAction(successMessage = "Configurações Pix e taxas salvas!", onSuccess = { onDone() }) {
            repository.savePixConfig(config)
        }

    private fun <T> runAction(
        successMessage: String,
        onSuccess: (T) -> Unit = {},
        block: suspend () -> Result<T>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = block()
                result.onSuccess { value ->
                    _snackbarEvents.tryEmit(successMessage)
                    onSuccess(value)
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(friendlyFirestoreMessage(err))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarEvents.tryEmit(friendlyFirestoreMessage(e))
            } finally {
                _isBusy.value = false
            }
        }
    }

    private suspend fun <T> handleStreamError(
        label: String,
        error: Throwable,
        emit: suspend (UiState<T>) -> Unit
    ) {
        val firestoreError = unwrapFirestoreError(error)
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Stream error [$label]", root)
        emit(UiState.Error(friendlyFirestoreMessage(root)))
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private companion object {
        const val TAG = "CredPixVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
