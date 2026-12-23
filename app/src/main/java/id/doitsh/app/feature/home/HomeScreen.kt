package id.doitsh.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.doitsh.app.core.database.entity.TransactionType
import id.doitsh.app.core.designsystem.AsciiBox
import id.doitsh.app.core.designsystem.JetBrainsMonoFamily
import id.doitsh.app.core.designsystem.ShellPromptHeader
import id.doitsh.app.core.designsystem.TerminalButton
import id.doitsh.app.core.designsystem.TerminalColors
import id.doitsh.app.core.util.CurrencyFormatter
import id.doitsh.app.core.util.DateTimeUtil
import id.doitsh.app.feature.notification.DoitNotificationListenerService
import id.doitsh.app.feature.notification.NotificationPermissionHelper
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    chatState: DoitAiChatState = DoitAiChatState(),
    userHandle: String = "user",
    onNavigate: (String) -> Unit,
    onAddManual: (accountSlug: String, type: TransactionType, amountIdr: Long, note: String, categorySlug: String) -> Unit,
    onToggleHideNetWorth: () -> Unit = {},
    onSendChat: (String) -> Unit = {},
    onClearChat: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val listenerAlive by DoitNotificationListenerService.isServiceConnectedFlow.collectAsStateWithLifecycle()
    var hasAccess by remember { mutableStateOf(NotificationPermissionHelper.isNotificationAccessGranted(context)) }
    var resumeTick by remember { mutableIntStateOf(0) }
    var manualRebindTick by remember { mutableIntStateOf(0) }
    var isRebinding by remember { mutableStateOf(hasAccess && !listenerAlive) }
    var showAddDialog by remember { mutableStateOf(false) }
    var chatInput by remember { mutableStateOf("") }
    val chatScrollState = rememberScrollState()

    // Auto-scroll ke pesan terbaru setelah layout frame berikutnya selesai
    LaunchedEffect(chatState.messages.size, chatState.isLoading, chatState.errorMessage) {
        withFrameNanos { }
        chatScrollState.animateScrollTo(chatScrollState.maxValue)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAccess = NotificationPermissionHelper.isNotificationAccessGranted(context)
                manualRebindTick = 0
                resumeTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(hasAccess, listenerAlive, resumeTick, manualRebindTick) {
        if (!hasAccess || listenerAlive) {
            isRebinding = false
            if (listenerAlive) {
                manualRebindTick = 0
            }
            return@LaunchedEffect
        }
        if (resumeTick == 0 && manualRebindTick == 0) return@LaunchedEffect

        isRebinding = true
        if (manualRebindTick > 0) {
            NotificationPermissionHelper.forceRebindIfPermitted(context)
            delay(2_500L)
        } else {
            NotificationPermissionHelper.requestRebindIfPermitted(context)
            delay(1_500L)
            if (!DoitNotificationListenerService.isServiceConnected &&
                NotificationPermissionHelper.consumeAutoForceRebindAttempt()
            ) {
                NotificationPermissionHelper.forceRebindIfPermitted(context)
                delay(2_500L)
            }
        }
        isRebinding = false
    }

    val showOfflineBanner = !hasAccess || (!listenerAlive && (!isRebinding || manualRebindTick > 0))

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ShellPromptHeader(path = "home", userHandle = userHandle)
        }

        // Peringatan otomatis jika NotificationListenerService mati / izin dicabut
        if (showOfflineBanner) {
            item {
                AsciiBox(
                    title = "WARN: LISTENER OFFLINE",
                    borderColor = TerminalColors.Amber,
                    titleColor = TerminalColors.Amber
                ) {
                    Text(
                        text = when {
                            !hasAccess ->
                                "Izin Notification Access belum aktif. Transaksi bank/e-wallet otomatis tidak dapat dibaca."
                            isRebinding ->
                                "Menyambungkan ulang NotificationListenerService..."
                            manualRebindTick > 0 ->
                                if (NotificationPermissionHelper.isXiaomiOrHyperOs()) {
                                    "OS (HyperOS/MIUI) memblokir rebind otomatis. Aktifkan 'Background autostart' & baterai 'Tanpa pembatasan', atau matikan-nyalakan izin di Settings."
                                } else {
                                    "OS belum merespons rebind (sering terjadi setelah update APK/mode hemat daya). Coba matikan lalu nyalakan ulang izin di Settings."
                                }
                            else ->
                                "NotificationListenerService dimatikan OS. Ketuk REBIND atau cek pengecualian baterai."
                        },
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = TerminalColors.Amber
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!hasAccess) {
                            TerminalButton(
                                label = "BUKA SETTINGS",
                                accentColor = TerminalColors.Amber,
                                onClick = {
                                    NotificationPermissionHelper.openNotificationAccessSettings(context)
                                }
                            )
                        } else {
                            TerminalButton(
                                label = if (isRebinding) "REBINDING..." else "REBIND SERVICE",
                                accentColor = TerminalColors.Amber,
                                onClick = {
                                    if (!isRebinding) {
                                        hasAccess = NotificationPermissionHelper.isNotificationAccessGranted(context)
                                        if (hasAccess) {
                                            manualRebindTick++
                                        }
                                    }
                                }
                            )
                            TerminalButton(
                                label = "BUKA SETTINGS",
                                accentColor = TerminalColors.Cyan,
                                onClick = {
                                    NotificationPermissionHelper.openNotificationAccessSettings(context)
                                }
                            )
                        }
                    }
                    if (hasAccess && NotificationPermissionHelper.isXiaomiOrHyperOs()) {
                        Spacer(Modifier.height(6.dp))
                        TerminalButton(
                            label = "HYPEROS AUTOSTART",
                            accentColor = TerminalColors.PhosphorGreen,
                            onClick = {
                                NotificationPermissionHelper.openAutostartSettings(context)
                            }
                        )
                    }
                }
            }
        }

        item {
            AsciiBox(
                title = "RINGKASAN SALDO",
                trailingHeaderText = DateTimeUtil.currentYearMonth()
            ) {
                Text(
                    text = "TOTAL NET WORTH",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = TerminalColors.MutedText
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (uiState.hideNetWorth) "Rp ****" else CurrencyFormatter.formatIdr(uiState.totalNetWorthIdr),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = TerminalColors.PhosphorGreen
                    )
                    IconButton(onClick = onToggleHideNetWorth) {
                        Icon(
                            imageVector = if (uiState.hideNetWorth) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (uiState.hideNetWorth) "Tampilkan Ringkasan Saldo" else "Sembunyikan Ringkasan Saldo",
                            tint = TerminalColors.Cyan
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("MASUK (BLN)", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = TerminalColors.MutedText)
                        Text(
                            text = if (uiState.hideNetWorth) "+Rp ****" else CurrencyFormatter.formatIdr(uiState.monthIncomeIdr, showPlusSign = true),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = TerminalColors.Cyan
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("KELUAR (BLN)", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = TerminalColors.MutedText)
                        Text(
                            text = if (uiState.hideNetWorth) "-Rp ****" else "-${CurrencyFormatter.formatIdr(uiState.monthExpenseIdr)}",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = TerminalColors.Red
                        )
                    }
                }
            }
        }

        // Tombol aksi cepat (tidak semua harus via command)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TerminalButton(
                    label = "+ CATAT",
                    filled = true,
                    modifier = Modifier.weight(1f),
                    onClick = { showAddDialog = true }
                )
                TerminalButton(
                    label = "SCAN STRUK",
                    accentColor = TerminalColors.Cyan,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate("scan") }
                )
                TerminalButton(
                    label = "INBOX (${uiState.pendingNotificationCount})",
                    accentColor = if (uiState.pendingNotificationCount > 0) TerminalColors.Amber else TerminalColors.PhosphorGreen,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate("review") }
                )
            }
        }

        // Chatbot doit.ai (DeepSeek) langsung di Home
        item {
            AsciiBox(
                title = "DOIT.AI // ASISTEN KEUANGAN",
                trailingHeaderText = if (chatState.isConfigured) "ONLINE" else "NO KEY",
                borderColor = TerminalColors.Cyan,
                titleColor = TerminalColors.Cyan
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TerminalButton(
                        label = "Analisis bulan ini",
                        accentColor = TerminalColors.Cyan,
                        modifier = Modifier.weight(1f),
                        onClick = { onSendChat("Analisis pengeluaran dan pemasukan bulan ini secara singkat.") }
                    )
                    TerminalButton(
                        label = "Tips hemat",
                        accentColor = TerminalColors.PhosphorGreen,
                        modifier = Modifier.weight(1f),
                        onClick = { onSendChat("Beri 3 saran hemat praktis berdasarkan transaksi terbaruku.") }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .background(TerminalColors.Background)
                        .border(1.dp, TerminalColors.Border)
                        .verticalScroll(chatScrollState)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    chatState.messages.forEach { msg ->
                        val isAi = msg.role == "assistant"
                        Column {
                            Text(
                                text = if (isAi) "doit.ai>" else "$userHandle>",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = if (isAi) TerminalColors.Cyan else TerminalColors.PhosphorGreen
                            )
                            Text(
                                text = msg.content,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                color = if (isAi) TerminalColors.PhosphorDim else TerminalColors.PhosphorGreen
                            )
                        }
                    }
                    if (chatState.isLoading) {
                        Text(
                            text = "doit.ai> mengetik...",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            color = TerminalColors.Amber
                        )
                    }
                    chatState.errorMessage?.let { err ->
                        Text(
                            text = "[ERR] $err",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            color = TerminalColors.Red
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = chatInput,
                        onValueChange = { chatInput = it },
                        placeholder = {
                            Text("Tanya doit.ai...", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp)
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TerminalButton(
                        label = if (chatState.isLoading) "..." else "KIRIM",
                        filled = true,
                        accentColor = TerminalColors.Cyan,
                        onClick = {
                            if (chatInput.isNotBlank() && !chatState.isLoading) {
                                onSendChat(chatInput)
                                chatInput = ""
                            }
                        }
                    )
                    TerminalButton(
                        label = "CLR",
                        accentColor = TerminalColors.MutedText,
                        onClick = onClearChat
                    )
                }
            }
        }

        item {
            AsciiBox(title = "DOMPET & REKENING (${uiState.accounts.size})") {
                uiState.accounts.forEach { acc ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "@${acc.slug.padEnd(10)} ${acc.type.name}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            color = TerminalColors.PhosphorDim
                        )
                        Text(
                            text = CurrencyFormatter.formatIdr(acc.balanceIdr),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            color = TerminalColors.Cyan
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "┌─ TRANSAKSI TERBARU",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = TerminalColors.PhosphorGreen
                )
                Text(
                    text = "[ls --all ->]",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = TerminalColors.Cyan,
                    modifier = Modifier.clickable { onNavigate("ls") }
                )
            }
        }

        if (uiState.recentTransactions.isEmpty()) {
            item {
                Text(
                    text = "(belum ada transaksi. Ketik 'add -50000 kopi #food' atau tekan [+ CATAT])",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 12.sp,
                    color = TerminalColors.MutedText
                )
            }
        } else {
            items(uiState.recentTransactions, key = { it.id }) { tx ->
                val isIncome = tx.type == TransactionType.INCOME
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TerminalColors.Surface)
                        .border(1.dp, TerminalColors.Border)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "#${tx.id} ${tx.merchantOrNote}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            color = TerminalColors.PhosphorGreen
                        )
                        Text(
                            text = "${DateTimeUtil.formatDateTime(tx.timestampEpochMs)} · #${tx.categorySlug} · ${tx.source.name}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = TerminalColors.MutedText
                        )
                    }
                    Text(
                        text = if (isIncome) "+${CurrencyFormatter.formatIdr(tx.amountIdr)}" else "-${CurrencyFormatter.formatIdr(tx.amountIdr)}",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (isIncome) TerminalColors.Cyan else TerminalColors.Red
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        QuickAddTransactionDialog(
            accountSlugs = uiState.accounts.map { it.slug }.ifEmpty { listOf("cash") },
            onDismiss = { showAddDialog = false },
            onConfirm = { acc, type, amount, note, cat ->
                onAddManual(acc, type, amount, note, cat)
                showAddDialog = false
            }
        )
    }
}

@Composable
fun QuickAddTransactionDialog(
    accountSlugs: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String, TransactionType, Long, String, String) -> Unit
) {
    var selectedType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var categoryText by remember { mutableStateOf("food") }
    var accountSlug by remember { mutableStateOf(accountSlugs.firstOrNull() ?: "cash") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TerminalColors.Surface,
        title = {
            Text("CATAT TRANSAKSI MANUAL", fontFamily = JetBrainsMonoFamily, fontSize = 14.sp, color = TerminalColors.PhosphorGreen)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TerminalButton(
                        label = "KELUAR (-)",
                        accentColor = TerminalColors.Red,
                        filled = selectedType == TransactionType.EXPENSE,
                        onClick = { selectedType = TransactionType.EXPENSE }
                    )
                    TerminalButton(
                        label = "MASUK (+)",
                        accentColor = TerminalColors.Cyan,
                        filled = selectedType == TransactionType.INCOME,
                        onClick = { selectedType = TransactionType.INCOME }
                    )
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Nominal (Rp)", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Catatan / Merchant", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = categoryText,
                    onValueChange = { categoryText = it },
                    label = { Text("Kategori (food, transport, dll)", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = accountSlug,
                    onValueChange = { accountSlug = it },
                    label = { Text("Akun (${accountSlugs.take(4).joinToString(",")})", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp) },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TerminalButton(
                label = "SIMPAN",
                filled = true,
                onClick = {
                    val amt = amountText.toLongOrNull() ?: 0L
                    if (amt > 0L) {
                        onConfirm(
                            accountSlug.trim().lowercase().ifBlank { "cash" },
                            selectedType,
                            amt,
                            noteText.ifBlank { "Manual entry" },
                            categoryText.trim().lowercase().ifBlank { "other" }
                        )
                    }
                }
            )
        },
        dismissButton = {
            TerminalButton(label = "BATAL", accentColor = TerminalColors.Red, onClick = onDismiss)
        }
    )
}
