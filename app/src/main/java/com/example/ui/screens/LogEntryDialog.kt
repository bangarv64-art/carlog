package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.CarLogEntry
import com.example.data.SavedLocation
import com.example.data.TripStop
import com.example.ui.components.SignaturePadDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFleetColors
import com.example.util.FormatUtils
import com.example.util.ImageUtils
import java.util.Locale

private val DIRECTION_PRESETS = listOf("To & Fro", "One Way", "Local", "Outstation")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LogEntryDialog(
    existing: CarLogEntry?,
    defaultDateIso: String,
    standardDutyHours: Double,
    savedLocations: List<SavedLocation>,
    fetchSuggestedStartKms: suspend (String, Long) -> Double?,
    onAddLocation: (String) -> Unit,
    onDeleteLocation: (Long) -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        dateIso: String,
        startingTime: String,
        closingTime: String,
        startingKms: Double,
        closingKms: Double,
        stops: List<TripStop>,
        direction: String,
        remark: String,
        signatureBase64: String?
    ) -> Unit
) {
    val fleetColors = LocalFleetColors.current

    var dateIso by remember { mutableStateOf(existing?.dateIso ?: defaultDateIso) }
    var startingTime by remember { mutableStateOf(existing?.startingTime ?: "09:00") }
    var closingTime by remember { mutableStateOf(existing?.closingTime ?: "21:00") }
    var startKmsText by remember {
        mutableStateOf(existing?.let { FormatUtils.formatKmPlain(it.startingKms) } ?: "")
    }
    var closeKmsText by remember {
        mutableStateOf(existing?.let { FormatUtils.formatKmPlain(it.closingKms) } ?: "")
    }
    var userEditedStartKms by remember { mutableStateOf(existing != null) }

    val stops = remember {
        mutableStateListOf<TripStop>().apply {
            val initial = existing?.stops()?.takeIf { it.isNotEmpty() } ?: listOf(TripStop("", ""))
            addAll(initial)
        }
    }
    // Track active field for one-tap frequent location chip insertion
    var activeStopIndex by remember { mutableIntStateOf(0) }
    var activeIsToField by remember { mutableStateOf(false) }

    var direction by remember { mutableStateOf(existing?.direction ?: "To & Fro") }
    var remark by remember { mutableStateOf(existing?.remark ?: "") }
    var signatureBase64 by remember { mutableStateOf(existing?.signatureBase64) }

    var showDatePicker by remember { mutableStateOf(false) }
    var pickingStartTime by remember { mutableStateOf<Boolean?>(null) }
    var showSignaturePad by remember { mutableStateOf(false) }
    var showAddLocationDialog by remember { mutableStateOf(false) }
    var editLocationsMode by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    // Auto-fill Starting KMS from previous entry's Closing KMS for new entries
    LaunchedEffect(dateIso) {
        if (!userEditedStartKms) {
            val suggested = fetchSuggestedStartKms(dateIso, existing?.id ?: 0L)
            if (suggested != null) {
                startKmsText = FormatUtils.formatKmPlain(suggested)
            }
        }
    }

    val (dutyMins, extraHrs) = remember(startingTime, closingTime, standardDutyHours) {
        FormatUtils.calculateDutyAndExtra(startingTime, closingTime, standardDutyHours)
    }

    val startKmVal = startKmsText.toDoubleOrNull()
    val closeKmVal = closeKmsText.toDoubleOrNull()
    val kmsInvalid = startKmVal != null && closeKmVal != null && closeKmVal < startKmVal
    val totalKmPreview = if (startKmVal != null && closeKmVal != null && closeKmVal >= startKmVal) {
        closeKmVal - startKmVal
    } else null

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            if (existing == null) stringResource(R.string.new_log_entry)
                            else stringResource(R.string.edit_log_entry),
                            style = MaterialTheme.typography.titleMedium
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close))
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = {
                                val sKm = startKmsText.trim().toDoubleOrNull()
                                val cKm = closeKmsText.trim().toDoubleOrNull()
                                when {
                                    sKm == null || sKm < 0 -> validationError = "Enter a valid Starting KMS."
                                    cKm == null || cKm < 0 -> validationError = "Enter a valid Closing KMS."
                                    cKm < sKm -> validationError = "Closing KMS cannot be less than Starting KMS."
                                    else -> {
                                        onSave(
                                            existing?.id ?: 0L,
                                            dateIso,
                                            startingTime,
                                            closingTime,
                                            sKm,
                                            cKm,
                                            stops.toList(),
                                            direction,
                                            remark,
                                            signatureBase64
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.testTag("save_log_top_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.save), fontWeight = FontWeight.Bold)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (validationError != null) {
                    Surface(
                        color = fleetColors.crimsonContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = validationError!!,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = fleetColors.onCrimsonContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // 1. Date selector
                FormSectionLabel("1. Date & Duty Timings")
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, fleetColors.cardBorder, RoundedCornerShape(12.dp))
                        .clickable { showDatePicker = true }
                        .testTag("log_date_picker_field")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Log Date", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    FormatUtils.formatDateFull(dateIso),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily)
                                )
                            }
                        }
                        Text("Change", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }

                // Starting & Closing Time pickers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TimePickerCard(
                        modifier = Modifier.weight(1f),
                        label = stringResource(R.string.field_start_time),
                        time24 = startingTime,
                        onClick = { pickingStartTime = true },
                        tag = "start_time_picker"
                    )
                    TimePickerCard(
                        modifier = Modifier.weight(1f),
                        label = stringResource(R.string.field_close_time),
                        time24 = closingTime,
                        onClick = { pickingStartTime = false },
                        tag = "close_time_picker"
                    )
                }

                // Live Duty Duration & Extra Hrs Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (extraHrs > 0) fleetColors.amberContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Duty: ${FormatUtils.formatDuration(dutyMins)} (Std ${FormatUtils.formatExtraHoursDecimal(standardDutyHours)}h)",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = if (extraHrs > 0) fleetColors.onAmberContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (extraHrs > 0) "Extra: ${FormatUtils.formatExtraHours(extraHrs)}" else "Extra: 0h",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (extraHrs > 0) fleetColors.onAmberContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider()

                // 2. Odometer KMS
                FormSectionLabel("2. Odometer Reading (KMS)")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = startKmsText,
                        onValueChange = { input ->
                            if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                                startKmsText = input
                                userEditedStartKms = true
                                validationError = null
                            }
                        },
                        label = { Text(stringResource(R.string.field_start_kms)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFamily),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("start_kms_input")
                    )
                    OutlinedTextField(
                        value = closeKmsText,
                        onValueChange = { input ->
                            if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                                closeKmsText = input
                                validationError = null
                            }
                        },
                        label = { Text(stringResource(R.string.field_close_kms)) },
                        singleLine = true,
                        isError = kmsInvalid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFamily),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("close_kms_input")
                    )
                }
                if (kmsInvalid) {
                    Text(
                        text = stringResource(R.string.error_closing_kms_less),
                        style = MaterialTheme.typography.bodySmall,
                        color = fleetColors.crimson
                    )
                } else if (totalKmPreview != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Total KMS Driven: ${FormatUtils.formatKm(totalKmPreview)} km",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }

                HorizontalDivider()

                // 3. Multi-Stop Route Builder
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FormSectionLabel("3. Multi-Stop Route (From → To)")
                    TextButton(
                        onClick = {
                            val prevTo = stops.lastOrNull()?.to ?: ""
                            stops.add(TripStop(from = prevTo, to = ""))
                            activeStopIndex = stops.lastIndex
                            activeIsToField = prevTo.isNotBlank()
                        },
                        modifier = Modifier.testTag("add_stop_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Stop")
                    }
                }

                // Frequent location one-tap chips
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val targetLabel = "Stop ${activeStopIndex + 1} • ${if (activeIsToField) "To" else "From"}"
                        Text(
                            text = "Tap chip to fill ($targetLabel)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row {
                            Text(
                                text = if (editLocationsMode) "Done" else "Edit",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier
                                    .clickable { editLocationsMode = !editLocationsMode }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                            Text(
                                text = "+ Custom",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier
                                    .clickable { showAddLocationDialog = true }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("add_custom_location_chip")
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        savedLocations.forEach { loc ->
                            if (editLocationsMode) {
                                InputChip(
                                    selected = false,
                                    onClick = { onDeleteLocation(loc.id) },
                                    label = { Text(loc.name, style = MaterialTheme.typography.labelSmall) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Remove ${loc.name}",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                )
                            } else {
                                AssistChip(
                                    onClick = {
                                        val idx = activeStopIndex.coerceIn(0, stops.lastIndex)
                                        val cur = stops[idx]
                                        if (!activeIsToField) {
                                            stops[idx] = cur.copy(from = loc.name)
                                            activeIsToField = true
                                        } else {
                                            stops[idx] = cur.copy(to = loc.name)
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.LocationOn,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    label = { Text(loc.name, style = MaterialTheme.typography.labelMedium) }
                                )
                            }
                        }
                    }
                }

                // Dynamic Stop Rows
                stops.forEachIndexed { idx, stop ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = stop.from,
                            onValueChange = { stops[idx] = stop.copy(from = it) },
                            label = { Text("From #${idx + 1}") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .onFocusChanged {
                                    if (it.isFocused) {
                                        activeStopIndex = idx
                                        activeIsToField = false
                                    }
                                }
                                .testTag("stop_from_$idx")
                        )
                        OutlinedTextField(
                            value = stop.to,
                            onValueChange = { stops[idx] = stop.copy(to = it) },
                            label = { Text("To #${idx + 1}") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .onFocusChanged {
                                    if (it.isFocused) {
                                        activeStopIndex = idx
                                        activeIsToField = true
                                    }
                                }
                                .testTag("stop_to_$idx")
                        )
                        if (stops.size > 1) {
                            IconButton(
                                onClick = {
                                    stops.removeAt(idx)
                                    activeStopIndex = activeStopIndex.coerceAtMost(stops.lastIndex)
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Remove stop",
                                    tint = fleetColors.crimson
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                // 4. Direction & Remark
                FormSectionLabel("4. Direction & Remark")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DIRECTION_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = direction.equals(preset, ignoreCase = true),
                            onClick = { direction = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
                OutlinedTextField(
                    value = direction,
                    onValueChange = { direction = it },
                    label = { Text(stringResource(R.string.field_direction)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("direction_input")
                )
                OutlinedTextField(
                    value = remark,
                    onValueChange = { remark = it },
                    label = { Text(stringResource(R.string.field_remark)) },
                    placeholder = { Text("Passenger name, client visit, notes...") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("remark_input")
                )

                HorizontalDivider()

                // 5. Offline Touch Signature Pad
                FormSectionLabel("5. Offline Digital Signature (Sign)")
                val sigBmp = remember(signatureBase64) { ImageUtils.decodeBase64Bitmap(signatureBase64) }
                if (sigBmp != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, fleetColors.tableBorder, RoundedCornerShape(12.dp))
                            .background(fleetColors.signatureBg)
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            bitmap = sigBmp.asImageBitmap(),
                            contentDescription = "Saved offline signature",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(86.dp),
                            contentScale = ContentScale.Fit
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showSignaturePad = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Re-sign")
                            }
                            OutlinedButton(
                                onClick = { signatureBase64 = null },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Remove", color = fleetColors.crimson)
                            }
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = { showSignaturePad = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("open_signature_pad_button")
                    ) {
                        Icon(Icons.Outlined.Draw, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Tap to Open Touch Signature Pad")
                    }
                }

                Spacer(Modifier.height(6.dp))

                Button(
                    onClick = {
                        val sKm = startKmsText.trim().toDoubleOrNull()
                        val cKm = closeKmsText.trim().toDoubleOrNull()
                        when {
                            sKm == null || sKm < 0 -> validationError = "Enter a valid Starting KMS."
                            cKm == null || cKm < 0 -> validationError = "Enter a valid Closing KMS."
                            cKm < sKm -> validationError = "Closing KMS cannot be less than Starting KMS."
                            else -> {
                                onSave(
                                    existing?.id ?: 0L,
                                    dateIso,
                                    startingTime,
                                    closingTime,
                                    sKm,
                                    cKm,
                                    stops.toList(),
                                    direction,
                                    remark,
                                    signatureBase64
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_log_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (existing == null) "Save Daily Log Entry" else "Update Log Entry")
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showDatePicker) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = FormatUtils.isoDateToMillis(dateIso))
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dpState.selectedDateMillis?.let { dateIso = FormatUtils.millisToIsoDate(it) }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.cancel)) }
            }
        ) {
            DatePicker(state = dpState)
        }
    }

    pickingStartTime?.let { isStart ->
        val cur = if (isStart) startingTime else closingTime
        val mins = FormatUtils.parseTimeMinutes(cur) ?: (if (isStart) 9 * 60 else 19 * 60)
        val tpState = rememberTimePickerState(
            initialHour = mins / 60,
            initialMinute = mins % 60,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { pickingStartTime = null },
            title = { Text(if (isStart) "Starting Time" else "Closing Time") },
            text = { TimePicker(state = tpState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val formatted = String.format(Locale.US, "%02d:%02d", tpState.hour, tpState.minute)
                        if (isStart) startingTime = formatted else closingTime = formatted
                        pickingStartTime = null
                    }
                ) { Text("Set Time") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStartTime = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showSignaturePad) {
        SignaturePadDialog(
            initialSignatureBase64 = signatureBase64,
            onDismiss = { showSignaturePad = false },
            onSaveSignature = { base64 ->
                signatureBase64 = base64
                showSignaturePad = false
            }
        )
    }

    if (showAddLocationDialog) {
        var newLoc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddLocationDialog = false },
            title = { Text("Add Frequent Location") },
            text = {
                OutlinedTextField(
                    value = newLoc,
                    onValueChange = { newLoc = it },
                    label = { Text("Location name") },
                    placeholder = { Text("e.g., Airport, Chakan Plant") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = newLoc.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddLocation(trimmed)
                            showAddLocationDialog = false
                        }
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddLocationDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun FormSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
    )
}

@Composable
private fun TimePickerCard(
    modifier: Modifier = Modifier,
    label: String,
    time24: String,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .border(1.5.dp, LocalFleetColors.current.cardBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.AccessTime,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    FormatUtils.formatTime12Hr(time24),
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily)
                )
            }
        }
    }
}
