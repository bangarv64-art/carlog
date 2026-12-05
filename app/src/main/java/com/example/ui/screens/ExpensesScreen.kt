package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalCarWash
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.LocalParking
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Toll
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ExpenseEntry
import com.example.ui.CategoryTotal
import com.example.ui.ExpenseFilter
import com.example.ui.MonthlySummary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFleetColors
import com.example.util.FormatUtils
import com.example.util.ImageUtils
import kotlin.math.abs

fun categoryIcon(category: String, isAdvance: Boolean): ImageVector {
    if (isAdvance) return Icons.Outlined.Payments
    return when (category) {
        "Fuel/CNG" -> Icons.Outlined.LocalGasStation
        "Toll/FASTag" -> Icons.Outlined.Toll
        "Parking" -> Icons.Outlined.LocalParking
        "Repair/Puncture" -> Icons.Outlined.Build
        "Car Wash" -> Icons.Outlined.LocalCarWash
        "Tea/Food" -> Icons.Outlined.LocalCafe
        else -> Icons.Outlined.ReceiptLong
    }
}

@Composable
fun ExpensesScreen(
    year: Int,
    month: Int,
    entries: List<ExpenseEntry>,
    summary: MonthlySummary,
    categoryTotals: List<CategoryTotal>,
    filter: ExpenseFilter,
    onFilterChange: (ExpenseFilter) -> Unit,
    onAddExpense: () -> Unit,
    onAddAdvance: () -> Unit,
    onEditEntry: (ExpenseEntry) -> Unit,
    onDeleteEntry: (ExpenseEntry) -> Unit,
    onViewReceipt: (ExpenseEntry) -> Unit,
    onExportPdf: () -> Unit,
    onPreviewPdf: () -> Unit,
    onExportCsv: () -> Unit
) {
    val fleetColors = LocalFleetColors.current
    val filteredEntries = remember(entries, filter) {
        when (filter) {
            ExpenseFilter.ALL -> entries
            ExpenseFilter.EXPENSES -> entries.filter { !it.isAdvance }
            ExpenseFilter.ADVANCES -> entries.filter { it.isAdvance }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Petty Cash Balance Card
        item(key = "balance_card") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, fleetColors.cardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Petty Cash Summary",
                            style = MaterialTheme.typography.titleMedium
                        )
                        val (badgeText, badgeBg, badgeFg) = when {
                            summary.netBalance > 0.005 -> Triple(
                                stringResource(R.string.status_cash_in_hand),
                                fleetColors.emeraldContainer,
                                fleetColors.onEmeraldContainer
                            )
                            summary.netBalance < -0.005 -> Triple(
                                stringResource(R.string.status_payable_to_driver),
                                fleetColors.crimsonContainer,
                                fleetColors.onCrimsonContainer
                            )
                            else -> Triple(
                                stringResource(R.string.status_settled),
                                MaterialTheme.colorScheme.surfaceVariant,
                                MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(color = badgeBg, shape = RoundedCornerShape(20.dp)) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = badgeFg,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(fleetColors.emeraldContainer.copy(alpha = 0.55f))
                                .border(1.5.dp, fleetColors.cardBorder, RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "Advance Received",
                                style = MaterialTheme.typography.labelSmall,
                                color = fleetColors.onEmeraldContainer
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = FormatUtils.formatRupees(summary.totalAdvance),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = fleetColors.emerald
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(fleetColors.crimsonContainer.copy(alpha = 0.55f))
                                .border(1.5.dp, fleetColors.cardBorder, RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "Expenses Spent",
                                style = MaterialTheme.typography.labelSmall,
                                color = fleetColors.onCrimsonContainer
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = FormatUtils.formatRupees(summary.totalSpent),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = fleetColors.crimson
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.net_balance_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (summary.netBalance >= 0) "Remaining Cash in Hand" else "Reimbursement Payable to Driver",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = FormatUtils.formatRupees(abs(summary.netBalance)),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = when {
                                summary.netBalance > 0.005 -> fleetColors.emerald
                                summary.netBalance < -0.005 -> fleetColors.crimson
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    // Dedicated Advance Received & Expense Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onAddAdvance,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = fleetColors.emerald,
                                contentColor = androidx.compose.ui.graphics.Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1.15f)
                                .height(46.dp)
                                .testTag("add_advance_button")
                        ) {
                            Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Add Advance",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = onAddExpense,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("add_expense_top_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Add Expense",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Independent Expense Sheet Exports (Direct A4 PDF, Preview A4, CSV)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onExportPdf,
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1.25f)
                                .height(40.dp)
                                .testTag("export_expense_pdf_button")
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.download_exp_pdf),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onPreviewPdf,
                            border = BorderStroke(1.5.dp, fleetColors.cardBorder),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(0.95f)
                                .height(40.dp)
                                .testTag("preview_expense_pdf_button")
                        ) {
                            Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Preview A4",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onExportCsv,
                            border = BorderStroke(1.5.dp, fleetColors.cardBorder),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(0.8f)
                                .height(40.dp)
                                .testTag("export_expense_csv_button")
                        ) {
                            Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "CSV",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 2. Category Breakdown Horizontal Strip
        if (categoryTotals.isNotEmpty()) {
            item(key = "category_strip") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Category-wise Spend",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(categoryTotals, key = { it.category }) { cat ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.border(
                                    1.5.dp,
                                    fleetColors.cardBorder,
                                    RoundedCornerShape(12.dp)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = categoryIcon(cat.category, false),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "${cat.category} (${cat.count})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = FormatUtils.formatRupees(cat.amount),
                                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Filter Pills
        item(key = "filters") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val expCount = entries.count { !it.isAdvance }
                val advCount = entries.count { it.isAdvance }
                FilterChip(
                    selected = filter == ExpenseFilter.ALL,
                    onClick = { onFilterChange(ExpenseFilter.ALL) },
                    label = { Text("All (${entries.size})") }
                )
                FilterChip(
                    selected = filter == ExpenseFilter.EXPENSES,
                    onClick = { onFilterChange(ExpenseFilter.EXPENSES) },
                    label = { Text("Expenses ($expCount)") }
                )
                FilterChip(
                    selected = filter == ExpenseFilter.ADVANCES,
                    onClick = { onFilterChange(ExpenseFilter.ADVANCES) },
                    label = { Text("Advances ($advCount)") }
                )
            }
        }

        // 4. Entries List or Empty State
        if (filteredEntries.isEmpty()) {
            item(key = "empty_expenses") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccountBalanceWallet,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.empty_expenses_title),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Nothing logged for ${FormatUtils.formatMonthYear(year, month)}.\n" +
                            stringResource(R.string.empty_expenses_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            items(filteredEntries, key = { it.id }) { item ->
                ExpenseLedgerRowCard(
                    entry = item,
                    onEdit = { onEditEntry(item) },
                    onDelete = { onDeleteEntry(item) },
                    onViewReceipt = { onViewReceipt(item) }
                )
            }
        }
    }
}

@Composable
private fun ExpenseLedgerRowCard(
    entry: ExpenseEntry,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onViewReceipt: () -> Unit
) {
    val fleetColors = LocalFleetColors.current
    val accentBg = if (entry.isAdvance) fleetColors.emeraldContainer else MaterialTheme.colorScheme.primaryContainer
    val accentFg = if (entry.isAdvance) fleetColors.emerald else MaterialTheme.colorScheme.primary
    val amountColor = if (entry.isAdvance) fleetColors.emerald else fleetColors.crimson
    val amountPrefix = if (entry.isAdvance) "+" else "-"
    val receiptBmp = remember(entry.receiptBase64) { ImageUtils.decodeBase64Bitmap(entry.receiptBase64) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .testTag("expense_row_${entry.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, fleetColors.cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accentBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIcon(entry.category, entry.isAdvance),
                    contentDescription = entry.category,
                    tint = accentFg,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.category,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = FormatUtils.formatDateFull(entry.dateIso),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = entry.paymentMode,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                if (entry.notes.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = entry.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (receiptBmp != null) {
                Spacer(Modifier.width(8.dp))
                Image(
                    bitmap = receiptBmp.asImageBitmap(),
                    contentDescription = "Receipt thumbnail",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, fleetColors.tableBorder, RoundedCornerShape(8.dp))
                        .clickable(onClick = onViewReceipt)
                )
            }

            Spacer(Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$amountPrefix${FormatUtils.formatRupees(entry.amount)}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = amountColor
                )
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = "Edit entry",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = "Delete entry",
                            modifier = Modifier.size(16.dp),
                            tint = fleetColors.crimson
                        )
                    }
                }
            }
        }
    }
}
