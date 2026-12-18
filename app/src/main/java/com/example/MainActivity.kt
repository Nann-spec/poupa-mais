package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.StatementImportUiState
import com.example.ai.configureAppCheck
import com.example.data.FinanceRepository
import com.example.data.FinancialTransaction
import com.example.data.GUEST_MAX_TRANSACTIONS
import com.example.data.LocalGuestRepository
import com.example.data.SavingsGoal
import com.example.data.TransactionType
import com.example.ui.FinanceViewModel
import com.example.ui.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.GuestTourBanner
import com.example.ui.components.GuestUpgradeDialog
import com.example.ui.modals.AddGoalDialog
import com.example.ui.modals.ContributeGoalDialog
import com.example.ui.modals.ProfileSettingsSheet
import com.example.ui.modals.TransactionEditorSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SaveImpulseScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.statement.StatementImportViewModel
import com.example.ui.statement.StatementProgressDialog
import com.example.ui.statement.StatementReviewScreen
import com.example.ui.statement.StatementSourcePickerSheet
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.PoupaMaisTheme
import com.example.ui.theme.UiPreferences
import com.example.ui.theme.resolveDarkTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // STEP 1: Configure App Check with launch intent before any UI, ViewModel, or Firebase call
        configureAppCheck(this, intent)

        val initialThemeMode = UiPreferences.getThemeMode(this)
        enableEdgeToEdge()
        setContent {
            var themeMode by remember { mutableStateOf(initialThemeMode) }
            val isDarkTheme = resolveDarkTheme(themeMode)

            DisposableEffect(isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        lightScrim = AndroidColor.TRANSPARENT,
                        darkScrim = AndroidColor.TRANSPARENT,
                    ) { isDarkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        lightScrim = AndroidColor.TRANSPARENT,
                        darkScrim = AndroidColor.TRANSPARENT,
                    ) { isDarkTheme },
                )
                onDispose {}
            }

            val updateThemeMode: (AppThemeMode) -> Unit = { next ->
                themeMode = next
                UiPreferences.setThemeMode(this@MainActivity, next)
            }
            val quickToggleTheme: () -> Unit = {
                val next = if (isDarkTheme) AppThemeMode.LIGHT else AppThemeMode.DARK
                updateThemeMode(next)
            }

            PoupaMaisTheme(darkTheme = isDarkTheme) {
                PoupaMaisRoot(
                    themeMode = themeMode,
                    isDarkTheme = isDarkTheme,
                    onThemeModeSelected = updateThemeMode,
                    onQuickToggleTheme = quickToggleTheme,
                )
            }
        }
    }
}

