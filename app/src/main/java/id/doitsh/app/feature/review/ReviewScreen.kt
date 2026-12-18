package id.doitsh.app.feature.review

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.doitsh.app.core.database.entity.CategoryEntity
import id.doitsh.app.core.database.entity.PendingNotificationEntity
import id.doitsh.app.core.database.entity.TransactionType
import id.doitsh.app.core.database.entity.UnparsedLogEntity
import id.doitsh.app.core.designsystem.AsciiBox
import id.doitsh.app.core.designsystem.JetBrainsMonoFamily
import id.doitsh.app.core.designsystem.ShellPromptHeader
import id.doitsh.app.core.designsystem.TerminalButton
import id.doitsh.app.core.designsystem.TerminalColors
import id.doitsh.app.core.util.CurrencyFormatter
import id.doitsh.app.core.util.DateTimeUtil
import id.doitsh.app.domain.parser.DefaultSeedData

private const val DEFAULT_PENDING_CATEGORY = "other"

@Composable
fun ReviewScreen(
    uiState: ReviewUiState,
    onApprove: (PendingNotificationEntity, Long, String, String, String) -> Unit,
    onApproveAll: (categoryByPendingId: Map<Long, String>) -> Unit,
    onReject: (Long) -> Unit,
    onDeleteUnparsed: (Long) -> Unit,
    onCreateRuleFromUnparsed: (UnparsedLogEntity) -> Unit
) {
    var activeTab by remember { mutableStateOf("pending") }
    var editingItem by remember { mutableStateOf<PendingNotificationEntity?>(null) }
    // Kategori pilihan user per item pending; item yang belum dipilih memakai DEFAULT_PENDING_CATEGORY.
    val selectedCategories = remember { mutableStateMapOf<Long, String>() }
    fun categoryFor(item: PendingNotificationEntity): String =
        selectedCategories[item.id] ?: DEFAULT_PENDING_CATEGORY

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ShellPromptHeader(path = "review")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TerminalButton(
                label = "PENDING (${uiState.pendingItems.size})",
                filled = activeTab == "pending",
                accentColor = TerminalColors.Amber,
                modifier = Modifier.weight(1f),
                onClick = { activeTab = "pending" }
            )
            TerminalButton(
                label = "UNPARSED (${uiState.unparsedLogs.size})",
                filled = activeTab == "unparsed",
                accentColor = TerminalColors.Red,
                modifier = Modifier.weight(1f),
                onClick = { activeTab = "unparsed" }
            )
        }

        if (activeTab == "pending") {
            if (uiState.pendingItems.isNotEmpty()) {
                TerminalButton(
                    label = "APPROVE ALL (${uiState.pendingItems.size})",
                    accentColor = TerminalColors.PhosphorGreen,
                    onClick = {
                        onApproveAll(uiState.pendingItems.associate { it.id to categoryFor(it) })
                        selectedCategories.clear()
                    }
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (uiState.pendingItems.isEmpty()) {
                    item {
                        AsciiBox(title = "INBOX BERSIH") {
                            Text(
                                text = "Tidak ada notifikasi transaksi yang menunggu konfirmasi.",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                color = TerminalColors.MutedText
                            )
                        }
                    }
                } else {
                    items(uiState.pendingItems, key = { it.id }) { item ->
                        val isIncome = item.parsedType == TransactionType.INCOME
                        AsciiBox(
                            title = item.appLabel.uppercase(),
                            trailingHeaderText = DateTimeUtil.formatTime(item.receivedAtEpochMs),
                            borderColor = TerminalColors.Amber,
                            titleColor = TerminalColors.Amber
                        ) {
                            Text(
                                text = "${if (isIncome) "+" else "-"}${CurrencyFormatter.formatIdr(item.parsedAmountIdr)} · ${item.parsedMerchant}",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = if (isIncome) TerminalColors.Cyan else TerminalColors.Red
                            )
                            Text(
                                text = "Akun: @${item.suggestedAccountSlug}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = TerminalColors.PhosphorDim
                            )
                            Spacer(Modifier.height(4.dp))
                            CategoryPicker(
                                selectedSlug = categoryFor(item),
                                categories = uiState.categories,
                                onSelect = { selectedCategories[item.id] = it }
                            )
                            val suggested = item.suggestedCategorySlug
                            if (suggested != DEFAULT_PENDING_CATEGORY && suggested != categoryFor(item)) {
                                Text(
                                    text = "saran: #$suggested [pakai]",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = TerminalColors.Cyan,
                                    modifier = Modifier
                                        .clickable { selectedCategories[item.id] = suggested }
                                        .padding(vertical = 4.dp)
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "> \"${item.rawText}\"",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = TerminalColors.MutedText
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TerminalButton(
                                    label = "OK",
                                    filled = true,
                                    onClick = {
                                        onApprove(
                                            item,
                                            item.parsedAmountIdr,
                                            categoryFor(item),
                                            item.suggestedAccountSlug,
                                            item.parsedMerchant
                                        )
                                        selectedCategories.remove(item.id)
                                    }
                                )
                                TerminalButton(
                                    label = "EDIT",
                                    accentColor = TerminalColors.Cyan,
                                    onClick = { editingItem = item }
                                )
                                TerminalButton(
                                    label = "TOLAK",
                                    accentColor = TerminalColors.Red,
                                    onClick = {
                                        onReject(item.id)
                                        selectedCategories.remove(item.id)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (uiState.unparsedLogs.isEmpty()) {
                    item {
                        AsciiBox(title = "LOG UNPARSED KOSONG") {
                            Text(
                                text = "Semua notifikasi whitelist berhasil dikenali atau belum ada log baru.",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                color = TerminalColors.MutedText
                            )
                        }
                    }
                } else {
                    items(uiState.unparsedLogs, key = { it.id }) { log ->
                        AsciiBox(
                            title = log.packageName,
                            trailingHeaderText = DateTimeUtil.formatTime(log.receivedAtEpochMs),
                            borderColor = TerminalColors.Red,
                            titleColor = TerminalColors.Red
                        ) {
                            Text(
                                text = "${log.rawTitle}: ${log.rawText}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = TerminalColors.PhosphorDim
                            )
                            Text(
                                text = "Alasan: ${log.reason}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = TerminalColors.Amber
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TerminalButton(
                                    label = "BUAT ATURAN",
                                    accentColor = TerminalColors.Cyan,
                                    onClick = { onCreateRuleFromUnparsed(log) }
                                )
                                TerminalButton(
                                    label = "HAPUS",
                                    accentColor = TerminalColors.Red,
                                    onClick = { onDeleteUnparsed(log.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingItem?.let { item ->
        var amount by remember(item.id) { mutableStateOf(item.parsedAmountIdr.toString()) }
        var merchant by remember(item.id) { mutableStateOf(item.parsedMerchant) }
        var category by remember(item.id) { mutableStateOf(categoryFor(item)) }
        var account by remember(item.id) { mutableStateOf(item.suggestedAccountSlug) }

        AlertDialog(
            onDismissRequest = { editingItem = null },
            containerColor = TerminalColors.Surface,
            title = {
                Text("EDIT SEBELUM KONFIRMASI", fontFamily = JetBrainsMonoFamily, fontSize = 13.sp, color = TerminalColors.Cyan)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = amount, onValueChange = { amount = it.filter(Char::isDigit) }, label = { Text("Nominal") })
                    OutlinedTextField(value = merchant, onValueChange = { merchant = it }, label = { Text("Merchant") })
                    CategoryPicker(
                        selectedSlug = category,
                        categories = uiState.categories,
                        onSelect = { category = it }
                    )
                    OutlinedTextField(value = account, onValueChange = { account = it }, label = { Text("Akun") })
                }
            },
            confirmButton = {
                TerminalButton(
                    label = "KONFIRMASI",
                    filled = true,
                    onClick = {
                        onApprove(
                            item,
                            amount.toLongOrNull() ?: item.parsedAmountIdr,
                            category.trim().lowercase().ifBlank { DEFAULT_PENDING_CATEGORY },
                            account.trim().lowercase().ifBlank { "cash" },
                            merchant.ifBlank { item.parsedMerchant }
                        )
                        selectedCategories.remove(item.id)
                        editingItem = null
                    }
                )
            },
            dismissButton = {
                TerminalButton(label = "BATAL", accentColor = TerminalColors.Red, onClick = { editingItem = null })
            }
        )
    }
}

@Composable
private fun CategoryPicker(
    selectedSlug: String,
    categories: List<CategoryEntity>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val options = remember(categories, selectedSlug) {
        val base = categories.ifEmpty { DefaultSeedData.defaultCategories() }
        if (base.any { it.slug == selectedSlug }) {
            base
        } else {
            listOf(CategoryEntity(slug = selectedSlug, displayName = selectedSlug)) + base
        }
    }
    val selectedCategory = options.firstOrNull { it.slug == selectedSlug }
    val displayLabel = if (selectedCategory != null && selectedCategory.displayName != selectedCategory.slug) {
        "#${selectedCategory.slug} (${selectedCategory.displayName})"
    } else {
        "#$selectedSlug"
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(TerminalColors.Background)
                .border(1.dp, TerminalColors.Border)
                .clickable { expanded = true }
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Kategori: $displayLabel",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = TerminalColors.Cyan,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (expanded) "[▲]" else "[▼]",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = TerminalColors.MutedText
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .background(TerminalColors.Surface)
                .border(1.dp, TerminalColors.Border)
        ) {
            options.forEach { cat ->
                val isSelected = cat.slug == selectedSlug
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "${if (isSelected) "> " else "  "}#${cat.slug} - ${cat.displayName}",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.sp,
                            color = if (isSelected) TerminalColors.PhosphorGreen else TerminalColors.PhosphorDim
                        )
                    },
                    onClick = {
                        onSelect(cat.slug)
                        expanded = false
                    }
                )
            }
        }
    }
}
