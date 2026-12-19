package id.doitsh.app.feature.notification

import android.app.Notification
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.AndroidEntryPoint
import id.doitsh.app.core.database.dao.NotificationInboxDao
import id.doitsh.app.core.database.dao.RulesDao
import id.doitsh.app.core.database.entity.PendingNotificationEntity
import id.doitsh.app.core.database.entity.PendingStatus
import id.doitsh.app.core.database.entity.TransactionSource
import id.doitsh.app.core.database.entity.UnparsedLogEntity
import id.doitsh.app.core.datastore.SettingsDataStore
import id.doitsh.app.core.util.DeduplicationHasher
import id.doitsh.app.data.repository.LedgerRepository
import id.doitsh.app.domain.parser.ParseOutcome
import id.doitsh.app.domain.parser.ParserEngine
import id.doitsh.app.domain.parser.SensitiveNotificationFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

@AndroidEntryPoint
class DoitNotificationListenerService : NotificationListenerService() {

    @Inject lateinit var rulesDao: RulesDao
    @Inject lateinit var inboxDao: NotificationInboxDao
    @Inject lateinit var parserEngine: ParserEngine
    @Inject lateinit var ledgerRepository: LedgerRepository
    @Inject lateinit var settingsDataStore: SettingsDataStore

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val instanceId: Long = nextInstanceId.incrementAndGet()

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeInstanceId = instanceId
        _isServiceConnected.value = true
        NotificationPermissionHelper.resetAutoForceRebindAttempt()
        serviceScope.launch { enforcePrivacyRetentionPolicy() }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (activeInstanceId == instanceId) {
            _isServiceConnected.value = false
        }
        val now = System.currentTimeMillis()
        if (now - lastDisconnectRebindAtMs >= 5_000L) {
            lastDisconnectRebindAtMs = now
            NotificationPermissionHelper.requestRebindIfPermitted(applicationContext)
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        activeInstanceId = instanceId
        _isServiceConnected.value = true
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        // Abaikan notifikasi ongoing/progress bar agar tidak bising
        val flags = sbn.notification.flags
        if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val shortText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val body = (bigText ?: shortText).orEmpty().trim()

        if (title.isBlank() && body.isBlank()) return
        val postTime = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()

        serviceScope.launch {
            // 1. Privasi: Hanya proses notifikasi dari package whitelist yang aktif
            val whitelisted = rulesDao.findWhitelistedPackage(pkg) ?: return@launch
            if (!whitelisted.isEnabled) return@launch

            // 2. Dedup: Abaikan notifikasi duplikat dalam jendela 2 menit
            val dedupHash = DeduplicationHasher.computeHash(pkg, title, body, postTime)
            if (inboxDao.existsByDedupHash(dedupHash)) return@launch

            // 3. Jalankan parser berbasis aturan (Room)
            val rules = rulesDao.getEnabledRulesForPackage(pkg)
            val merchantRules = rulesDao.getMerchantRulesOnce()

            when (val outcome = parserEngine.parse(pkg, title, body, rules, merchantRules)) {
                is ParseOutcome.Matched -> {
                    val shouldAutoApprove = whitelisted.autoApprove || outcome.rule.autoApprove
                    val pendingEntity = PendingNotificationEntity(
                        packageName = pkg,
                        appLabel = whitelisted.displayName,
                        rawTitle = title,
                        rawText = body,
                        dedupHash = dedupHash,
                        parsedType = outcome.type,
                        parsedAmountIdr = outcome.amountIdr,
                        parsedMerchant = outcome.merchant,
                        parsedBalanceIdr = outcome.balanceIdr,
                        suggestedCategorySlug = outcome.suggestedCategorySlug,
                        suggestedAccountSlug = outcome.suggestedAccountSlug,
                        matchedRuleId = outcome.rule.id,
                        status = if (shouldAutoApprove) PendingStatus.APPROVED else PendingStatus.PENDING,
                        receivedAtEpochMs = postTime
                    )

                    val insertedRowId = inboxDao.insertPending(pendingEntity)
                    if (insertedRowId > 0L && shouldAutoApprove) {
                        ledgerRepository.recordTransaction(
                            accountSlug = outcome.suggestedAccountSlug,
                            type = outcome.type,
                            amountIdr = outcome.amountIdr,
                            merchantOrNote = outcome.merchant,
                            categorySlug = outcome.suggestedCategorySlug,
                            source = TransactionSource.NOTIFICATION,
                            sourcePackage = pkg,
                            exactBalanceOverrideIdr = outcome.balanceIdr,
                            timestampEpochMs = postTime
                        )
                    }
                }

                is ParseOutcome.Unmatched -> {
                    // Privasi & Keamanan: jangan pernah simpan notifikasi OTP / kode verifikasi ke DB
                    if (!SensitiveNotificationFilter.isSensitiveOtpOrAuth(title, body)) {
                        inboxDao.insertUnparsedLog(
                            UnparsedLogEntity(
                                packageName = pkg,
                                rawTitle = title,
                                rawText = body,
                                reason = outcome.reason,
                                receivedAtEpochMs = postTime
                            )
                        )
                    }
                }
            }

            enforcePrivacyRetentionPolicy()
        }
    }

