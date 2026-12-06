package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CarLogEntry
import com.example.data.TripStop
import com.example.data.VehicleProfile
import com.example.ui.MonthlySummary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFleetColors
import com.example.util.FormatUtils
import com.example.util.ImageUtils

private val COL_DATE = 74.dp
private val COL_START_TIME = 76.dp
private val COL_CLOSE_TIME = 76.dp
private val COL_START_KMS = 78.dp
private val COL_CLOSE_KMS = 78.dp
private val COL_TOTAL_KMS = 68.dp
private val COL_FROM = 122.dp
private val COL_TO = 122.dp
private val COL_DIRECTION = 82.dp
private val COL_EXTRA_HRS = 64.dp
private val COL_REMARK = 124.dp
private val COL_SIGN = 96.dp
private val COL_ACTIONS = 68.dp

@Composable
fun LogSheetScreen(
    profile: VehicleProfile?,
    year: Int,
    month: Int,
    logs: List<CarLogEntry>,
    summary: MonthlySummary,
    isTableView: Boolean,
    onToggleView: (Boolean) -> Unit,
    onAddLog: () -> Unit,
    onEditLog: (CarLogEntry) -> Unit,
    onDeleteLog: (CarLogEntry) -> Unit,
    onViewSignature: (CarLogEntry) -> Unit,
    onExportPdf: () -> Unit,
    onPreviewPdf: () -> Unit,
    onExportCsv: () -> Unit
) {
    val fleetColors = LocalFleetColors.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val trimmedQuery = searchQuery.trim()
    val isFiltering = trimmedQuery.isNotEmpty()

    val filteredLogs = remember(logs, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            logs
        } else {
            val q = trimmedQuery.lowercase()
            logs.filter { log ->
                val dateMatch = log.dateIso.lowercase().contains(q) ||
                    FormatUtils.formatDateCorporate(log.dateIso).lowercase().contains(q) ||
                    FormatUtils.formatDateFull(log.dateIso).lowercase().contains(q)
                val stopMatch = log.stops().any { stop ->
                    stop.from.lowercase().contains(q) || stop.to.lowercase().contains(q)
                }
                val remarkMatch = log.remark.lowercase().contains(q) ||
                    log.direction.lowercase().contains(q)
                dateMatch || stopMatch || remarkMatch
            }
        }
    }

    val displayedSummary = remember(filteredLogs, summary, isFiltering) {
        if (!isFiltering) summary
        else {
            val (regDays, sunDays) = FormatUtils.countWorkingAndSundayDays(filteredLogs.map { it.dateIso })
            summary.copy(
                workingDays = regDays,
                sundayDutyDays = sunDays,
                totalKms = filteredLogs.sumOf { it.totalKms },
                totalExtraHrs = filteredLogs.sumOf { log ->
                    FormatUtils.calculateDutyAndExtra(
                        log.startingTime,
                        log.closingTime,
                        FormatUtils.STANDARD_DUTY_HOURS
                    ).second
                }
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Independent Log Sheet Export, Search & View Toolbar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.dp, Color.Transparent)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Daily Car Log Sheet",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    // View mode toggle (Table vs Cards)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.5.dp, fleetColors.cardBorder, RoundedCornerShape(8.dp))
                            .padding(2.dp)
                    ) {
                        ViewModeChip(
                            selected = isTableView,
                            icon = Icons.Outlined.TableChart,
                            label = "Table",
                            onClick = { onToggleView(true) },
                            tag = "view_mode_table"
                        )
                        ViewModeChip(
                            selected = !isTableView,
                            icon = Icons.Outlined.ViewAgenda,
                            label = "Cards",
                            onClick = { onToggleView(false) },
                            tag = "view_mode_cards"
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Independent Log Sheet Export Buttons (Direct A4 PDF, Preview A4, CSV)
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
                            .testTag("export_log_pdf_button")
                    ) {
                        Icon(
                            Icons.Outlined.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.download_log_pdf),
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
                            .testTag("preview_log_pdf_button")
                    ) {
                        Icon(
                            Icons.Outlined.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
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
                            .testTag("export_log_csv_button")
                    ) {
                        Icon(
                            Icons.Outlined.Description,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "CSV",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Search Bar (Date, From/To route, Remark)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.background)
                        .border(1.5.dp, fleetColors.cardBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search logs",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search date, From/To route, or remark...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("log_search_input")
                        )
                    }
                    if (isFiltering) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("clear_log_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                if (isFiltering && logs.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Showing ${filteredLogs.size} of ${logs.size} log entries",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { searchQuery = "" }
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.5.dp, color = fleetColors.cardBorder)

        if (logs.isEmpty()) {
            EmptyLogState(
                monthLabel = FormatUtils.formatMonthYear(year, month),
                vehicleNo = profile?.vehicleNo ?: "",
                onAddLog = onAddLog
            )
        } else if (filteredLogs.isEmpty()) {
            EmptySearchState(
                query = trimmedQuery,
                onClearSearch = { searchQuery = "" }
            )
        } else if (isTableView) {
            CorporateLogTable(
                logs = filteredLogs,
                summary = displayedSummary,
                isFiltered = isFiltering,
                onEditLog = onEditLog,
                onDeleteLog = onDeleteLog,
                onViewSignature = onViewSignature
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(filteredLogs, key = { _, item -> item.id }) { _, log ->
                    LogEntryCard(
                        log = log,
                        onEdit = { onEditLog(log) },
                        onDelete = { onDeleteLog(log) },
                        onViewSignature = { onViewSignature(log) }
                    )
                }
                item {
                    Surface(
                        color = fleetColors.tableTotalBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, fleetColors.tableBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Working Days: ${displayedSummary.workingDays} | Sun: ${displayedSummary.sundayDutyDays}",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = fleetColors.tableTotalInk,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "${FormatUtils.formatKm(displayedSummary.totalKms)} km  •  ${if (displayedSummary.totalExtraHrs > 0) FormatUtils.formatExtraHours(displayedSummary.totalExtraHrs) else "0h"} OT",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    color = fleetColors.tableTotalInk,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewModeChip(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CorporateLogTable(
    logs: List<CarLogEntry>,
    summary: MonthlySummary,
    isFiltered: Boolean,
    onEditLog: (CarLogEntry) -> Unit,
    onDeleteLog: (CarLogEntry) -> Unit,
    onViewSignature: (CarLogEntry) -> Unit
) {
    val fleetColors = LocalFleetColors.current
    val hScroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 6.dp)
    ) {
        Text(
            text = "Swipe horizontally for all 12 paper logbook columns • Tap row to edit",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp)
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                .border(1.5.dp, fleetColors.tableBorder, RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(hScroll)
            ) {
                // Sticky Official Lined Paper Table Header (#E2E8F0 with #0F172A bold text, 1dp #64748B cells)
                Row(
                    modifier = Modifier
                        .background(fleetColors.tableHeaderBg)
                        .height(44.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeaderCell(stringResource(R.string.col_date), COL_DATE)
                    HeaderCell(stringResource(R.string.col_start_time), COL_START_TIME)
                    HeaderCell(stringResource(R.string.col_close_time), COL_CLOSE_TIME)
                    HeaderCell(stringResource(R.string.col_start_kms), COL_START_KMS)
                    HeaderCell(stringResource(R.string.col_close_kms), COL_CLOSE_KMS)
                    HeaderCell(stringResource(R.string.col_total_kms), COL_TOTAL_KMS)
                    HeaderCell(stringResource(R.string.col_from), COL_FROM)
                    HeaderCell(stringResource(R.string.col_to), COL_TO)
                    HeaderCell(stringResource(R.string.col_direction), COL_DIRECTION)
                    HeaderCell(stringResource(R.string.col_extra_hrs), COL_EXTRA_HRS)
                    HeaderCell(stringResource(R.string.col_remark), COL_REMARK)
                    HeaderCell(stringResource(R.string.col_sign), COL_SIGN)
                    HeaderCell("Edit", COL_ACTIONS)
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 112.dp)
                ) {
                    itemsIndexed(logs, key = { _, item -> item.id }) { index, log ->
                        val bg = if (index % 2 == 1) fleetColors.tableRowAlt else MaterialTheme.colorScheme.surface
                        val stops = remember(log.stopsJson) {
                            log.stops().ifEmpty { listOf(TripStop("-", "-")) }
                        }

                        Row(
                            modifier = Modifier
                                .background(bg)
                                .height(IntrinsicSize.Min)
                                .clickable { onEditLog(log) }
                                .testTag("log_row_${log.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DataCell(
                                text = FormatUtils.formatDateCorporate(log.dateIso),
                                width = COL_DATE,
                                mono = true,
                                bold = true
                            )
                            DataCell(FormatUtils.formatTime12Hr(log.startingTime), COL_START_TIME, mono = true)
                            DataCell(FormatUtils.formatTime12Hr(log.closingTime), COL_CLOSE_TIME, mono = true)
                            DataCell(FormatUtils.formatKmPlain(log.startingKms), COL_START_KMS, mono = true)
                            DataCell(FormatUtils.formatKmPlain(log.closingKms), COL_CLOSE_KMS, mono = true)
                            DataCell(
                                text = FormatUtils.formatKmPlain(log.totalKms),
                                width = COL_TOTAL_KMS,
                                mono = true,
                                bold = true
                            )

                            // Multi-stop stacked FROM column
                            StackedStopsCell(stops.map { it.from.ifBlank { "-" } }, COL_FROM)
                            // Multi-stop stacked TO column
                            StackedStopsCell(stops.map { it.to.ifBlank { "-" } }, COL_TO)

                            DataCell(log.direction.ifBlank { "-" }, COL_DIRECTION)

                            // Extra Hrs cell with amber highlight if > 0
                            Box(
                                modifier = Modifier
                                    .width(COL_EXTRA_HRS)
                                    .fillMaxHeight()
                                    .background(
                                        if (log.extraHrs > 0) fleetColors.amberContainer else bg
                                    )
                                    .border(1.dp, fleetColors.tableBorder)
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (log.extraHrs > 0) FormatUtils.formatExtraHours(log.extraHrs) else "0",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = if (log.extraHrs > 0) FontWeight.Bold else FontWeight.Normal,
                                        color = if (log.extraHrs > 0) fleetColors.onAmberContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    textAlign = TextAlign.Center
                                )
                            }

                            DataCell(
                                text = log.remark,
                                width = COL_REMARK,
                                align = TextAlign.Start
                            )

                            // Embedded offline signature thumbnail
                            Box(
                                modifier = Modifier
                                    .width(COL_SIGN)
                                    .fillMaxHeight()
                                    .border(1.dp, fleetColors.tableBorder)
                                    .background(
                                        if (!log.signatureBase64.isNullOrBlank()) fleetColors.signatureBg else bg
                                    )
                                    .clickable(enabled = !log.signatureBase64.isNullOrBlank()) {
                                        onViewSignature(log)
                                    }
                                    .padding(3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                val bmp = remember(log.signatureBase64) {
                                    ImageUtils.decodeBase64Bitmap(log.signatureBase64)
                                }
                                if (bmp != null && !bmp.isRecycled) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Signature for ${log.dateIso}",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(34.dp),
                                        contentScale = ContentScale.Fit
                                    )
                                } else {
                                    Text(
                                        text = "Unsigned",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                }
                            }

                            // Row quick actions
                            Row(
                                modifier = Modifier
                                    .width(COL_ACTIONS)
                                    .fillMaxHeight()
                                    .border(1.dp, fleetColors.tableBorder),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                IconButton(
                                    onClick = { onEditLog(log) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Edit,
                                        contentDescription = "Edit log",
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteLog(log) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = "Delete log",
                                        modifier = Modifier.size(16.dp),
                                        tint = fleetColors.crimson
                                    )
                                }
                            }
                        }
                    }

                    // Bold Corporate TOTAL Row with full 1dp #64748B grid borders
                    item(key = "total_row") {
                        Row(
                            modifier = Modifier
                                .background(fleetColors.tableTotalBg)
                                .height(44.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(COL_DATE + COL_START_TIME + COL_CLOSE_TIME + COL_START_KMS + COL_CLOSE_KMS)
                                    .fillMaxHeight()
                                    .border(1.dp, fleetColors.tableBorder)
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "${if (isFiltered) "MATCHED  •  " else ""}Working Days: ${summary.workingDays} | Sunday Duty: ${summary.sundayDutyDays}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = fleetColors.tableTotalInk,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(COL_TOTAL_KMS)
                                    .fillMaxHeight()
                                    .border(1.dp, fleetColors.tableBorder),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = FormatUtils.formatKm(summary.totalKms),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        color = fleetColors.tableTotalInk,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(COL_FROM + COL_TO + COL_DIRECTION)
                                    .fillMaxHeight()
                                    .border(1.dp, fleetColors.tableBorder)
                            )
                            Box(
                                modifier = Modifier
                                    .width(COL_EXTRA_HRS)
                                    .fillMaxHeight()
                                    .border(1.dp, fleetColors.tableBorder),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (summary.totalExtraHrs > 0) FormatUtils.formatExtraHours(summary.totalExtraHrs) else "0h",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        color = if (summary.totalExtraHrs > 0) fleetColors.onAmberContainer else fleetColors.tableTotalInk,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(COL_REMARK + COL_SIGN + COL_ACTIONS)
                                    .fillMaxHeight()
                                    .border(1.dp, fleetColors.tableBorder)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(text: String, width: Dp) {
    val fleetColors = LocalFleetColors.current
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .border(1.dp, fleetColors.tableBorder)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                color = fleetColors.tableHeaderInk,
                lineHeight = 12.sp
            ),
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}

@Composable
private fun DataCell(
    text: String,
    width: Dp,
    mono: Boolean = false,
    bold: Boolean = false,
    align: TextAlign = TextAlign.Center
) {
    val fleetColors = LocalFleetColors.current
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .border(1.dp, fleetColors.tableBorder)
            .padding(horizontal = 5.dp, vertical = 7.dp),
        contentAlignment = if (align == TextAlign.Start) Alignment.CenterStart else Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = if (mono) JetBrainsMonoFamily else MaterialTheme.typography.bodySmall.fontFamily,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                fontSize = 11.sp
            ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = align,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StackedStopsCell(items: List<String>, width: Dp) {
    val fleetColors = LocalFleetColors.current
    Column(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .border(1.dp, fleetColors.tableBorder),
        verticalArrangement = Arrangement.Center
    ) {
        items.forEachIndexed { idx, loc ->
            if (idx > 0) {
                HorizontalDivider(thickness = 0.8.dp, color = fleetColors.tableBorder)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = loc,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LogEntryCard(
    log: CarLogEntry,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onViewSignature: () -> Unit
) {
    val fleetColors = LocalFleetColors.current
    val stops = remember(log.stopsJson) { log.stops() }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, fleetColors.cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = FormatUtils.formatDateFull(log.dateIso),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${FormatUtils.formatTime12Hr(log.startingTime)} – ${FormatUtils.formatTime12Hr(log.closingTime)}  •  ${FormatUtils.formatDuration(log.dutyDurationMinutes)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "${FormatUtils.formatKmPlain(log.totalKms)} km",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (log.extraHrs > 0) {
                        Surface(
                            color = fleetColors.amberContainer,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, fleetColors.amber.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "+${FormatUtils.formatExtraHours(log.extraHrs)} OT",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = fleetColors.onAmberContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Odometer: ${FormatUtils.formatKmPlain(log.startingKms)} → ${FormatUtils.formatKmPlain(log.closingKms)} km" +
                    if (log.direction.isNotBlank()) "  •  ${log.direction}" else "",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (stops.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, fleetColors.cardBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    stops.forEach { stop ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stop.from.ifBlank { "-" },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
                            )
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(horizontal = 6.dp)
                                    .size(13.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stop.to.ifBlank { "-" },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
                            )
                        }
                    }
                }
            }

            if (log.remark.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Remark: ${log.remark}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val bmp = remember(log.signatureBase64) { ImageUtils.decodeBase64Bitmap(log.signatureBase64) }
                if (bmp != null && !bmp.isRecycled) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .border(1.dp, fleetColors.cardBorder, RoundedCornerShape(6.dp))
                            .background(fleetColors.signatureBg)
                            .clickable(onClick = onViewSignature)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Signature",
                            modifier = Modifier
                                .width(64.dp)
                                .height(24.dp),
                            contentScale = ContentScale.Fit
                        )
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.Draw,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "No signature",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit log", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = "Delete log",
                            modifier = Modifier.size(18.dp),
                            tint = fleetColors.crimson
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySearchState(
    query: String,
    onClearSearch: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Outlined.SearchOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "No matching log entries",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "No entries matched \"$query\" by date, route From/To, or remark.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = onClearSearch) {
            Text("Clear Search", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun EmptyLogState(
    monthLabel: String,
    vehicleNo: String,
    onAddLog: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.DirectionsCar,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(38.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.empty_logs_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "No trips recorded for $vehicleNo in $monthLabel.\n" + stringResource(R.string.empty_logs_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onAddLog,
            modifier = Modifier
                .height(48.dp)
                .testTag("empty_add_log_button")
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Add First Log Entry")
        }
    }
}