private enum class AppDestination(
    val routeId: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("home", R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
    TRANSACTIONS("transactions", R.string.nav_transactions, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    SAVE("save", R.string.nav_save, Icons.Rounded.Shield, Icons.Outlined.Shield),
    REPORTS("reports", R.string.nav_reports, Icons.Rounded.BarChart, Icons.Outlined.BarChart),
}

private data class UpgradePrompt(
    val title: String,
    val explanation: String,
)

@Composable
private fun PoupaMaisRoot(
    themeMode: AppThemeMode,
    isDarkTheme: Boolean,
    onThemeModeSelected: (AppThemeMode) -> Unit,
    onQuickToggleTheme: () -> Unit,
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isGuestSession by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                isGuestSession = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    when {
        user != null -> {
            key(user.uid) {
                FinanceAppShell(
                    sessionKey = user.uid,
                    displayName = user.displayName ?: user.email?.substringBefore("@") ?: "Usuário",
                    email = user.email,
                    isGuestMode = false,
                    themeMode = themeMode,
                    isDarkTheme = isDarkTheme,
                    onThemeModeSelected = onThemeModeSelected,
                    onQuickToggleTheme = onQuickToggleTheme,
                    onExitGuestMode = {},
                    onGuestSignedIn = { currentUser = Firebase.auth.currentUser },
                )
            }
        }

        isGuestSession -> {
            key(LocalGuestRepository.GUEST_USER_ID) {
                FinanceAppShell(
                    sessionKey = LocalGuestRepository.GUEST_USER_ID,
                    displayName = "Convidado",
                    email = null,
                    isGuestMode = true,
                    themeMode = themeMode,
                    isDarkTheme = isDarkTheme,
                    onThemeModeSelected = onThemeModeSelected,
                    onQuickToggleTheme = onQuickToggleTheme,
                    onExitGuestMode = { isGuestSession = false },
                    onGuestSignedIn = {
                        currentUser = Firebase.auth.currentUser
                        if (currentUser != null) isGuestSession = false
                    },
                )
            }
        }

        else -> {
            AuthScreen(
                isDarkTheme = isDarkTheme,
                onQuickToggleTheme = onQuickToggleTheme,
                onAuthSuccess = {
                    isGuestSession = false
                    currentUser = Firebase.auth.currentUser
                },
                onContinueAsGuest = {
                    isGuestSession = true
                },
            )
        }
    }
}

@Composable
private fun FinanceAppShell(
    sessionKey: String,
    displayName: String,
    email: String?,
    isGuestMode: Boolean,
    themeMode: AppThemeMode,
    isDarkTheme: Boolean,
    onThemeModeSelected: (AppThemeMode) -> Unit,
    onQuickToggleTheme: () -> Unit,
    onExitGuestMode: () -> Unit,
    onGuestSignedIn: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: FinanceViewModel = viewModel(
        key = sessionKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dataSource = if (isGuestMode) {
                    LocalGuestRepository(app)
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    FinanceRepository(db)
                }
                FinanceViewModel(
                    repository = dataSource,
                    currentUserId = sessionKey,
                    defaultDisplayName = displayName,
                    isGuestMode = isGuestMode,
                )
            }
        },
    )

    val importViewModel: StatementImportViewModel = viewModel(
        key = "import_$sessionKey",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dataSource = if (isGuestMode) {
                    LocalGuestRepository(app)
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    FinanceRepository(db)
                }
                StatementImportViewModel(repository = dataSource)
            }
        },
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val importState by importViewModel.uiState.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTabName by rememberSaveable { mutableStateOf(AppDestination.HOME.name) }
    val activeTab = AppDestination.entries.firstOrNull { it.name == activeTabName } ?: AppDestination.HOME

    var showTransactionSheet by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<FinancialTransaction?>(null) }
    var newTransactionType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showAddGoalDialog by remember { mutableStateOf(false) }
    var contributingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var upgradePrompt by remember { mutableStateOf<UpgradePrompt?>(null) }
    var isGuideDismissed by remember(context) {
        mutableStateOf(UiPreferences.isGettingStartedDismissed(context))
    }

    val requestUpgrade: (String, String) -> Unit = { title, explanation ->
        upgradePrompt = UpgradePrompt(title, explanation)
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val successData = (uiState as? UiState.Success)?.data
            importViewModel.analyzeStatementUri(
                context = context,
                uri = uri,
                forceImage = false,
                existingTransactions = successData?.allTransactions.orEmpty(),
                fallbackYearMonth = successData?.selectedYearMonth ?: viewModel.selectedYearMonth.value,
            )
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val successData = (uiState as? UiState.Success)?.data
            importViewModel.analyzeStatementUri(
                context = context,
                uri = uri,
                forceImage = true,
                existingTransactions = successData?.allTransactions.orEmpty(),
                fallbackYearMonth = successData?.selectedYearMonth ?: viewModel.selectedYearMonth.value,
            )
        }
    }

    val openImportStatement: () -> Unit = {
        if (isGuestMode) {
            requestUpgrade(
                "Ler Extrato Bancário com IA",
                "Envie PDF, CSV, OFX ou print de qualquer banco para o app organizar suas entradas e saídas automaticamente. Vincule sua conta Google gratuita para liberar.",
            )
        } else {
            importViewModel.openSourcePicker()
        }
    }

    val openNewTransactionWithType: (TransactionType) -> Unit = { initialType ->
        val successData = (uiState as? UiState.Success)?.data
        if (isGuestMode && (successData?.allTransactions?.size ?: 0) >= GUEST_MAX_TRANSACTIONS) {
            requestUpgrade(
                "Limite do Tour Atingido ($GUEST_MAX_TRANSACTIONS/$GUEST_MAX_TRANSACTIONS)",
                "Você já anotou $GUEST_MAX_TRANSACTIONS registros de teste no modo convidado. Vincule sua conta Google para anotar sem limites e salvar tudo na nuvem.",
            )
        } else {
            editingTransaction = null
            newTransactionType = initialType
            showTransactionSheet = true
        }
    }
    val openNewTransaction: () -> Unit = { openNewTransactionWithType(TransactionType.EXPENSE) }

    BackHandler(enabled = activeTab != AppDestination.HOME && importState !is StatementImportUiState.Reviewing) {
        activeTabName = AppDestination.HOME.name
    }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeFeedback()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        AppDestination.entries.forEach { dest ->
                            val selected = activeTab == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTabName = dest.name },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("nav_tab_${dest.routeId}"),
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (activeTab == AppDestination.HOME || activeTab == AppDestination.TRANSACTIONS) {
                    ExtendedFloatingActionButton(
                        onClick = openNewTransaction,
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text("Anotar") },
                        shape = RoundedCornerShape(18.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_transaction"),
                    )
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AppDestination.entries.forEach { dest ->
                            val selected = activeTab == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTabName = dest.name },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("rail_tab_${dest.routeId}"),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 780.dp),
                    ) {
                        val current = uiState
                        if (isGuestMode && current is UiState.Success) {
                            GuestTourBanner(
                                transactionCount = current.data.allTransactions.size,
                                maxTransactions = current.data.guestMaxTransactions,
                                onLinkAccountClick = {
                                    requestUpgrade(
                                        "Desbloquear PoupaMais Completo",
                                        "Vincule uma conta Google gratuita para liberar todos os gráficos, alertas, metas, lista de 48h e sincronização segura na nuvem.",
                                    )
                                },
                            )
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            when (current) {
                                is UiState.Loading -> {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator()
                                    }
                                }

                                is UiState.Error -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(24.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Text(
                                            text = "Não foi possível carregar seus dados",
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = current.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Button(onClick = { viewModel.nextMonth(); viewModel.previousMonth() }) {
                                            Text(stringResource(R.string.action_retry))
                                        }
                                    }
                                }

                                is UiState.Success -> {
                                    val data = current.data
                                    when (activeTab) {
                                        AppDestination.HOME -> HomeScreen(
                                            state = data,
                                            isDarkTheme = isDarkTheme,
                                            isGuideDismissed = isGuideDismissed,
                                            onQuickToggleTheme = onQuickToggleTheme,
                                            onDismissGuide = {
                                                isGuideDismissed = true
                                                UiPreferences.setGettingStartedDismissed(context, true)
                                            },
                                            onPreviousMonth = viewModel::previousMonth,
                                            onNextMonth = viewModel::nextMonth,
                                            onOpenSettings = { showSettingsSheet = true },
                                            onAddExpense = { openNewTransactionWithType(TransactionType.EXPENSE) },
                                            onAddIncome = { openNewTransactionWithType(TransactionType.INCOME) },
                                            onImportStatement = openImportStatement,
                                            onEditTransaction = { tx ->
                                                editingTransaction = tx
                                                showTransactionSheet = true
                                            },
                                            onSeeAllTransactions = { activeTabName = AppDestination.TRANSACTIONS.name },
                                            onOpenImpulseGuard = { activeTabName = AppDestination.SAVE.name },
                                            onRequestUpgrade = requestUpgrade,
                                        )

                                        AppDestination.TRANSACTIONS -> TransactionsScreen(
                                            state = data,
                                            onPreviousMonth = viewModel::previousMonth,
                                            onNextMonth = viewModel::nextMonth,
                                            onFilterSelected = viewModel::setFilter,
                                            onSearchQueryChange = viewModel::setSearchQuery,
                                            onEditTransaction = { tx ->
                                                editingTransaction = tx
                                                showTransactionSheet = true
                                            },
                                            onImportStatement = openImportStatement,
                                            onRequestUpgrade = requestUpgrade,
                                        )

                                        AppDestination.SAVE -> SaveImpulseScreen(
                                            state = data,
                                            isSaving = isSaving,
                                            onLogResisted = { t, p, cat, score, reason ->
                                                viewModel.logResistedImpulse(t, p, cat, score, reason)
                                            },
                                            onAddCoolingOff = { t, p, cat, score, reason ->
                                                viewModel.addToCoolingOffList(t, p, cat, score, reason)
                                            },
                                            onResolveResisted = viewModel::markWishlistResisted,
                                            onResolveBought = viewModel::markWishlistBoughtAndRecordExpense,
                                            onDeleteWishlistItem = viewModel::deleteWishlistItem,
                                            onOpenAddGoal = { showAddGoalDialog = true },
                                            onOpenContributeGoal = { contributingGoal = it },
                                            onDeleteGoal = viewModel::deleteSavingsGoal,
                                            onRequestUpgrade = requestUpgrade,
                                        )

                                        AppDestination.REPORTS -> ReportsScreen(
                                            state = data,
                                            onPreviousMonth = viewModel::previousMonth,
                                            onNextMonth = viewModel::nextMonth,
                                            onSelectYearMonth = viewModel::selectYearMonth,
                                            onRequestUpgrade = requestUpgrade,
                                        )
                                    }

                                    if (showTransactionSheet) {
                                        TransactionEditorSheet(
                                            editingTransaction = editingTransaction,
                                            initialType = newTransactionType,
                                            defaultYearMonth = data.selectedYearMonth,
                                            isSaving = isSaving,
                                            onDismiss = { showTransactionSheet = false },
                                            onSave = { id, title, amount, type, cat, nec, ym, day, note ->
                                                viewModel.saveTransaction(
                                                    existingId = id,
                                                    title = title,
                                                    amount = amount,
                                                    type = type,
                                                    category = cat,
                                                    necessity = nec,
                                                    yearMonth = ym,
                                                    dayOfMonth = day,
                                                    note = note,
                                                    onComplete = { showTransactionSheet = false },
                                                )
                                            },
                                            onDelete = { id -> viewModel.deleteTransaction(id) },
                                        )
                                    }

                                    if (showSettingsSheet) {
                                        ProfileSettingsSheet(
                                            profile = data.profile,
                                            userEmail = email,
                                            isGuestMode = isGuestMode,
                                            isSaving = isSaving,
                                            themeMode = themeMode,
                                            isGuideDismissed = isGuideDismissed,
                                            onThemeModeSelected = onThemeModeSelected,
                                            onShowGuideAgain = {
                                                isGuideDismissed = false
                                                UiPreferences.setGettingStartedDismissed(context, false)
                                                showSettingsSheet = false
                                                activeTabName = AppDestination.HOME.name
                                            },
                                            onDismiss = { showSettingsSheet = false },
                                            onSave = { name, inc, friv, sav, hrs ->
                                                viewModel.updateProfileSettings(
                                                    displayName = name,
                                                    monthlyIncomeGoal = inc,
                                                    frivolousMonthlyLimit = friv,
                                                    monthlySavingsTarget = sav,
                                                    workHoursPerMonth = hrs,
                                                    onComplete = { showSettingsSheet = false },
                                                )
                                            },
                                            onSignOut = {
                                                showSettingsSheet = false
                                                if (isGuestMode) {
                                                    onExitGuestMode()
                                                } else {
                                                    signOutUser(credentialManager, scope)
                                                }
                                            },
                                            onLinkGoogleAccount = {
                                                showSettingsSheet = false
                                                requestUpgrade(
                                                    "Personalizar Metas Mensais",
                                                    "Vincule sua conta Google para definir quanto ganha por mês, seu limite de gastos extras e salvar tudo na nuvem.",
                                                )
                                            },
                                            onClearGuestData = {
                                                viewModel.clearGuestTestData()
                                                showSettingsSheet = false
                                            },
                                        )
                                    }

                                    if (showAddGoalDialog && !isGuestMode) {
                                        AddGoalDialog(
                                            onDismiss = { showAddGoalDialog = false },
                                            onCreate = { title, target, initial, icon ->
                                                viewModel.addSavingsGoal(
                                                    title = title,
                                                    targetAmount = target,
                                                    initialAmount = initial,
                                                    iconKey = icon,
                                                    onComplete = { showAddGoalDialog = false },
                                                )
                                            },
                                        )
                                    }

                                    contributingGoal?.let { goal ->
                                        if (!isGuestMode) {
                                            ContributeGoalDialog(
                                                goal = goal,
                                                onDismiss = { contributingGoal = null },
                                                onConfirm = { delta ->
                                                    viewModel.addContributionToGoal(goal, delta)
                                                    contributingGoal = null
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val currentReview = importState as? StatementImportUiState.Reviewing
        if (currentReview != null) {
            StatementReviewScreen(
                state = currentReview,
                onDismiss = importViewModel::dismiss,
                onFilterSelected = importViewModel::setReviewFilter,
                onToggleSelection = importViewModel::toggleDraftSelection,
                onToggleSelectAllVisible = importViewModel::setAllVisibleSelected,
                onUpdateCategory = importViewModel::updateDraftCategory,
                onUpdateNecessity = importViewModel::updateDraftNecessity,
                onStartEditing = importViewModel::startEditingDraft,
                onStopEditing = importViewModel::stopEditingDraft,
                onSaveDraftEdit = importViewModel::updateDraftDetails,
                onConfirmImport = {
                    importViewModel.confirmImport { importedCount, primaryYearMonth ->
                        viewModel.onStatementImportCompleted(importedCount, primaryYearMonth)
                        activeTabName = AppDestination.TRANSACTIONS.name
                    }
                },
            )
        }
    }

    when (val currentImport = importState) {
        is StatementImportUiState.Idle,
        is StatementImportUiState.Reviewing,
        -> Unit

        is StatementImportUiState.PickingSource -> {
            StatementSourcePickerSheet(
                onDismiss = importViewModel::dismiss,
                onPickDocument = {
                    importViewModel.dismiss()
                    documentPickerLauncher.launch(arrayOf("*/*"))
                },
                onPickImage = {
                    importViewModel.dismiss()
                    imagePickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
            )
        }

        is StatementImportUiState.Analyzing,
        is StatementImportUiState.Saving,
        is StatementImportUiState.Error,
        -> {
            StatementProgressDialog(
                state = currentImport,
                onCancel = importViewModel::dismiss,
                onRetry = { importViewModel.retryLastAnalysis(context) },
                onPickAnother = importViewModel::openSourcePicker,
            )
        }
    }

    upgradePrompt?.let { prompt ->
        GuestUpgradeDialog(
            featureName = prompt.title,
            featureExplanation = prompt.explanation,
            onDismiss = { upgradePrompt = null },
            onSignedIn = {
                upgradePrompt = null
                onGuestSignedIn()
            },
        )
    }
}