    private suspend fun enforcePrivacyRetentionPolicy() {
        val settings = settingsDataStore.settingsFlow.first()
        val retentionDays = settings.rawRetentionDays.coerceIn(1, 7)
        val cutoff = System.currentTimeMillis() - retentionDays * 24L * 60L * 60L * 1000L
        inboxDao.redactOldRawTexts(cutoff)
        inboxDao.purgeOldResolved(cutoff)
        inboxDao.purgeOldUnparsedLogs(cutoff)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (activeInstanceId == instanceId) {
            _isServiceConnected.value = false
        }
        serviceScope.cancel()
    }

    companion object {
        private val nextInstanceId = AtomicLong(0L)
        @Volatile
        private var activeInstanceId: Long = 0L
        @Volatile
        private var lastDisconnectRebindAtMs: Long = 0L

        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnectedFlow: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

        val isServiceConnected: Boolean
            get() = _isServiceConnected.value
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            NotificationPermissionHelper.requestRebindIfPermitted(context)
        }
    }
}

object NotificationPermissionHelper {
    private val autoForceRebindAttempted = AtomicBoolean(false)
    private val forceRebinding = AtomicBoolean(false)

    private fun listenerComponent(context: Context): ComponentName =
        ComponentName(context, DoitNotificationListenerService::class.java)

    fun consumeAutoForceRebindAttempt(): Boolean =
        autoForceRebindAttempted.compareAndSet(false, true)

    fun resetAutoForceRebindAttempt() {
        autoForceRebindAttempted.set(false)
    }

    fun ensureComponentEnabled(context: Context) {
        runCatching {
            val pm = context.applicationContext.packageManager
            val component = listenerComponent(context)
            if (pm.getComponentEnabledSetting(component) == PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                pm.setComponentEnabledSetting(
                    component,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }

    fun isNotificationAccessGranted(context: Context): Boolean {
        val component = listenerComponent(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (nm != null) {
                return nm.isNotificationListenerAccessGranted(component)
            }
        }
        return NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
    }

    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openNotificationAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun isXiaomiOrHyperOs(): Boolean {
        val m = Build.MANUFACTURER.orEmpty().lowercase()
        val b = Build.BRAND.orEmpty().lowercase()
        return m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") ||
            b.contains("xiaomi") || b.contains("redmi") || b.contains("poco")
    }

    fun openAutostartSettings(context: Context) {
        val candidates = listOf(
            Intent().setComponent(
                ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity"
                )
            ),
            Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT),
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.parse("package:${context.packageName}")
            )
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val opened = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (opened) return
        }
    }

    fun requestIgnoreBatteryOptimizations(context: Context) {
        val intent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            android.net.Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun requestRebindIfPermitted(context: Context): Boolean {
        ensureComponentEnabled(context)
        if (!isNotificationAccessGranted(context)) return false
        if (DoitNotificationListenerService.isServiceConnected) return true
        return runCatching {
            NotificationListenerService.requestRebind(listenerComponent(context))
            true
        }.getOrDefault(false)
    }

    /**
     * Force-rebind untuk mengatasi binding stale di Android (sering terjadi setelah update APK
     * atau saat OS mengabaikan requestRebind biasa). Toggle komponen DISABLED -> ENABLED dengan
     * jeda singkat agar NotificationManagerService memutus binding lama dan membuat koneksi baru
     * tanpa mencabut izin Notification Access user.
     */
    suspend fun forceRebindIfPermitted(context: Context): Boolean {
        val appContext = context.applicationContext
        ensureComponentEnabled(appContext)
        if (!isNotificationAccessGranted(appContext)) return false
        if (DoitNotificationListenerService.isServiceConnected) return true

        if (!forceRebinding.compareAndSet(false, true)) return false

        val pm = appContext.packageManager
        val component = listenerComponent(appContext)
        return withContext(NonCancellable + Dispatchers.IO) {
            try {
                runCatching {
                    pm.setComponentEnabledSetting(
                        component,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                    try {
                        delay(300L)
                    } finally {
                        pm.setComponentEnabledSetting(
                            component,
                            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                            PackageManager.DONT_KILL_APP
                        )
                    }
                    delay(150L)
                    NotificationListenerService.requestRebind(component)
                    true
                }.getOrDefault(false)
            } finally {
                forceRebinding.set(false)
            }
        }
    }
}
