package id.doitsh.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import id.doitsh.app.core.datastore.SettingsDataStore
import id.doitsh.app.core.designsystem.AsciiBox
import id.doitsh.app.core.designsystem.CommandBar
import id.doitsh.app.core.designsystem.DoitTerminalTheme
import id.doitsh.app.core.designsystem.JetBrainsMonoFamily
import id.doitsh.app.core.designsystem.ScanlineOverlay
import id.doitsh.app.core.designsystem.TerminalButton
import id.doitsh.app.core.designsystem.TerminalColors
import id.doitsh.app.feature.boot.BootScreen
import id.doitsh.app.feature.budget.BudgetScreen
import id.doitsh.app.feature.budget.BudgetViewModel
import id.doitsh.app.feature.home.HomeScreen
import id.doitsh.app.feature.home.HomeViewModel
import id.doitsh.app.feature.profile.ProfileScreen
import id.doitsh.app.feature.report.ReportScreen
import id.doitsh.app.feature.report.ReportViewModel
import id.doitsh.app.feature.review.ReviewScreen
import id.doitsh.app.feature.review.ReviewViewModel
import id.doitsh.app.feature.rules.RulesScreen
import id.doitsh.app.feature.rules.RulesViewModel
import id.doitsh.app.feature.scan.ScanReceiptScreen
import id.doitsh.app.feature.scan.ScanReceiptViewModel
import id.doitsh.app.feature.settings.SettingsScreen
import id.doitsh.app.feature.settings.SettingsViewModel
import id.doitsh.app.feature.shell.ShellEvent
import id.doitsh.app.feature.shell.ShellViewModel
import id.doitsh.app.feature.transactions.TransactionsScreen
import id.doitsh.app.feature.transactions.TransactionsViewModel
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject lateinit var settingsDataStore: SettingsDataStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            DoitTerminalTheme {
                val shellViewModel: ShellViewModel = hiltViewModel()
                val loadedSettings by shellViewModel.settingsOrNull.collectAsStateWithLifecycle()
                var unlocked by rememberSaveable { mutableStateOf(false) }
                var hasEvaluatedInitialLock by rememberSaveable { mutableStateOf(false) }
                var biometricError by remember { mutableStateOf<String?>(null) }

                LaunchedEffect(loadedSettings) {
                    val current = loadedSettings ?: return@LaunchedEffect
                    if (!hasEvaluatedInitialLock) {
                        hasEvaluatedInitialLock = true
                        val needsLock = current.biometricLockEnabled || current.pinHash != null
                        if (!needsLock) {
                            unlocked = true
                        } else if (current.biometricLockEnabled) {
                            promptBiometric(
                                hasPinFallback = current.pinHash != null,
                                onSuccess = { unlocked = true },
                                onUnavailable = { msg -> biometricError = msg }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(TerminalColors.Background)
                        .safeDrawingPadding()
                ) {
                    val currentSettings = loadedSettings
                    if (currentSettings == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(TerminalColors.Background)
                        )
                    } else {
                        val requiresLock = currentSettings.biometricLockEnabled || currentSettings.pinHash != null
                        if (requiresLock && !unlocked) {
                            val canAuthBiometric = canAuthenticateBiometric(hasPinFallback = currentSettings.pinHash != null)
                            LockScreen(
                                hasBiometric = currentSettings.biometricLockEnabled,
                                hasPin = currentSettings.pinHash != null,
                                biometricAvailable = canAuthBiometric,
                                biometricError = biometricError,
                                onBiometricClick = {
                                    biometricError = null
                                    promptBiometric(
                                        hasPinFallback = currentSettings.pinHash != null,
                                        onSuccess = { unlocked = true },
                                        onUnavailable = { msg -> biometricError = msg }
                                    )
                                },
                                onVerifyPin = { pin ->
                                    val ok = settingsDataStore.verifyPin(pin, currentSettings.pinHash)
                                    if (ok) unlocked = true
                                    ok
                                },
                                onEmergencyUnlockWhenNoAuthAvailable = {
                                    if (currentSettings.pinHash == null && !canAuthBiometric) {
                                        unlocked = true
                                    }
                                }
                            )
                        } else {
                            DoitShRootShell(shellViewModel = shellViewModel)
                        }

                        ScanlineOverlay(enabled = currentSettings.scanlineEnabled)
                    }
                }
            }
        }
    }

    private fun authenticatorsFor(hasPinFallback: Boolean): Int {
        return if (hasPinFallback) {
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }
    }

    private fun canAuthenticateBiometric(hasPinFallback: Boolean): Boolean {
        val manager = BiometricManager.from(this)
        return manager.canAuthenticate(authenticatorsFor(hasPinFallback)) == BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun promptBiometric(
        hasPinFallback: Boolean,
        onSuccess: () -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        val authenticators = authenticatorsFor(hasPinFallback)
        val manager = BiometricManager.from(this)
        if (manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            onUnavailable("[WARN] Sensor biometric/kunci perangkat tidak tersedia di OS.")
            return
        }
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
            }
        )
        val infoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle("doit.sh // Autentikasi Biometric")
            .setSubtitle("Buka kunci ledger keuangan lokal")
            .setAllowedAuthenticators(authenticators)
        if (hasPinFallback) {
            infoBuilder.setNegativeButtonText("Gunakan PIN")
        }
        prompt.authenticate(infoBuilder.build())
    }
}

