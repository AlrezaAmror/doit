package id.doitsh.app.feature.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.doitsh.app.core.database.dao.NotificationInboxDao
import id.doitsh.app.core.database.entity.AccountEntity
import id.doitsh.app.core.database.entity.CategoryEntity
import id.doitsh.app.core.database.entity.PendingNotificationEntity
import id.doitsh.app.core.database.entity.UnparsedLogEntity
import id.doitsh.app.data.repository.LedgerRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReviewUiState(
    val pendingItems: List<PendingNotificationEntity> = emptyList(),
    val unparsedLogs: List<UnparsedLogEntity> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList()
)

@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val ledgerRepository: LedgerRepository,
    private val inboxDao: NotificationInboxDao
) : ViewModel() {

    val uiState: StateFlow<ReviewUiState> = combine(
        ledgerRepository.observePendingNotifications(),
        ledgerRepository.observeUnparsedLogs(),
        ledgerRepository.observeAccounts(),
        ledgerRepository.observeCategories()
    ) { pending, unparsed, accounts, categories ->
        ReviewUiState(
            pendingItems = pending,
            unparsedLogs = unparsed,
            accounts = accounts,
            categories = categories
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReviewUiState())

    fun approve(
        item: PendingNotificationEntity,
        amountIdr: Long = item.parsedAmountIdr,
        categorySlug: String = "other",
        accountSlug: String = item.suggestedAccountSlug,
        merchant: String = item.parsedMerchant
    ) {
        viewModelScope.launch {
            ledgerRepository.approvePendingNotification(
                pending = item,
                editedAmountIdr = amountIdr,
                editedCategorySlug = categorySlug,
                editedAccountSlug = accountSlug,
                editedMerchant = merchant
            )
        }
    }

    fun approveAll(categoryByPendingId: Map<Long, String> = emptyMap()) {
        viewModelScope.launch {
            uiState.value.pendingItems.forEach { item ->
                ledgerRepository.approvePendingNotification(
                    pending = item,
                    editedCategorySlug = categoryByPendingId[item.id] ?: "other"
                )
            }
        }
    }

    fun reject(id: Long) {
        viewModelScope.launch { ledgerRepository.rejectPendingNotification(id) }
    }

    fun deleteUnparsedLog(id: Long) {
        viewModelScope.launch { inboxDao.deleteUnparsedLog(id) }
    }
}
