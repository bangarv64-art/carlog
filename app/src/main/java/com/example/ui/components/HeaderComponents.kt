package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.VehicleProfile
import com.example.ui.MonthlySummary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFleetColors
import com.example.util.FormatUtils
import kotlin.math.abs

@Composable
fun FleetTopHeader(
    activeProfile: VehicleProfile?,
    selectedYear: Int,
    selectedMonth: Int,
    summary: MonthlySummary,
    onOpenProfileSwitcher: () -> Unit,
    onOpenSettings: () -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenMonthPicker: () -> Unit
) {
    val fleetColors = LocalFleetColors.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(fleetColors.headerBg)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Row 1: Vehicle Switcher + Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.background)
                        .border(1.5.dp, fleetColors.cardBorder, RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenProfileSwitcher)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("vehicle_switcher_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DirectionsCar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = activeProfile?.vehicleNo?.ifBlank { "Set Vehicle" } ?: "Loading...",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = fleetColors.onHeader
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.switch_vehicle_cd),
                                tint = fleetColors.onHeaderMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        val driverLabel = activeProfile?.driverName?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.driver_not_set)
                        val company = activeProfile?.companyName ?: ""
                        Text(
                            text = "$company • $driverLabel",
                            style = MaterialTheme.typography.bodySmall.copy(color = fleetColors.onHeaderMuted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                // Settings button (48dp touch target)
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.background)
                        .border(1.5.dp, fleetColors.cardBorder, CircleShape)
                        .testTag("settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.settings_cd),
                        tint = fleetColors.onHeader
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Row 2: Month & Year Filter + Offline pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.background)
                        .border(1.5.dp, fleetColors.cardBorder, RoundedCornerShape(10.dp))
                ) {
                    IconButton(
                        onClick = onPrevMonth,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("prev_month_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.prev_month_cd),
                            tint = fleetColors.onHeader
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenMonthPicker)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("month_picker_button"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = FormatUtils.formatMonthYear(selectedYear, selectedMonth),
                            style = MaterialTheme.typography.labelLarge.copy(color = fleetColors.onHeader)
                        )
                    }
                    IconButton(
                        onClick = onNextMonth,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("next_month_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.next_month_cd),
                            tint = fleetColors.onHeader
                        )
                    }
                }

                // 100% Offline chip + Duty hrs badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(fleetColors.emeraldContainer)
                        .border(1.dp, fleetColors.emerald.copy(alpha = 0.30f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudOff,
                        contentDescription = null,
                        tint = fleetColors.onEmeraldContainer,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.offline_badge),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = fleetColors.onEmeraldContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Row 3: 4 Live High-Contrast Summary KPI Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeaderKpiCard(
                    modifier = Modifier.weight(0.95f),
                    icon = Icons.Outlined.CalendarMonth,
                    label = if (summary.sundayDutyDays > 0) "Work + Sun" else "Days",
                    value = if (summary.sundayDutyDays > 0) "${summary.workingDays}+${summary.sundayDutyDays}S" else "${summary.workingDays}",
                    accent = MaterialTheme.colorScheme.primary,
                    bgColor = MaterialTheme.colorScheme.background,
                    borderColor = fleetColors.headerBorder
                )
                HeaderKpiCard(
                    modifier = Modifier.weight(1.15f),
                    icon = Icons.Outlined.Speed,
                    label = "Total KMs",
                    value = FormatUtils.formatKm(summary.totalKms),
                    accent = fleetColors.onHeader,
                    bgColor = MaterialTheme.colorScheme.background,
                    borderColor = fleetColors.headerBorder
                )
                HeaderKpiCard(
                    modifier = Modifier.weight(1.05f),
                    icon = Icons.Outlined.AccessTime,
                    label = "Extra Hrs",
                    value = if (summary.totalExtraHrs > 0) FormatUtils.formatExtraHours(summary.totalExtraHrs) else "0h",
                    accent = if (summary.totalExtraHrs > 0) fleetColors.onAmberContainer else fleetColors.onHeader,
                    bgColor = if (summary.totalExtraHrs > 0) fleetColors.amberContainer.copy(alpha = 0.75f) else MaterialTheme.colorScheme.background,
                    borderColor = if (summary.totalExtraHrs > 0) fleetColors.amber.copy(alpha = 0.30f) else fleetColors.headerBorder
                )
                val balColor = when {
                    summary.netBalance > 0.005 -> fleetColors.emerald
                    summary.netBalance < -0.005 -> fleetColors.crimson
                    else -> fleetColors.onHeader
                }
                val balBg = when {
                    summary.netBalance > 0.005 -> fleetColors.emeraldContainer.copy(alpha = 0.55f)
                    summary.netBalance < -0.005 -> fleetColors.crimsonContainer.copy(alpha = 0.55f)
                    else -> MaterialTheme.colorScheme.background
                }
                val balSub = when {
                    summary.netBalance > 0.005 -> "In Hand"
                    summary.netBalance < -0.005 -> "Payable"
                    else -> "Balance"
                }
                HeaderKpiCard(
                    modifier = Modifier.weight(1.25f),
                    icon = Icons.Outlined.AccountBalanceWallet,
                    label = balSub,
                    value = FormatUtils.formatRupees(abs(summary.netBalance)),
                    accent = balColor,
                    bgColor = balBg,
                    borderColor = fleetColors.headerBorder
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(fleetColors.cardBorder)
        )
    }
}

@Composable
private fun HeaderKpiCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    bgColor: Color,
    borderColor: Color
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(1.5.dp, borderColor, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(12.dp)
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 9.5.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = accent,
                fontSize = 12.5.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MonthYearPickerDialog(
    initialYear: Int,
    initialMonth: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    var year by remember { mutableIntStateOf(initialYear) }
    var month by remember { mutableIntStateOf(initialMonth) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Select Month", style = MaterialTheme.typography.titleLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { year = (year - 1).coerceAtLeast(2020) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous year")
                    }
                    Text(
                        text = year.toString(),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily)
                    )
                    IconButton(onClick = { year = (year + 1).coerceAtMost(2040) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next year")
                    }
                }
            }
        },
        text = {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(210.dp)
            ) {
                items(12) { idx ->
                    val m = idx + 1
                    val selected = m == month
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .height(44.dp)
                            .clickable { month = m }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = FormatUtils.shortMonthName(m),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(year, month) }) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
