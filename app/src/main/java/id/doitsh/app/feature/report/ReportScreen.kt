package id.doitsh.app.feature.report

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.doitsh.app.core.designsystem.AsciiBox
import id.doitsh.app.core.designsystem.AsciiProgressBar
import id.doitsh.app.core.designsystem.JetBrainsMonoFamily
import id.doitsh.app.core.designsystem.ShellPromptHeader
import id.doitsh.app.core.designsystem.TerminalButton
import id.doitsh.app.core.designsystem.TerminalColors
import id.doitsh.app.core.util.CurrencyFormatter

@Composable
fun ReportScreen(
    uiState: ReportUiState,
    onSelectPeriod: (ReportPeriod) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ShellPromptHeader(path = "report ${uiState.period.flag}")
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportPeriod.entries.forEach { period ->
                    TerminalButton(
                        label = period.flag,
                        filled = uiState.period == period,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectPeriod(period) }
                    )
                }
            }
        }

        item {
            AsciiBox(title = "RINGKASAN ${uiState.period.label.uppercase()}") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("PEMASUKAN", fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, color = TerminalColors.MutedText)
                    Text(
                        text = CurrencyFormatter.formatIdr(uiState.totalIncomeIdr, showPlusSign = true),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = TerminalColors.Cyan
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("PENGELUARAN", fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, color = TerminalColors.MutedText)
                    Text(
                        text = "-${CurrencyFormatter.formatIdr(uiState.totalExpenseIdr)}",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = TerminalColors.Red
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("NET CASHFLOW", fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, color = TerminalColors.PhosphorGreen)
                    Text(
                        text = CurrencyFormatter.formatIdr(uiState.netSavingsIdr, showPlusSign = true),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (uiState.netSavingsIdr >= 0) TerminalColors.PhosphorGreen else TerminalColors.Red
                    )
                }
            }
        }

        item {
            AsciiBox(title = "ASCII BREAKDOWN PENGELUARAN") {
                if (uiState.categoryBreakdowns.isEmpty()) {
                    Text(
                        text = "(belum ada pengeluaran pada periode ini)",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        color = TerminalColors.MutedText
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.categoryBreakdowns.forEach { item ->
                            AsciiProgressBar(
                                label = item.categorySlug,
                                percent = item.sharePercent,
                                trailingText = CurrencyFormatter.formatCompactIdr(item.totalIdr),
                                barColor = if (item.sharePercent >= 50) TerminalColors.Red else TerminalColors.PhosphorGreen
                            )
                        }
                    }
                }
            }
        }
    }
}
