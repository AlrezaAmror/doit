package id.doitsh.app.feature.notification

import android.app.Notification
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class DoitNotificationListenerService : NotificationListenerService() {

    @Inject lateinit var rulesDao: RulesDao
    @Inject lateinit var inboxDao: NotificationInboxDao
    @Inject lateinit var parserEngine: ParserEngine
    @Inject lateinit var ledgerRepository: LedgerRepository
    @Inject lateinit var settingsDataStore: SettingsDataStore

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        super.onListenerConnected()
        isServiceConnected = true
        serviceScope.launch { enforcePrivacyRetentionPolicy() }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        isServiceConnected = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        // Abaikan notifikasi ongoing/progress bar agar tidak bising
        val flags = sbn.notification.flags
        if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = sbn.notification.extras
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
                    // Simpan di log unparsed agar user dapat membuat aturan regex baru dari contoh ini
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
        isServiceConnected = false
        serviceScope.cancel()
    }

    companion object {
        @Volatile
        var isServiceConnected: Boolean = false
            private set
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED &&
            NotificationPermissionHelper.isNotificationAccessGranted(context)
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                NotificationListenerService.requestRebind(
                    ComponentName(context, DoitNotificationListenerService::class.java)
                )
            }
        }
    }
}

object NotificationPermissionHelper {
    fun isNotificationAccessGranted(context: Context): Boolean {
        val enabledListeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val flat = ComponentName(context, DoitNotificationListenerService::class.java).flattenToString()
        return enabledListeners.split(":").any { it.equals(flat, ignoreCase = true) }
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

    fun requestIgnoreBatteryOptimizations(context: Context) {
        val intent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            android.net.Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun requestRebindIfPermitted(context: Context) {
        if (isNotificationAccessGranted(context)) {
            NotificationListenerService.requestRebind(
                ComponentName(context, DoitNotificationListenerService::class.java)
            )
        }
    }
}
