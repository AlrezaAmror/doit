package id.doitsh.app.feature.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.doitsh.app.core.database.entity.TransactionType
import id.doitsh.app.core.designsystem.JetBrainsMonoFamily
import id.doitsh.app.core.designsystem.ShellPromptHeader
import id.doitsh.app.core.designsystem.TerminalButton
import id.doitsh.app.core.designsystem.TerminalColors
import id.doitsh.app.core.util.CurrencyFormatter
import id.doitsh.app.core.util.DateTimeUtil

@Composable
fun TransactionsScreen(
    uiState: TransactionsUiState,
    onSelectPeriod: (LsPeriodFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onDeleteTransaction: (Long) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ShellPromptHeader(path = "ls ${uiState.period.flag}")

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LsPeriodFilter.entries.forEach { period ->
                TerminalButton(
                    label = period.flag,
                    filled = uiState.period == period,
                    accentColor = if (uiState.period == period) TerminalColors.PhosphorGreen else TerminalColors.PhosphorDim,
                    onClick = { onSelectPeriod(period) }
                )
            }
        }

        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchChange,
            singleLine = true,
            placeholder = {
                Text("grep merchant / #kategori...", fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, color = TerminalColors.MutedText)
            },
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(TerminalColors.Surface)
                .border(1.dp, TerminalColors.Border)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "IN: ${CurrencyFormatter.formatIdr(uiState.totalFilteredIncome)}",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = TerminalColors.Cyan
            )
            Text(
                text = "OUT: ${CurrencyFormatter.formatIdr(uiState.totalFilteredExpense)}",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = TerminalColors.Red
            )
            Text(
                text = "${uiState.transactions.size} rows",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = TerminalColors.MutedText
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (uiState.transactions.isEmpty()) {
                item {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "(0 baris ditemukan pada filter ${uiState.period.flag})",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        color = TerminalColors.MutedText
                    )
                }
            } else {
                items(uiState.transactions, key = { it.id }) { tx ->
                    val isIncome = tx.type == TransactionType.INCOME
                    val accSlug = uiState.accountsById[tx.accountId]?.slug ?: "cash"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(TerminalColors.Surface)
                            .border(1.dp, TerminalColors.Border)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "[#${tx.id}] ${tx.merchantOrNote}",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = TerminalColors.PhosphorGreen
                            )
                            Text(
                                text = "${DateTimeUtil.formatDateTime(tx.timestampEpochMs)} · @$accSlug · #${tx.categorySlug} · ${tx.source.name}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = TerminalColors.MutedText
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (isIncome) "+${CurrencyFormatter.formatIdr(tx.amountIdr)}" else "-${CurrencyFormatter.formatIdr(tx.amountIdr)}",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (isIncome) TerminalColors.Cyan else TerminalColors.Red
                            )
                            Text(
                                text = "[rm ${tx.id}]",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = TerminalColors.Red,
                                modifier = Modifier.clickable { onDeleteTransaction(tx.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}
