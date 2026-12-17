package id.doitsh.app.feature.budget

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
fun BudgetScreen(
    uiState: BudgetUiState,
    onSetBudget: (categorySlug: String, limitIdr: Long) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ShellPromptHeader(path = "budget (${uiState.yearMonth})")

        TerminalButton(
            label = "+ SET BUDGET BULANAN",
            filled = true,
            onClick = { showDialog = true }
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (uiState.items.isEmpty()) {
                item {
                    AsciiBox(title = "BELUM ADA BUDGET") {
                        Text(
                            text = "Ketik 'budget set food 1500000' atau tekan tombol di atas untuk memantau peringatan 80% & 100%.",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            color = TerminalColors.MutedText
                        )
                    }
                }
            } else {
                items(uiState.items, key = { it.categorySlug }) { item ->
                    val color = when (item.alertLevel) {
                        BudgetAlertLevel.EXCEEDED_100 -> TerminalColors.Red
                        BudgetAlertLevel.WARNING_80 -> TerminalColors.Amber
                        BudgetAlertLevel.NORMAL -> TerminalColors.PhosphorGreen
                    }
                    val statusTag = when (item.alertLevel) {
                        BudgetAlertLevel.EXCEEDED_100 -> "[EXCEEDED 100%]"
                        BudgetAlertLevel.WARNING_80 -> "[WARN >=80%]"
                        BudgetAlertLevel.NORMAL -> "[OK]"
                    }

                    AsciiBox(
                        title = "#${item.categorySlug}",
                        trailingHeaderText = statusTag,
                        borderColor = color,
                        titleColor = color
                    ) {
                        AsciiProgressBar(
                            label = item.categorySlug,
                            percent = item.percent,
                            trailingText = "${item.percent}%",
                            barColor = color
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Terpakai: ${CurrencyFormatter.formatIdr(item.spentIdr)}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = color
                            )
                            Text(
                                text = "Limit: ${CurrencyFormatter.formatIdr(item.limitIdr)}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = TerminalColors.Cyan
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        var cat by remember { mutableStateOf("food") }
        var limit by remember { mutableStateOf("1500000") }
        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = TerminalColors.Surface,
            title = { Text("SET BUDGET BULANAN", fontFamily = JetBrainsMonoFamily, fontSize = 13.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = cat, onValueChange = { cat = it }, label = { Text("Kategori (contoh: food)") })
                    OutlinedTextField(value = limit, onValueChange = { limit = it.filter(Char::isDigit) }, label = { Text("Limit Rupiah") })
                }
            },
            confirmButton = {
                TerminalButton(
                    label = "SIMPAN",
                    filled = true,
                    onClick = {
                        val amt = limit.toLongOrNull() ?: 0L
                        if (cat.isNotBlank() && amt > 0L) {
                            onSetBudget(cat.trim().lowercase(), amt)
                            showDialog = false
                        }
                    }
                )
            },
            dismissButton = {
                TerminalButton(label = "BATAL", accentColor = TerminalColors.Red, onClick = { showDialog = false })
            }
        )
    }
}
