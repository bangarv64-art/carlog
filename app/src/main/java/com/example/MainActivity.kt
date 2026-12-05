package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.CarLogEntry
import com.example.data.ExpenseEntry
import com.example.data.VehicleProfile
import com.example.ui.FleetLogViewModel
import com.example.ui.MainTab
import com.example.ui.PendingFileSave
import com.example.ui.components.Base64ImageViewerDialog
import com.example.ui.components.FleetTopHeader
import com.example.ui.components.MonthYearPickerDialog
import com.example.ui.screens.ConfirmRestoreDialog
import com.example.ui.screens.ExpenseEntryDialog
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.LogEntryDialog
import com.example.ui.screens.LogSheetScreen
import com.example.ui.screens.PdfPreviewDialog
import com.example.ui.screens.ProfileEditorDialog
import com.example.ui.screens.ProfileSwitcherDialog
import com.example.ui.screens.SettingsBackupDialog
import com.example.ui.theme.FleetLogTheme
import com.example.ui.theme.LocalFleetColors
import com.example.util.ExportUtils
import com.example.util.FormatUtils

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.WHITE, AndroidColor.WHITE),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.WHITE, AndroidColor.WHITE)
        )
        setContent {
            FleetLogTheme {
                FleetLogApp()
            }
        }
    }
}