@Composable
private fun LockScreen(
    hasBiometric: Boolean,
    hasPin: Boolean,
    biometricAvailable: Boolean,
    biometricError: String?,
    onBiometricClick: () -> Unit,
    onVerifyPin: (String) -> Boolean,
    onEmergencyUnlockWhenNoAuthAvailable: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        AsciiBox(title = "SESSION LOCKED", borderColor = TerminalColors.Amber, titleColor = TerminalColors.Amber) {
            Text("Masukkan PIN atau gunakan Biometric untuk mengakses ledger.", fontFamily = JetBrainsMonoFamily, fontSize = 12.sp)
            if (hasPin) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(6); errorMsg = null },
                    label = { Text("PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                errorMsg?.let { Text(it, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = TerminalColors.Red) }
                Spacer(Modifier.height(8.dp))
                TerminalButton(
                    label = "UNLOCK PIN",
                    filled = true,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (!onVerifyPin(pin)) errorMsg = "[ERR] PIN salah."
                    }
                )
            }
            if (hasBiometric) {
                Spacer(Modifier.height(8.dp))
                TerminalButton(
                    label = "BIOMETRIC PROMPT",
                    accentColor = TerminalColors.Cyan,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onBiometricClick
                )
                biometricError?.let { msg ->
                    Spacer(Modifier.height(6.dp))
                    Text(msg, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = TerminalColors.Amber)
                }
                if (!hasPin && !biometricAvailable) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Biometric & kunci layar OS nonaktif serta PIN aplikasi belum diset.",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = TerminalColors.Amber
                    )
                    Spacer(Modifier.height(6.dp))
                    TerminalButton(
                        label = "LANJUTKAN (ATUR PIN DI SETTINGS)",
                        accentColor = TerminalColors.Amber,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onEmergencyUnlockWhenNoAuthAvailable
                    )
                }
            }
        }
    }
}

