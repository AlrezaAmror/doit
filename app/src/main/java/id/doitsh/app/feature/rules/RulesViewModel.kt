package id.doitsh.app.feature.rules

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.doitsh.app.core.database.dao.RulesDao
import id.doitsh.app.core.database.entity.MerchantCategoryRuleEntity
import id.doitsh.app.core.database.entity.ParserRuleEntity
import id.doitsh.app.core.database.entity.TransactionType
import id.doitsh.app.core.database.entity.WhitelistedPackageEntity
import id.doitsh.app.domain.parser.ParseOutcome
import id.doitsh.app.domain.parser.ParserEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RulesUiState(
    val parserRules: List<ParserRuleEntity> = emptyList(),
    val merchantRules: List<MerchantCategoryRuleEntity> = emptyList(),
    val whitelistedPackages: List<WhitelistedPackageEntity> = emptyList(),
    val testResultText: String? = null
)

@HiltViewModel
class RulesViewModel @Inject constructor(
    private val rulesDao: RulesDao,
    private val parserEngine: ParserEngine
) : ViewModel() {

    private val testResultFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<RulesUiState> = combine(
        rulesDao.observeParserRules(),
        rulesDao.observeMerchantRules(),
        rulesDao.observeWhitelistedPackages(),
        testResultFlow
    ) { rules, merchantRules, packages, testResult ->
        RulesUiState(
            parserRules = rules,
            merchantRules = merchantRules,
            whitelistedPackages = packages,
            testResultText = testResult
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RulesUiState())

    fun toggleRuleEnabled(rule: ParserRuleEntity) {
        viewModelScope.launch { rulesDao.updateParserRule(rule.copy(isEnabled = !rule.isEnabled)) }
    }

    fun toggleRuleAutoApprove(rule: ParserRuleEntity) {
        viewModelScope.launch { rulesDao.updateParserRule(rule.copy(autoApprove = !rule.autoApprove)) }
    }

    fun addParserRule(
        name: String,
        packageName: String,
        accountSlug: String,
        type: TransactionType,
        bodyRegex: String,
        amountGroup: Int = 1,
        merchantGroup: Int? = 2
    ) {
        viewModelScope.launch {
            rulesDao.insertParserRule(
                ParserRuleEntity(
                    name = name,
                    packageName = packageName.trim(),
                    defaultAccountSlug = accountSlug.trim().lowercase(),
                    transactionType = type,
                    bodyRegex = bodyRegex,
                    amountGroupIndex = amountGroup,
                    merchantGroupIndex = merchantGroup,
                    priority = 5,
                    isBuiltIn = false
                )
            )
        }
    }

    fun deleteParserRule(id: Long) {
        viewModelScope.launch { rulesDao.deleteParserRule(id) }
    }

    fun addMerchantRule(keyword: String, categorySlug: String) {
        viewModelScope.launch {
            rulesDao.insertMerchantRule(
                MerchantCategoryRuleEntity(
                    keyword = keyword.trim().lowercase(),
                    categorySlug = categorySlug.trim().lowercase(),
                    priority = 1
                )
            )
        }
    }

    fun deleteMerchantRule(id: Long) {
        viewModelScope.launch { rulesDao.deleteMerchantRule(id) }
    }

    fun togglePackageEnabled(pkg: WhitelistedPackageEntity) {
        viewModelScope.launch { rulesDao.updateWhitelistedPackage(pkg.copy(isEnabled = !pkg.isEnabled)) }
    }

    fun togglePackageAutoApprove(pkg: WhitelistedPackageEntity) {
        viewModelScope.launch { rulesDao.updateWhitelistedPackage(pkg.copy(autoApprove = !pkg.autoApprove)) }
    }

    fun testSampleNotification(packageName: String, title: String, body: String) {
        val outcome = parserEngine.parse(
            packageName = packageName,
            title = title,
            body = body,
            rules = uiState.value.parserRules,
            merchantRules = uiState.value.merchantRules
        )
        testResultFlow.value = when (outcome) {
            is ParseOutcome.Matched ->
                "[MATCH: ${outcome.rule.name}] ${outcome.type} Rp ${outcome.amountIdr} | ${outcome.merchant} | #${outcome.suggestedCategorySlug}"
            is ParseOutcome.Unmatched ->
                "[UNMATCHED] ${outcome.reason}"
        }
    }
}
