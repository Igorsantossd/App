package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Pix
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pix
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.AppMode
import com.example.data.repository.CredPixRepository
import com.example.ui.admin.AdminClientsScreen
import com.example.ui.admin.AdminDashboardScreen
import com.example.ui.admin.AdminLoansScreen
import com.example.ui.admin.AdminPixScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutSafely
import com.example.ui.client.ClientHomeScreen
import com.example.ui.client.MyLoansScreen
import com.example.ui.client.ProfileScreen
import com.example.ui.client.SimulatorScreen
import com.example.ui.theme.CredPixTheme
import com.example.ui.theme.Emerald900
import com.example.ui.theme.Emerald950
import com.example.ui.theme.PixMint300
import com.example.ui.theme.PixTeal500
import com.example.ui.viewmodel.CredPixViewModel
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class ClientTab(
    val label: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Início", "CredPix", Icons.Rounded.Home, Icons.Outlined.Home),
    SIMULATOR("Simular", "Simular Empréstimo", Icons.Rounded.Calculate, Icons.Outlined.Calculate),
    LOANS("Contratos", "Meus Empréstimos", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    PROFILE("Perfil", "Meu Perfil & Pix", Icons.Rounded.Person, Icons.Outlined.Person)
}

private enum class AdminTab(
    val label: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("Painel", "Admin • Visão Geral", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    LOANS("Contratos", "Admin • Empréstimos", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    PIX("Pix", "Admin • Pix e Taxas", Icons.Rounded.Pix, Icons.Outlined.Pix),
    CLIENTS("Clientes", "Admin • Clientes", Icons.Rounded.Group, Icons.Outlined.Group)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val isFirebaseReady = try {
            FirebaseApp.getApps(this).isNotEmpty() || FirebaseApp.initializeApp(this) != null
        } catch (_: Exception) {
            false
        }
        setContent {
            CredPixTheme {
                AppRoot(isFirebaseReady = isFirebaseReady)
            }
        }
    }
}

@Composable
private fun AppRoot(isFirebaseReady: Boolean) {
    if (!isFirebaseReady) {
        FirebaseConfigMissingScreen()
        return
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedCredPixApp(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: "Cliente CredPix",
                userEmail = user.email ?: ""
            )
        }
    }
}

@Composable
private fun FirebaseConfigMissingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Emerald950)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Emerald900,
            modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Pix,
                    contentDescription = null,
                    tint = PixMint300,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = "Configuração Firebase ausente",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Este APK foi compilado sem o arquivo google-services.json. No GitHub, abra Settings → Secrets and variables → Actions, crie o secret GOOGLE_SERVICES_JSON com o conteúdo de app/google-services.json e gere o APK novamente.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Para ativar o login com Google, adicione também o secret DEBUG_KEYSTORE_BASE64 ou cadastre a impressão SHA-1 no Firebase.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PixMint300.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedCredPixApp(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: CredPixViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CredPixViewModel(
                    repository = CredPixRepository(db, Firebase.auth),
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail
                )
            }
        }
    )

    val adminAccess by viewModel.adminAccess.collectAsStateWithLifecycle()
    val appMode by viewModel.appMode.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val pixConfig by viewModel.pixConfig.collectAsStateWithLifecycle()
    val myLoansState by viewModel.myLoansState.collectAsStateWithLifecycle()
    val myPixPaymentsState by viewModel.myPixPaymentsState.collectAsStateWithLifecycle()
    val adminLoansState by viewModel.adminLoansState.collectAsStateWithLifecycle()
    val adminPixPaymentsState by viewModel.adminPixPaymentsState.collectAsStateWithLifecycle()
    val adminClientsState by viewModel.adminClientsState.collectAsStateWithLifecycle()
    val selectedLoanId by viewModel.selectedLoanId.collectAsStateWithLifecycle()
    val selectedInstallmentsState by viewModel.selectedLoanInstallmentsState.collectAsStateWithLifecycle()

    var clientTab by remember { mutableStateOf(ClientTab.HOME) }
    var adminTab by remember { mutableStateOf(AdminTab.DASHBOARD) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Predictive back handling for secondary tabs
    BackHandler(
        enabled = (appMode == AppMode.CLIENT && clientTab != ClientTab.HOME) ||
            (appMode == AppMode.ADMIN && adminTab != AdminTab.DASHBOARD)
    ) {
        if (appMode == AppMode.CLIENT) {
            clientTab = ClientTab.HOME
        } else {
            adminTab = AdminTab.DASHBOARD
        }
        viewModel.selectLoan(null)
    }

    val topTitle = if (appMode == AppMode.ADMIN) adminTab.title else clientTab.title

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (appMode == AppMode.ADMIN) Icons.Rounded.AdminPanelSettings else Icons.Rounded.Pix,
                                contentDescription = null,
                                tint = PixTeal500,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = topTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    actions = {
                        if (adminAccess.isAdmin) {
                            Surface(
                                onClick = {
                                    viewModel.switchMode(
                                        if (appMode == AppMode.ADMIN) AppMode.CLIENT else AppMode.ADMIN
                                    )
                                },
                                shape = RoundedCornerShape(100.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .testTag("mode_switch_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapHoriz,
                                        contentDescription = "Alternar modo Admin e Cliente",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (appMode == AppMode.ADMIN) "Visão Cliente" else "Área Admin",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        if (appMode == AppMode.ADMIN) {
                            AdminTab.entries.forEach { tab ->
                                val selected = adminTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { adminTab = tab; viewModel.selectLoan(null) },
                                    icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_admin_${tab.name.lowercase()}")
                                )
                            }
                        } else {
                            ClientTab.entries.forEach { tab ->
                                val selected = clientTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { clientTab = tab; viewModel.selectLoan(null) },
                                    icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_client_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        if (appMode == AppMode.ADMIN) {
                            AdminTab.entries.forEach { tab ->
                                val selected = adminTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { adminTab = tab; viewModel.selectLoan(null) },
                                    icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                                    label = { Text(tab.label) }
                                )
                            }
                        } else {
                            ClientTab.entries.forEach { tab ->
                                val selected = clientTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { clientTab = tab; viewModel.selectLoan(null) },
                                    icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                        if (appMode == AppMode.ADMIN) {
                            when (adminTab) {
                                AdminTab.DASHBOARD -> AdminDashboardScreen(
                                    loansState = adminLoansState,
                                    pixPaymentsState = adminPixPaymentsState,
                                    clientsState = adminClientsState,
                                    pixConfig = pixConfig,
                                    onOpenLoansQueue = { adminTab = AdminTab.LOANS },
                                    onOpenPixQueue = { adminTab = AdminTab.PIX },
                                    onOpenClients = { adminTab = AdminTab.CLIENTS }
                                )
                                AdminTab.LOANS -> AdminLoansScreen(
                                    loansState = adminLoansState,
                                    selectedLoanId = selectedLoanId,
                                    installmentsState = selectedInstallmentsState,
                                    pixConfig = pixConfig,
                                    isBusy = isBusy,
                                    onSelectLoan = viewModel::selectLoan,
                                    onApproveLoan = viewModel::approveLoan,
                                    onRejectLoan = viewModel::rejectLoan,
                                    onMarkInstallmentPaid = viewModel::markInstallmentPaidManually
                                )
                                AdminTab.PIX -> AdminPixScreen(
                                    pixPaymentsState = adminPixPaymentsState,
                                    loansState = adminLoansState,
                                    pixConfig = pixConfig,
                                    isBusy = isBusy,
                                    onConfirmPayment = { pay, loan, note ->
                                        viewModel.confirmPixPayment(pay, loan, note)
                                    },
                                    onRejectPayment = { pay, reason ->
                                        viewModel.rejectPixPayment(pay, reason)
                                    },
                                    onSavePixConfig = { cfg -> viewModel.savePixConfig(cfg) }
                                )
                                AdminTab.CLIENTS -> AdminClientsScreen(
                                    clientsState = adminClientsState,
                                    loansState = adminLoansState,
                                    isBusy = isBusy,
                                    onUpdateLimit = viewModel::updateClientLimit
                                )
                            }
                        } else {
                            when (clientTab) {
                                ClientTab.HOME -> ClientHomeScreen(
                                    profileState = userProfileState,
                                    loansState = myLoansState,
                                    pixPaymentsState = myPixPaymentsState,
                                    pixConfig = pixConfig,
                                    onGoToSimulator = { clientTab = ClientTab.SIMULATOR },
                                    onGoToLoans = { loanId ->
                                        viewModel.selectLoan(loanId)
                                        clientTab = ClientTab.LOANS
                                    },
                                    onGoToProfile = { clientTab = ClientTab.PROFILE }
                                )
                                ClientTab.SIMULATOR -> SimulatorScreen(
                                    profileState = userProfileState,
                                    pixConfig = pixConfig,
                                    isBusy = isBusy,
                                    onSubmitRequest = { profile, sim, purpose, keyType, key ->
                                        viewModel.submitLoanRequest(profile, sim, purpose, keyType, key) {
                                            clientTab = ClientTab.LOANS
                                        }
                                    }
                                )
                                ClientTab.LOANS -> MyLoansScreen(
                                    loansState = myLoansState,
                                    selectedLoanId = selectedLoanId,
                                    installmentsState = selectedInstallmentsState,
                                    pixConfig = pixConfig,
                                    isBusy = isBusy,
                                    onSelectLoan = viewModel::selectLoan,
                                    onGoToSimulator = { clientTab = ClientTab.SIMULATOR },
                                    onCancelLoan = viewModel::cancelLoan,
                                    onNotifyPixPaid = viewModel::notifyPixPaid
                                )
                                ClientTab.PROFILE -> ProfileScreen(
                                    profileState = userProfileState,
                                    isAdmin = adminAccess.isAdmin,
                                    currentMode = appMode,
                                    isBusy = isBusy,
                                    onSaveProfile = { name, cpf, phone, keyType, key, income ->
                                        viewModel.saveOwnProfile(name, cpf, phone, keyType, key, income)
                                    },
                                    onSwitchMode = viewModel::switchMode,
                                    onSignOut = {
                                        signOutSafely(credentialManager, scope)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