@Composable
private fun DoitShRootShell(shellViewModel: ShellViewModel) {
    val navController = rememberNavController()
    val settings by shellViewModel.settings.collectAsStateWithLifecycle()
    val pendingCount by shellViewModel.pendingCount.collectAsStateWithLifecycle()
    val consoleOutput by shellViewModel.consoleOutput.collectAsStateWithLifecycle()

    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: "boot"
    var commandText by remember { mutableStateOf("") }

    var pendingRulePrefillPkg by remember { mutableStateOf<String?>(null) }
    var pendingRulePrefillText by remember { mutableStateOf<String?>(null) }
    var pendingLsFlag by remember { mutableStateOf<String?>(null) }
    var pendingReportFlag by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        shellViewModel.events.collect { event ->
            when (event) {
                is ShellEvent.Navigate -> {
                    if (event.route == "ls") pendingLsFlag = event.filterArg
                    if (event.route == "report") pendingReportFlag = event.filterArg
                    navController.navigate(event.route) {
                        launchSingleTop = true
                    }
                }
            }
        }
    }

    val isReportSection = currentRoute == "report" || currentRoute == "ls" || currentRoute == "budget"
    val isProfileSubScreen = currentRoute == "rules" || currentRoute == "settings"

    Scaffold(
        containerColor = TerminalColors.Background,
        topBar = {
            if (isReportSection) {
                ReportSubTabBar(
                    currentRoute = currentRoute,
                    onNavigate = { route -> navController.navigate(route) { launchSingleTop = true } }
                )
            } else if (isProfileSubScreen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TerminalColors.SurfaceElevated)
                        .border(1.dp, TerminalColors.Border)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "[<- PROFILE]",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = TerminalColors.Cyan,
                        modifier = Modifier.clickable {
                            navController.navigate("profile") { launchSingleTop = true }
                        }
                    )
                    Text(
                        text = currentRoute.uppercase(),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = TerminalColors.MutedText
                    )
                }
            }
        },
        bottomBar = {
            if (currentRoute != "boot") {
                Column(modifier = Modifier.imePadding()) {
                    if (consoleOutput.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(TerminalColors.Surface)
                                .border(1.dp, TerminalColors.Border)
                                .padding(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("STDOUT", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = TerminalColors.MutedText)
                                Text(
                                    text = "[clear]",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = TerminalColors.Cyan,
                                    modifier = Modifier.clickable { shellViewModel.dismissConsole() }
                                )
                            }
                            consoleOutput.takeLast(6).forEach { line ->
                                Text(
                                    text = line.text,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    color = when {
                                        line.isError -> TerminalColors.Red
                                        line.isCommand -> TerminalColors.Cyan
                                        else -> TerminalColors.PhosphorGreen
                                    }
                                )
                            }
                        }
                    }

                    CommandBar(
                        value = commandText,
                        onValueChange = { commandText = it },
                        onExecute = {
                            shellViewModel.executeCommand(commandText)
                            commandText = ""
                        },
                        userHandle = settings.shellHandle
                    )

                    TerminalBottomNavBar(
                        currentRoute = currentRoute,
                        pendingCount = pendingCount,
                        onNavigate = { route ->
                            navController.navigate(route) { launchSingleTop = true }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(navController = navController, startDestination = "boot") {
                composable("boot") {
                    val settingsVm: SettingsViewModel = hiltViewModel()
                    BootScreen(
                        typewriterEnabled = settings.typewriterBootEnabled,
                        onboardingCompleted = settings.onboardingCompleted,
                        onCompleteOnboarding = { settingsVm.setOnboardingCompleted(true) },
                        onContinueToHome = {
                            navController.navigate("home") {
                                popUpTo("boot") { inclusive = true }
                            }
                        }
                    )
                }

                composable("home") {
                    val vm: HomeViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    val chatState by vm.chatState.collectAsStateWithLifecycle()
                    HomeScreen(
                        uiState = state,
                        chatState = chatState,
                        userHandle = settings.shellHandle,
                        onNavigate = { route -> navController.navigate(route) { launchSingleTop = true } },
                        onAddManual = vm::addManualTransaction,
                        onToggleHideNetWorth = vm::toggleHideNetWorth,
                        onSendChat = vm::sendChatMessage,
                        onClearChat = vm::clearChat
                    )
                }

                composable("scan") {
                    val vm: ScanReceiptViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    ScanReceiptScreen(
                        uiState = state,
                        userHandle = settings.shellHandle,
                        onImageCaptured = vm::processImageUri,
                        onOcrTextChange = vm::updateOcrText,
                        onAnalyzeText = { vm.analyzeOcrWithDeepSeek() },
                        onLoadSample = vm::loadSampleReceipt,
                        onMerchantChange = vm::updateMerchant,
                        onAmountChange = vm::updateAmount,
                        onTypeChange = vm::updateType,
                        onCategoryChange = vm::updateCategory,
                        onAccountChange = vm::updateAccount,
                        onSaveToLedger = {
                            vm.saveToLedger {
                                navController.navigate("home") { launchSingleTop = true }
                            }
                        },
                        onReset = vm::reset,
                        onOpenProfile = {
                            navController.navigate("profile") { launchSingleTop = true }
                        }
                    )
                }

                composable("profile") {
                    val vm: SettingsViewModel = hiltViewModel()
                    val vmSettings by vm.settings.collectAsStateWithLifecycle()
                    val customApiKey by vm.customApiKey.collectAsStateWithLifecycle()
                    val statusMsg by vm.statusMessage.collectAsStateWithLifecycle()
                    ProfileScreen(
                        settings = vmSettings,
                        customApiKey = customApiKey,
                        statusMessage = statusMsg,
                        onSaveDisplayName = vm::setDisplayName,
                        onSaveApiKey = vm::saveDeepSeekApiKey,
                        onClearApiKey = vm::clearDeepSeekApiKey,
                        onResetAll = vm::resetAllDataAndSettings,
                        onNavigate = { route -> navController.navigate(route) { launchSingleTop = true } }
                    )
                }

                composable("ls") {
                    val vm: TransactionsViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    LaunchedEffect(pendingLsFlag) {
                        if (pendingLsFlag != null) {
                            vm.applyFlag(pendingLsFlag)
                            pendingLsFlag = null
                        }
                    }
                    TransactionsScreen(
                        uiState = state,
                        onSelectPeriod = vm::setPeriod,
                        onSearchChange = vm::setSearchQuery,
                        onDeleteTransaction = vm::deleteTransaction
                    )
                }

                composable("review") {
                    val vm: ReviewViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    ReviewScreen(
                        uiState = state,
                        onApprove = vm::approve,
                        onApproveAll = vm::approveAll,
                        onReject = vm::reject,
                        onDeleteUnparsed = vm::deleteUnparsedLog,
                        onCreateRuleFromUnparsed = { log ->
                            pendingRulePrefillPkg = log.packageName
                            pendingRulePrefillText = "${log.rawTitle} ${log.rawText}".trim()
                            navController.navigate("rules") { launchSingleTop = true }
                        }
                    )
                }

                composable("report") {
                    val vm: ReportViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    LaunchedEffect(pendingReportFlag) {
                        if (pendingReportFlag != null) {
                            vm.applyFlag(pendingReportFlag)
                            pendingReportFlag = null
                        }
                    }
                    ReportScreen(uiState = state, onSelectPeriod = vm::setPeriod)
                }

                composable("budget") {
                    val vm: BudgetViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    BudgetScreen(uiState = state, onSetBudget = vm::setBudget)
                }

                composable("rules") {
                    val vm: RulesViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    RulesScreen(
                        uiState = state,
                        prefilledPackage = pendingRulePrefillPkg,
                        prefilledSampleText = pendingRulePrefillText,
                        onToggleRuleEnabled = vm::toggleRuleEnabled,
                        onToggleRuleAutoApprove = vm::toggleRuleAutoApprove,
                        onAddParserRule = { name, pkg, acc, type, regex ->
                            vm.addParserRule(name, pkg, acc, type, regex)
                            pendingRulePrefillPkg = null
                            pendingRulePrefillText = null
                        },
                        onDeleteParserRule = vm::deleteParserRule,
                        onAddMerchantRule = vm::addMerchantRule,
                        onDeleteMerchantRule = vm::deleteMerchantRule,
                        onTogglePackageEnabled = vm::togglePackageEnabled,
                        onTogglePackageAutoApprove = vm::togglePackageAutoApprove,
                        onTestSample = vm::testSampleNotification
                    )
                }

                composable("settings") {
                    val vm: SettingsViewModel = hiltViewModel()
                    val vmSettings by vm.settings.collectAsStateWithLifecycle()
                    val statusMsg by vm.statusMessage.collectAsStateWithLifecycle()
                    val exportUri by vm.exportedCsvUri.collectAsStateWithLifecycle()
                    SettingsScreen(
                        settings = vmSettings,
                        statusMessage = statusMsg,
                        exportedCsvUri = exportUri,
                        onToggleScanline = vm::setScanlineEnabled,
                        onToggleTypewriter = vm::setTypewriterBootEnabled,
                        onSetRetentionDays = vm::setRawRetentionDays,
                        onToggleBiometric = vm::setBiometricLockEnabled,
                        onSetPin = vm::setPin,
                        onExportCsv = vm::exportCsv,
                        onCreateEncryptedBackup = vm::createEncryptedBackup,
                        onClearExportUri = vm::clearExportUri
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportSubTabBar(
    currentRoute: String,
    onNavigate: (String) -> Unit
) {
    val subTabs = listOf(
        "report" to "REPORT",
        "ls" to "LEDGER (LS)",
        "budget" to "BUDGET"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(TerminalColors.SurfaceElevated)
            .border(1.dp, TerminalColors.Border)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        subTabs.forEach { (route, label) ->
            val active = currentRoute == route
            TerminalButton(
                label = label,
                filled = active,
                accentColor = if (active) TerminalColors.PhosphorGreen else TerminalColors.Cyan,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(route) }
            )
        }
    }
}

@Composable
private fun TerminalBottomNavBar(
    currentRoute: String,
    pendingCount: Int,
    onNavigate: (String) -> Unit
) {
    val isReportActive = currentRoute == "report" || currentRoute == "ls" || currentRoute == "budget"
    val isProfileActive = currentRoute == "profile" || currentRoute == "rules" || currentRoute == "settings"
    val isScanActive = currentRoute == "scan"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(TerminalColors.SurfaceElevated)
            .border(1.dp, TerminalColors.Border)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BottomNavSlot(
            label = "HOME",
            active = currentRoute == "home",
            modifier = Modifier.weight(1f),
            onClick = { onNavigate("home") }
        )
        BottomNavSlot(
            label = "REPORT",
            active = isReportActive,
            modifier = Modifier.weight(1f),
            onClick = { onNavigate("report") }
        )
        // Center Camera Scan CTA
        Box(
            modifier = Modifier
                .weight(1.15f)
                .padding(horizontal = 4.dp)
                .background(if (isScanActive) TerminalColors.PhosphorGreen else TerminalColors.Background)
                .border(1.dp, TerminalColors.PhosphorGreen)
                .clickable { onNavigate("scan") }
                .padding(vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "[SCAN]",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = if (isScanActive) TerminalColors.Background else TerminalColors.PhosphorGreen
            )
        }
        BottomNavSlot(
            label = if (pendingCount > 0) "INBOX($pendingCount)" else "INBOX",
            active = currentRoute == "review",
            highlightColor = if (pendingCount > 0 && currentRoute != "review") TerminalColors.Amber else null,
            modifier = Modifier.weight(1f),
            onClick = { onNavigate("review") }
        )
        BottomNavSlot(
            label = "PROFILE",
            active = isProfileActive,
            modifier = Modifier.weight(1f),
            onClick = { onNavigate("profile") }
        )
    }
}

@Composable
private fun BottomNavSlot(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    highlightColor: androidx.compose.ui.graphics.Color? = null,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (active) "[$label]" else label,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            fontSize = 10.sp,
            color = when {
                active -> TerminalColors.PhosphorGreen
                highlightColor != null -> highlightColor
                else -> TerminalColors.MutedText
            }
        )
    }
}
