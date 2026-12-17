package id.doitsh.app.feature.rules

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
import id.doitsh.app.core.database.entity.MerchantCategoryRuleEntity
import id.doitsh.app.core.database.entity.ParserRuleEntity
import id.doitsh.app.core.database.entity.TransactionType
import id.doitsh.app.core.database.entity.WhitelistedPackageEntity
import id.doitsh.app.core.designsystem.AsciiBox
import id.doitsh.app.core.designsystem.JetBrainsMonoFamily
import id.doitsh.app.core.designsystem.ShellPromptHeader
import id.doitsh.app.core.designsystem.TerminalButton
import id.doitsh.app.core.designsystem.TerminalColors

@Composable
fun RulesScreen(
    uiState: RulesUiState,
    prefilledPackage: String? = null,
    prefilledSampleText: String? = null,
    onToggleRuleEnabled: (ParserRuleEntity) -> Unit,
    onToggleRuleAutoApprove: (ParserRuleEntity) -> Unit,
    onAddParserRule: (String, String, String, TransactionType, String) -> Unit,
    onDeleteParserRule: (Long) -> Unit,
    onAddMerchantRule: (String, String) -> Unit,
    onDeleteMerchantRule: (Long) -> Unit,
    onTogglePackageEnabled: (WhitelistedPackageEntity) -> Unit,
    onTogglePackageAutoApprove: (WhitelistedPackageEntity) -> Unit,
    onTestSample: (String, String, String) -> Unit
) {
    var tab by remember { mutableStateOf("rules") }
    var showAddRuleDialog by remember(prefilledPackage) { mutableStateOf(prefilledPackage != null) }

    var testPkg by remember(prefilledPackage) { mutableStateOf(prefilledPackage ?: "com.bca") }
    var testBody by remember(prefilledSampleText) {
        mutableStateOf(prefilledSampleText ?: "Pembayaran QRIS Rp 45.000 di KOPI KENANGAN berhasil.")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ShellPromptHeader(path = "rules")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TerminalButton(
                label = "REGEX (${uiState.parserRules.size})",
                filled = tab == "rules",
                modifier = Modifier.weight(1f),
                onClick = { tab = "rules" }
            )
            TerminalButton(
                label = "WHITELIST (${uiState.whitelistedPackages.size})",
                filled = tab == "whitelist",
                accentColor = TerminalColors.Cyan,
                modifier = Modifier.weight(1f),
                onClick = { tab = "whitelist" }
            )
            TerminalButton(
                label = "KATEGORI (${uiState.merchantRules.size})",
                filled = tab == "merchant",
                accentColor = TerminalColors.Amber,
                modifier = Modifier.weight(1f),
                onClick = { tab = "merchant" }
            )
        }

        // Tester cepat untuk memverifikasi regex terhadap teks notifikasi asli
        AsciiBox(title = "SIMULATOR TEST PARSER") {
            OutlinedTextField(
                value = testPkg,
                onValueChange = { testPkg = it },
                label = { Text("Package Name", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = testBody,
                onValueChange = { testBody = it },
                label = { Text("Teks Notifikasi", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TerminalButton(
                    label = "TEST REGEX",
                    accentColor = TerminalColors.Cyan,
                    onClick = { onTestSample(testPkg, "", testBody) }
                )
                TerminalButton(
                    label = "+ ATURAN BARU",
                    filled = true,
                    onClick = { showAddRuleDialog = true }
                )
            }
            uiState.testResultText?.let { res ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = res,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = if (res.startsWith("[MATCH")) TerminalColors.PhosphorGreen else TerminalColors.Amber
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            when (tab) {
                "rules" -> {
                    items(uiState.parserRules, key = { it.id }) { rule ->
                        AsciiBox(
                            title = rule.name,
                            trailingHeaderText = rule.packageName,
                            borderColor = if (rule.isEnabled) TerminalColors.Border else TerminalColors.MutedText
                        ) {
                            Text(
                                text = "Tipe: ${rule.transactionType} · Akun: @${rule.defaultAccountSlug} · AutoApprove: ${if (rule.autoApprove) "ON" else "OFF"}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = TerminalColors.Cyan
                            )
                            Text(
                                text = "Regex: ${rule.bodyRegex}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = TerminalColors.MutedText
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TerminalButton(
                                    label = if (rule.isEnabled) "AKTIF" else "NONAKTIF",
                                    accentColor = if (rule.isEnabled) TerminalColors.PhosphorGreen else TerminalColors.MutedText,
                                    onClick = { onToggleRuleEnabled(rule) }
                                )
                                TerminalButton(
                                    label = if (rule.autoApprove) "AUTO:ON" else "AUTO:OFF",
                                    accentColor = if (rule.autoApprove) TerminalColors.Amber else TerminalColors.PhosphorDim,
                                    onClick = { onToggleRuleAutoApprove(rule) }
                                )
                                if (!rule.isBuiltIn) {
                                    TerminalButton(
                                        label = "HAPUS",
                                        accentColor = TerminalColors.Red,
                                        onClick = { onDeleteParserRule(rule.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                "whitelist" -> {
                    items(uiState.whitelistedPackages, key = { it.packageName }) { pkg ->
                        AsciiBox(
                            title = pkg.displayName,
                            trailingHeaderText = pkg.packageName
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TerminalButton(
                                    label = if (pkg.isEnabled) "LISTEN: ON" else "LISTEN: OFF",
                                    filled = pkg.isEnabled,
                                    onClick = { onTogglePackageEnabled(pkg) }
                                )
                                TerminalButton(
                                    label = if (pkg.autoApprove) "AUTO-APPROVE: ON" else "REVIEW INBOX",
                                    accentColor = if (pkg.autoApprove) TerminalColors.Amber else TerminalColors.Cyan,
                                    onClick = { onTogglePackageAutoApprove(pkg) }
                                )
                            }
                        }
                    }
                }

                else -> {
                    item {
                        var kw by remember { mutableStateOf("") }
                        var cat by remember { mutableStateOf("food") }
                        AsciiBox(title = "+ KEYWORD AUTO-KATEGORI") {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = kw,
                                    onValueChange = { kw = it },
                                    label = { Text("Keyword") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = cat,
                                    onValueChange = { cat = it },
                                    label = { Text("Kategori") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            TerminalButton(
                                label = "TAMBAH KEYWORD",
                                filled = true,
                                onClick = {
                                    if (kw.isNotBlank() && cat.isNotBlank()) {
                                        onAddMerchantRule(kw, cat)
                                        kw = ""
                                    }
                                }
                            )
                        }
                    }
                    items(uiState.merchantRules, key = { it.id }) { m ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "\"${m.keyword}\" -> #${m.categorySlug}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                color = TerminalColors.PhosphorGreen
                            )
                            TerminalButton(
                                label = "RM",
                                accentColor = TerminalColors.Red,
                                onClick = { onDeleteMerchantRule(m.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddRuleDialog) {
        var name by remember { mutableStateOf("Custom Rule") }
        var pkg by remember(prefilledPackage) { mutableStateOf(prefilledPackage ?: "com.bca") }
        var acc by remember { mutableStateOf("bca") }
        var type by remember { mutableStateOf(TransactionType.EXPENSE) }
        var regex by remember { mutableStateOf("""(?:Rp|IDR)\s*([0-9.,]+)\s+(?:di|ke)\s+([A-Za-z0-9 .,'&/-]+)""") }

        AlertDialog(
            onDismissRequest = { showAddRuleDialog = false },
            containerColor = TerminalColors.Surface,
            title = { Text("TAMBAH PARSER RULE", fontFamily = JetBrainsMonoFamily, fontSize = 13.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Aturan") })
                    OutlinedTextField(value = pkg, onValueChange = { pkg = it }, label = { Text("Package Name") })
                    OutlinedTextField(value = acc, onValueChange = { acc = it }, label = { Text("Default Account Slug") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TerminalButton(
                            label = "EXPENSE",
                            accentColor = TerminalColors.Red,
                            filled = type == TransactionType.EXPENSE,
                            onClick = { type = TransactionType.EXPENSE }
                        )
                        TerminalButton(
                            label = "INCOME",
                            accentColor = TerminalColors.Cyan,
                            filled = type == TransactionType.INCOME,
                            onClick = { type = TransactionType.INCOME }
                        )
                    }
                    OutlinedTextField(value = regex, onValueChange = { regex = it }, label = { Text("Body Regex (Group 1=Nominal, Group 2=Merchant)") })
                }
            },
            confirmButton = {
                TerminalButton(
                    label = "SIMPAN",
                    filled = true,
                    onClick = {
                        if (name.isNotBlank() && pkg.isNotBlank() && regex.isNotBlank()) {
                            onAddParserRule(name, pkg, acc, type, regex)
                            showAddRuleDialog = false
                        }
                    }
                )
            },
            dismissButton = {
                TerminalButton(label = "BATAL", accentColor = TerminalColors.Red, onClick = { showAddRuleDialog = false })
            }
        )
    }
}