@Composable
fun FleetLogApp(viewModel: FleetLogViewModel = viewModel()) {
    val context = LocalContext.current
    val fleetColors = LocalFleetColors.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val pdfPreview by viewModel.pdfPreview.collectAsStateWithLifecycle()
    val pendingRestore by viewModel.pendingBackupRestore.collectAsStateWithLifecycle()
    val isExporting by viewModel.isExporting.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.LOG_SHEET) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Modal visibility states
    var showProfileSwitcher by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<Pair<Boolean, VehicleProfile?>>(false to null) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    var editingLog by remember { mutableStateOf<Pair<Boolean, CarLogEntry?>>(false to null) }
    var deletingLog by remember { mutableStateOf<CarLogEntry?>(null) }

    // Pair(isOpen, Pair(isAdvance, existingEntry))
    var editingExpense by remember { mutableStateOf<Triple<Boolean, Boolean, ExpenseEntry?>>(Triple(false, false, null)) }
    var deletingExpense by remember { mutableStateOf<ExpenseEntry?>(null) }

    // Fullscreen viewer for offline signature or receipt photo
    var viewingImage by remember { mutableStateOf<Triple<String, String?, String>?>(null) }

    // SAF CreateDocument launcher for CSV / PDF / JSON saves
    var pendingSave by remember { mutableStateOf<PendingFileSave?>(null) }
    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val current = pendingSave
        pendingSave = null
        if (uri != null && current != null) {
            viewModel.writePendingFileToUri(context, uri, current)
        }
    }

    // SAF OpenDocument launcher for .json Backup Restore
    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.readBackupFromUri(context, uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.saveRequests.collect { request ->
            pendingSave = request
            val launched = runCatching {
                createDocLauncher.launch(request.suggestedName)
            }.isSuccess
            if (!launched) {
                pendingSave = null
                viewModel.savePendingFileFallback(context, request)
            }
        }
    }

    BackHandler(enabled = currentTab != MainTab.LOG_SHEET) {
        currentTab = MainTab.LOG_SHEET
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        NavigationBarItem(
                            selected = currentTab == MainTab.LOG_SHEET,
                            onClick = { currentTab = MainTab.LOG_SHEET },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == MainTab.LOG_SHEET) Icons.Filled.DirectionsCar else Icons.Outlined.DirectionsCar,
                                    contentDescription = stringResource(R.string.tab_log_sheet)
                                )
                            },
                            label = { Text(stringResource(R.string.tab_log_sheet)) },
                            modifier = Modifier.testTag("nav_tab_log_sheet")
                        )
                        NavigationBarItem(
                            selected = currentTab == MainTab.EXPENSES,
                            onClick = { currentTab = MainTab.EXPENSES },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == MainTab.EXPENSES) Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet,
                                    contentDescription = stringResource(R.string.tab_expenses)
                                )
                            },
                            label = { Text(stringResource(R.string.tab_expenses)) },
                            modifier = Modifier.testTag("nav_tab_expenses")
                        )
                    }
                }
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = {
                        if (currentTab == MainTab.LOG_SHEET) {
                            editingLog = true to null
                        } else {
                            editingExpense = Triple(true, false, null)
                        }
                    },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = {
                        Text(
                            if (currentTab == MainTab.LOG_SHEET) stringResource(R.string.add_log_entry)
                            else stringResource(R.string.add_expense)
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag(
                        if (currentTab == MainTab.LOG_SHEET) "fab_add_log" else "fab_add_expense"
                    )
                )
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(Modifier.padding(top = 48.dp))
                        NavigationRailItem(
                            selected = currentTab == MainTab.LOG_SHEET,
                            onClick = { currentTab = MainTab.LOG_SHEET },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == MainTab.LOG_SHEET) Icons.Filled.DirectionsCar else Icons.Outlined.DirectionsCar,
                                    contentDescription = stringResource(R.string.tab_log_sheet)
                                )
                            },
                            label = { Text("Logs") }
                        )
                        NavigationRailItem(
                            selected = currentTab == MainTab.EXPENSES,
                            onClick = { currentTab = MainTab.EXPENSES },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == MainTab.EXPENSES) Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet,
                                    contentDescription = stringResource(R.string.tab_expenses)
                                )
                            },
                            label = { Text("Cash") }
                        )
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    FleetTopHeader(
                        activeProfile = uiState.activeProfile,
                        selectedYear = uiState.selectedYear,
                        selectedMonth = uiState.selectedMonth,
                        summary = uiState.summary,
                        onOpenProfileSwitcher = { showProfileSwitcher = true },
                        onOpenSettings = {
                            viewModel.refreshStorageStats()
                            showSettings = true
                        },
                        onPrevMonth = { viewModel.prevMonth() },
                        onNextMonth = { viewModel.nextMonth() },
                        onOpenMonthPicker = { showMonthPicker = true }
                    )

                    Box(modifier = Modifier.weight(1f)) {
                        when (currentTab) {
                            MainTab.LOG_SHEET -> {
                                LogSheetScreen(
                                    profile = uiState.activeProfile,
                                    year = uiState.selectedYear,
                                    month = uiState.selectedMonth,
                                    logs = uiState.logs,
                                    summary = uiState.summary,
                                    isTableView = uiState.isTableView,
                                    onToggleView = { viewModel.toggleTableView(it) },
                                    onAddLog = { editingLog = true to null },
                                    onEditLog = { editingLog = true to it },
                                    onDeleteLog = { deletingLog = it },
                                    onViewSignature = { entry ->
                                        entry.signatureBase64?.let { sig ->
                                            viewingImage = Triple(
                                                "Digital Signature",
                                                "${FormatUtils.formatDateFull(entry.dateIso)} • ${FormatUtils.formatKmPlain(entry.totalKms)} km",
                                                sig
                                            )
                                        }
                                    },
                                    onExportPdf = { viewModel.downloadLogSheetPdfDirectly() },
                                    onPreviewPdf = { viewModel.openLogSheetPdfPreview() },
                                    onExportCsv = { viewModel.exportLogSheetCsv(saveViaSaf = true) }
                                )
                            }

                            MainTab.EXPENSES -> {
                                ExpensesScreen(
                                    year = uiState.selectedYear,
                                    month = uiState.selectedMonth,
                                    entries = uiState.expenses,
                                    summary = uiState.summary,
                                    categoryTotals = uiState.categoryTotals,
                                    filter = uiState.expenseFilter,
                                    onFilterChange = { viewModel.setExpenseFilter(it) },
                                    onAddExpense = { editingExpense = Triple(true, false, null) },
                                    onAddAdvance = { editingExpense = Triple(true, true, null) },
                                    onEditEntry = { item ->
                                        editingExpense = Triple(true, item.isAdvance, item)
                                    },
                                    onDeleteEntry = { deletingExpense = it },
                                    onViewReceipt = { item ->
                                        item.receiptBase64?.let { rec ->
                                            viewingImage = Triple(
                                                "Receipt • ${item.category}",
                                                "${FormatUtils.formatDateFull(item.dateIso)} • ${FormatUtils.formatRupees(item.amount)}",
                                                rec
                                            )
                                        }
                                    },
                                    onExportPdf = { viewModel.downloadExpenseSheetPdfDirectly(includeReceipts = true) },
                                    onPreviewPdf = { viewModel.openExpenseSheetPdfPreview(includeReceipts = true) },
                                    onExportCsv = { viewModel.exportExpenseSheetCsv(saveViaSaf = true) }
                                )
                            }
                        }

                        if (isExporting) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Modals & Dialogs ---

    if (showMonthPicker) {
        MonthYearPickerDialog(
            initialYear = uiState.selectedYear,
            initialMonth = uiState.selectedMonth,
            onDismiss = { showMonthPicker = false },
            onConfirm = { y, m ->
                viewModel.setYearMonth(y, m)
                showMonthPicker = false
            }
        )
    }

    if (showProfileSwitcher) {
        ProfileSwitcherDialog(
            profiles = uiState.profiles,
            activeProfileId = uiState.activeProfile?.id,
            onSelect = { viewModel.selectProfile(it) },
            onAddNew = {
                showProfileSwitcher = false
                editingProfile = true to null
            },
            onEdit = { profile ->
                showProfileSwitcher = false
                editingProfile = true to profile
            },
            onDelete = { viewModel.deleteProfile(it) },
            onDismiss = { showProfileSwitcher = false }
        )
    }

    if (editingProfile.first) {
        ProfileEditorDialog(
            existing = editingProfile.second,
            onDismiss = { editingProfile = false to null },
            onSave = { id, company, driver, vehicleNo, stdHours ->
                viewModel.saveProfile(id, company, driver, vehicleNo, stdHours)
                editingProfile = false to null
            }
        )
    }

    if (editingLog.first) {
        LogEntryDialog(
            existing = editingLog.second,
            defaultDateIso = FormatUtils.defaultDateForMonth(uiState.selectedYear, uiState.selectedMonth),
            standardDutyHours = uiState.activeProfile?.standardDutyHours ?: 12.0,
            savedLocations = uiState.locations,
            fetchSuggestedStartKms = { dateIso, excludeId ->
                viewModel.getSuggestedStartingKms(dateIso, excludeId)
            },
            onAddLocation = { viewModel.addSavedLocation(it) },
            onDeleteLocation = { viewModel.deleteSavedLocation(it) },
            onDismiss = { editingLog = false to null },
            onSave = { id, dateIso, startTime, closeTime, startKms, closeKms, stops, dir, remark, sig ->
                viewModel.saveLogEntry(
                    id, dateIso, startTime, closeTime, startKms, closeKms, stops, dir, remark, sig
                )
                editingLog = false to null
            }
        )
    }

    deletingLog?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingLog = null },
            title = { Text("Delete Log Entry?") },
            text = {
                Text("Remove the car log entry for ${FormatUtils.formatDateFull(target.dateIso)} (${FormatUtils.formatKmPlain(target.totalKms)} km)?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteLogEntry(target.id)
                        deletingLog = null
                    }
                ) { Text(stringResource(R.string.delete), color = fleetColors.crimson) }
            },
            dismissButton = {
                TextButton(onClick = { deletingLog = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (editingExpense.first) {
        ExpenseEntryDialog(
            existing = editingExpense.third,
            isAdvance = editingExpense.second,
            defaultDateIso = FormatUtils.defaultDateForMonth(uiState.selectedYear, uiState.selectedMonth),
            onDismiss = { editingExpense = Triple(false, false, null) },
            onSave = { id, dateIso, isAdv, cat, amt, mode, notes, receipt ->
                viewModel.saveExpenseEntry(id, dateIso, isAdv, cat, amt, mode, notes, receipt)
                editingExpense = Triple(false, false, null)
            }
        )
    }

    deletingExpense?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingExpense = null },
            title = { Text(if (target.isAdvance) "Delete Advance Entry?" else "Delete Expense?") },
            text = {
                Text("Remove ${target.category} of ${FormatUtils.formatRupees(target.amount)} on ${FormatUtils.formatDateFull(target.dateIso)}?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteExpenseEntry(target.id)
                        deletingExpense = null
                    }
                ) { Text(stringResource(R.string.delete), color = fleetColors.crimson) }
            },
            dismissButton = {
                TextButton(onClick = { deletingExpense = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    viewingImage?.let { (title, subtitle, base64) ->
        Base64ImageViewerDialog(
            title = title,
            subtitle = subtitle,
            base64 = base64,
            onDismiss = { viewingImage = null }
        )
    }

    if (showSettings) {
        SettingsBackupDialog(
            stats = storageStats,
            locations = uiState.locations,
            onExportJson = { viewModel.requestExportBackupJson() },
            onShareJson = { viewModel.shareBackupJson(context) },
            onImportJson = {
                openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onAddLocation = { viewModel.addSavedLocation(it) },
            onDeleteLocation = { viewModel.deleteSavedLocation(it) },
            onDismiss = { showSettings = false }
        )
    }

    pendingRestore?.let { payload ->
        ConfirmRestoreDialog(
            payload = payload,
            onReplaceAll = {
                viewModel.confirmRestoreBackup(replaceExisting = true)
                showSettings = false
            },
            onMerge = {
                viewModel.confirmRestoreBackup(replaceExisting = false)
                showSettings = false
            },
            onDismiss = { viewModel.dismissPendingRestore() }
        )
    }

    pdfPreview?.let { preview ->
        PdfPreviewDialog(
            data = preview,
            onToggleReceipts = { include ->
                viewModel.openExpenseSheetPdfPreview(includeReceipts = include)
            },
            onPrint = {
                val ok = ExportUtils.printPdfFile(
                    context = context,
                    pdfFile = preview.file,
                    jobName = preview.file.nameWithoutExtension,
                    isLandscape = preview.isLandscape
                )
                if (!ok) {
                    viewModel.emitMessage("Print service unavailable on this device. Tap Save to download PDF.")
                }
            },
            onSaveFile = { viewModel.requestSaveCurrentPdf() },
            onShare = {
                val ok = ExportUtils.shareFile(
                    context = context,
                    file = preview.file,
                    mimeType = "application/pdf",
                    chooserTitle = "Share ${preview.title}"
                )
                if (!ok) {
                    viewModel.emitMessage("No share app found. Tap Save to download PDF.")
                }
            },
            onDismiss = { viewModel.dismissPdfPreview() }
        )
    }
}
