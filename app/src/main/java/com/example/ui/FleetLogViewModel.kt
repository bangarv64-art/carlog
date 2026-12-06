package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FleetLogApplication
import com.example.data.BackupPayload
import com.example.data.CarLogEntry
import com.example.data.ExpenseEntry
import com.example.data.SavedLocation
import com.example.data.StorageStats
import com.example.data.TripStop
import com.example.data.TripStopSerializer
import com.example.data.VehicleProfile
import com.example.util.ExportUtils
import com.example.util.FormatUtils
import com.example.util.PdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class MainTab {
    LOG_SHEET,
    EXPENSES
}

enum class ExpenseFilter {
    ALL,
    EXPENSES,
    ADVANCES
}

data class MonthlySummary(
    val workingDays: Int = 0,
    val sundayDutyDays: Int = 0,
    val totalKms: Double = 0.0,
    val totalExtraHrs: Double = 0.0,
    val totalAdvance: Double = 0.0,
    val totalSpent: Double = 0.0
) {
    val netBalance: Double get() = totalAdvance - totalSpent
}

data class CategoryTotal(
    val category: String,
    val count: Int,
    val amount: Double
)

data class PdfPreviewData(
    val file: File,
    val title: String,
    val isLandscape: Boolean,
    val isExpenseSheet: Boolean,
    val includeReceipts: Boolean
)

data class PendingFileSave(
    val suggestedName: String,
    val mimeType: String,
    val contentText: String? = null,
    val sourceFile: File? = null
)

data class FleetUiState(
    val isReady: Boolean = false,
    val profiles: List<VehicleProfile> = emptyList(),
    val activeProfile: VehicleProfile? = null,
    val selectedYear: Int = FormatUtils.currentYearMonth().first,
    val selectedMonth: Int = FormatUtils.currentYearMonth().second,
    val logs: List<CarLogEntry> = emptyList(),
    val expenses: List<ExpenseEntry> = emptyList(),
    val locations: List<SavedLocation> = emptyList(),
    val summary: MonthlySummary = MonthlySummary(),
    val categoryTotals: List<CategoryTotal> = emptyList(),
    val isTableView: Boolean = true,
    val expenseFilter: ExpenseFilter = ExpenseFilter.ALL
)

@OptIn(ExperimentalCoroutinesApi::class)
class FleetLogViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as FleetLogApplication).repository
    private val prefs = application.getSharedPreferences("fleetlog_prefs", Context.MODE_PRIVATE)

    private val _selectedProfileId = MutableStateFlow(prefs.getLong(KEY_ACTIVE_PROFILE, -1L))
    private val _selectedYearMonth = MutableStateFlow(FormatUtils.currentYearMonth())
    private val _isTableView = MutableStateFlow(true)
    private val _expenseFilter = MutableStateFlow(ExpenseFilter.ALL)
    private val _isReady = MutableStateFlow(false)

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _pdfPreview = MutableStateFlow<PdfPreviewData?>(null)
    val pdfPreview: StateFlow<PdfPreviewData?> = _pdfPreview.asStateFlow()

    private val _pendingBackupRestore = MutableStateFlow<BackupPayload?>(null)
    val pendingBackupRestore: StateFlow<BackupPayload?> = _pendingBackupRestore.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _saveRequests = MutableSharedFlow<PendingFileSave>(extraBufferCapacity = 4)
    val saveRequests: SharedFlow<PendingFileSave> = _saveRequests.asSharedFlow()

    private val profilesFlow = repository.observeProfiles()
    private val locationsFlow = repository.observeLocations()

    private val activeProfileFlow = combine(profilesFlow, _selectedProfileId) { profiles, selectedId ->
        profiles.firstOrNull { it.id == selectedId } ?: profiles.firstOrNull()
    }

    private val logsFlow = combine(activeProfileFlow, _selectedYearMonth) { profile, ym ->
        profile?.id to ym
    }.flatMapLatest { (profileId, ym) ->
        if (profileId == null) flowOf(emptyList())
        else repository.observeLogsForMonth(profileId, ym.first, ym.second)
    }

    private val expensesFlow = combine(activeProfileFlow, _selectedYearMonth) { profile, ym ->
        profile?.id to ym
    }.flatMapLatest { (profileId, ym) ->
        if (profileId == null) flowOf(emptyList())
        else repository.observeExpensesForMonth(profileId, ym.first, ym.second)
    }

    val uiState: StateFlow<FleetUiState> = combine(
        combine(profilesFlow, activeProfileFlow, _selectedYearMonth, _isReady) { p, a, ym, r ->
            Quad(p, a, ym, r)
        },
        combine(logsFlow, expensesFlow, locationsFlow) { l, e, loc ->
            Triple(l, e, loc)
        },
        _isTableView,
        _expenseFilter
    ) { head, data, isTable, expFilter ->
        val (profiles, active, ym, ready) = head
        val (logs, expenses, locations) = data
        val (workingDays, sundayDutyDays) = FormatUtils.countWorkingAndSundayDays(logs.map { it.dateIso })
        val totalKms = logs.sumOf { it.totalKms }
        val totalExtra = logs.sumOf { log ->
            FormatUtils.calculateDutyAndExtra(
                log.startingTime,
                log.closingTime,
                FormatUtils.STANDARD_DUTY_HOURS
            ).second
        }
        val totalAdvance = expenses.filter { it.isAdvance }.sumOf { it.amount }
        val totalSpent = expenses.filter { !it.isAdvance }.sumOf { it.amount }

        val catTotals = expenses.filter { !it.isAdvance }
            .groupBy { it.category }
            .map { (cat, items) -> CategoryTotal(cat, items.size, items.sumOf { it.amount }) }
            .sortedByDescending { it.amount }

        FleetUiState(
            isReady = ready,
            profiles = profiles,
            activeProfile = active,
            selectedYear = ym.first,
            selectedMonth = ym.second,
            logs = logs,
            expenses = expenses,
            locations = locations,
            summary = MonthlySummary(
                workingDays = workingDays,
                sundayDutyDays = sundayDutyDays,
                totalKms = totalKms,
                totalExtraHrs = totalExtra,
                totalAdvance = totalAdvance,
                totalSpent = totalSpent
            ),
            categoryTotals = catTotals,
            isTableView = isTable,
            expenseFilter = expFilter
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = FleetUiState()
    )

    init {
        viewModelScope.launch {
            val defaultId = repository.ensureDefaultsSeeded()
            if (!prefs.getBoolean(KEY_MIGRATED_12H_DUTY, false)) {
                repository.migrateDefaultDutyTo12Hours()
                prefs.edit().putBoolean(KEY_MIGRATED_12H_DUTY, true).apply()
            }
            if (_selectedProfileId.value <= 0L) {
                _selectedProfileId.value = defaultId
                prefs.edit().putLong(KEY_ACTIVE_PROFILE, defaultId).apply()
            }
            _isReady.value = true
            refreshStorageStats()
        }
    }

    fun selectProfile(profileId: Long) {
        _selectedProfileId.value = profileId
        prefs.edit().putLong(KEY_ACTIVE_PROFILE, profileId).apply()
    }

    fun prevMonth() {
        val (y, m) = _selectedYearMonth.value
        _selectedYearMonth.value = if (m == 1) (y - 1) to 12 else y to (m - 1)
    }

    fun nextMonth() {
        val (y, m) = _selectedYearMonth.value
        _selectedYearMonth.value = if (m == 12) (y + 1) to 1 else y to (m + 1)
    }

    fun setYearMonth(year: Int, month: Int) {
        _selectedYearMonth.value = year to month.coerceIn(1, 12)
    }

    fun toggleTableView(isTable: Boolean) {
        _isTableView.value = isTable
    }

    fun setExpenseFilter(filter: ExpenseFilter) {
        _expenseFilter.value = filter
    }

    fun saveProfile(
        id: Long,
        companyName: String,
        driverName: String,
        vehicleNo: String
    ) {
        viewModelScope.launch {
            val cleaned = VehicleProfile(
                id = id,
                companyName = companyName.trim().ifEmpty { "PHA INDIA PVT. LTD." },
                driverName = driverName.trim(),
                vehicleNo = vehicleNo.trim().uppercase(),
                standardDutyHours = FormatUtils.STANDARD_DUTY_HOURS
            )
            if (id == 0L) {
                val newId = repository.insertProfile(cleaned)
                selectProfile(newId)
                _messages.tryEmit("Added vehicle profile ${cleaned.vehicleNo}")
            } else {
                repository.updateProfile(cleaned)
                _messages.tryEmit("Updated profile ${cleaned.vehicleNo}")
            }
            refreshStorageStats()
        }
    }

    fun deleteProfile(profile: VehicleProfile) {
        viewModelScope.launch {
            val all = uiState.value.profiles
            if (all.size <= 1) {
                _messages.tryEmit("At least one vehicle profile is required.")
                return@launch
            }
            repository.deleteProfile(profile)
            val fallback = all.firstOrNull { it.id != profile.id }
            if (fallback != null) selectProfile(fallback.id)
            _messages.tryEmit("Deleted profile ${profile.vehicleNo}")
            refreshStorageStats()
        }
    }

    suspend fun getSuggestedStartingKms(dateIso: String, excludeId: Long = 0L): Double? {
        val profileId = uiState.value.activeProfile?.id ?: return null
        return repository.getSuggestedStartingKms(profileId, dateIso, excludeId)
    }

    fun saveLogEntry(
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
    ) {
        val profile = uiState.value.activeProfile ?: return
        val totalKms = (closingKms - startingKms).coerceAtLeast(0.0)
        val (durationMins, extraHrs) = FormatUtils.calculateDutyAndExtra(
            startingTime,
            closingTime,
            FormatUtils.STANDARD_DUTY_HOURS
        )
        val cleanedStops = stops
            .map { TripStop(it.from.trim(), it.to.trim()) }
            .filter { it.from.isNotEmpty() || it.to.isNotEmpty() }
            .ifEmpty { listOf(TripStop("", "")) }

        viewModelScope.launch {
            repository.saveLogEntry(
                CarLogEntry(
                    id = id,
                    profileId = profile.id,
                    dateIso = dateIso,
                    startingTime = startingTime,
                    closingTime = closingTime,
                    startingKms = startingKms,
                    closingKms = closingKms,
                    totalKms = totalKms,
                    stopsJson = TripStopSerializer.toJson(cleanedStops),
                    direction = direction.trim(),
                    dutyDurationMinutes = durationMins,
                    extraHrs = extraHrs,
                    remark = remark.trim(),
                    signatureBase64 = signatureBase64
                )
            )
            // Switch month view automatically if user logged a different month
            val parts = dateIso.split("-")
            if (parts.size == 3) {
                val y = parts[0].toIntOrNull()
                val m = parts[1].toIntOrNull()
                if (y != null && m != null && (y != uiState.value.selectedYear || m != uiState.value.selectedMonth)) {
                    setYearMonth(y, m)
                }
            }
            _messages.tryEmit(if (id == 0L) "Log entry saved offline" else "Log entry updated")
            refreshStorageStats()
        }
    }

    fun deleteLogEntry(id: Long) {
        viewModelScope.launch {
            repository.deleteLogEntry(id)
            _messages.tryEmit("Log entry deleted")
            refreshStorageStats()
        }
    }

    fun saveExpenseEntry(
        id: Long,
        dateIso: String,
        isAdvance: Boolean,
        category: String,
        amount: Double,
        paymentMode: String,
        notes: String,
        receiptBase64: String?
    ) {
        val profile = uiState.value.activeProfile ?: return
        viewModelScope.launch {
            repository.saveExpenseEntry(
                ExpenseEntry(
                    id = id,
                    profileId = profile.id,
                    dateIso = dateIso,
                    isAdvance = isAdvance,
                    category = if (isAdvance) "Advance Received" else category,
                    amount = amount,
                    paymentMode = paymentMode,
                    notes = notes.trim(),
                    receiptBase64 = if (isAdvance) null else receiptBase64
                )
            )
            val parts = dateIso.split("-")
            if (parts.size == 3) {
                val y = parts[0].toIntOrNull()
                val m = parts[1].toIntOrNull()
                if (y != null && m != null && (y != uiState.value.selectedYear || m != uiState.value.selectedMonth)) {
                    setYearMonth(y, m)
                }
            }
            val label = if (isAdvance) "Advance recorded offline" else "Expense saved offline"
            _messages.tryEmit(if (id == 0L) label else "Entry updated")
            refreshStorageStats()
        }
    }

    fun deleteExpenseEntry(id: Long) {
        viewModelScope.launch {
            repository.deleteExpenseEntry(id)
            _messages.tryEmit("Entry deleted")
            refreshStorageStats()
        }
    }

    fun addSavedLocation(name: String) {
        viewModelScope.launch {
            repository.addLocation(name)
            refreshStorageStats()
        }
    }

    fun deleteSavedLocation(id: Long) {
        viewModelScope.launch {
            repository.deleteLocation(id)
            refreshStorageStats()
        }
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            _storageStats.value = repository.getStorageStats()
        }
    }

    // --- Independent Tab 1 Exports (Car Log Sheet ONLY) ---
    fun downloadLogSheetPdfDirectly() {
        val state = uiState.value
        val profile = state.activeProfile ?: return
        viewModelScope.launch {
            _isExporting.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    PdfGenerator.generateLogSheetPdf(
                        context = getApplication(),
                        profile = profile,
                        year = state.selectedYear,
                        month = state.selectedMonth,
                        logs = state.logs
                    )
                }
            }
            _isExporting.value = false
            result.onSuccess { file ->
                _saveRequests.tryEmit(
                    PendingFileSave(
                        suggestedName = file.name,
                        mimeType = "application/pdf",
                        sourceFile = file
                    )
                )
            }.onFailure { err ->
                _messages.tryEmit("PDF error: ${err.message ?: "Could not generate Log Sheet PDF"}")
            }
        }
    }

    fun openLogSheetPdfPreview() {
        val state = uiState.value
        val profile = state.activeProfile ?: return
        viewModelScope.launch {
            _isExporting.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    PdfGenerator.generateLogSheetPdf(
                        context = getApplication(),
                        profile = profile,
                        year = state.selectedYear,
                        month = state.selectedMonth,
                        logs = state.logs
                    )
                }
            }
            _isExporting.value = false
            result.onSuccess { file ->
                _pdfPreview.value = PdfPreviewData(
                    file = file,
                    title = "Car Log Sheet • ${FormatUtils.formatMonthYear(state.selectedYear, state.selectedMonth)}",
                    isLandscape = true,
                    isExpenseSheet = false,
                    includeReceipts = false
                )
            }.onFailure {
                _messages.tryEmit("Failed to generate Log Sheet PDF: ${it.message}")
            }
        }
    }

    fun exportLogSheetCsv(saveViaSaf: Boolean) {
        val state = uiState.value
        val profile = state.activeProfile ?: return
        viewModelScope.launch {
            val csv = withContext(Dispatchers.Default) {
                ExportUtils.buildLogSheetCsv(profile, state.selectedYear, state.selectedMonth, state.logs)
            }
            val slug = FormatUtils.safeFileSlug(profile.vehicleNo)
            val fileName = "CarLogSheet_${slug}_${state.selectedYear}_${String.format("%02d", state.selectedMonth)}.csv"
            if (saveViaSaf) {
                _saveRequests.tryEmit(
                    PendingFileSave(
                        suggestedName = fileName,
                        mimeType = "text/csv",
                        contentText = csv
                    )
                )
            } else {
                val file = withContext(Dispatchers.IO) {
                    ExportUtils.writeCacheTextFile(getApplication(), fileName, csv)
                }
                runCatching {
                    ExportUtils.shareFile(getApplication<Application>().applicationContext.let { it }, file, "text/csv", "Share Car Log Sheet CSV")
                }
            }
        }
    }

    // --- Independent Tab 2 Exports (Expenses & Advances ONLY) ---
    fun downloadExpenseSheetPdfDirectly(includeReceipts: Boolean = true) {
        val state = uiState.value
        val profile = state.activeProfile ?: return
        viewModelScope.launch {
            _isExporting.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    PdfGenerator.generateExpenseSheetPdf(
                        context = getApplication(),
                        profile = profile,
                        year = state.selectedYear,
                        month = state.selectedMonth,
                        entries = state.expenses,
                        includeReceipts = includeReceipts
                    )
                }
            }
            _isExporting.value = false
            result.onSuccess { file ->
                _saveRequests.tryEmit(
                    PendingFileSave(
                        suggestedName = file.name,
                        mimeType = "application/pdf",
                        sourceFile = file
                    )
                )
            }.onFailure { err ->
                _messages.tryEmit("PDF error: ${err.message ?: "Could not generate Expense PDF"}")
            }
        }
    }

    fun openExpenseSheetPdfPreview(includeReceipts: Boolean = true) {
        val state = uiState.value
        val profile = state.activeProfile ?: return
        viewModelScope.launch {
            _isExporting.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    PdfGenerator.generateExpenseSheetPdf(
                        context = getApplication(),
                        profile = profile,
                        year = state.selectedYear,
                        month = state.selectedMonth,
                        entries = state.expenses,
                        includeReceipts = includeReceipts
                    )
                }
            }
            _isExporting.value = false
            result.onSuccess { file ->
                _pdfPreview.value = PdfPreviewData(
                    file = file,
                    title = "Expense Statement • ${FormatUtils.formatMonthYear(state.selectedYear, state.selectedMonth)}",
                    isLandscape = false,
                    isExpenseSheet = true,
                    includeReceipts = includeReceipts
                )
            }.onFailure {
                _messages.tryEmit("Failed to generate Expense PDF: ${it.message}")
            }
        }
    }

    fun exportExpenseSheetCsv(saveViaSaf: Boolean) {
        val state = uiState.value
        val profile = state.activeProfile ?: return
        viewModelScope.launch {
            val csv = withContext(Dispatchers.Default) {
                ExportUtils.buildExpenseSheetCsv(profile, state.selectedYear, state.selectedMonth, state.expenses)
            }
            val slug = FormatUtils.safeFileSlug(profile.vehicleNo)
            val fileName = "ExpenseSheet_${slug}_${state.selectedYear}_${String.format("%02d", state.selectedMonth)}.csv"
            if (saveViaSaf) {
                _saveRequests.tryEmit(
                    PendingFileSave(
                        suggestedName = fileName,
                        mimeType = "text/csv",
                        contentText = csv
                    )
                )
            }
        }
    }

    fun dismissPdfPreview() {
        _pdfPreview.value = null
    }

    fun requestSaveCurrentPdf() {
        val preview = _pdfPreview.value ?: return
        _saveRequests.tryEmit(
            PendingFileSave(
                suggestedName = preview.file.name,
                mimeType = "application/pdf",
                sourceFile = preview.file
            )
        )
    }

    // --- Full Offline JSON Backup & Restore ---
    fun requestExportBackupJson() {
        viewModelScope.launch {
            _isExporting.value = true
            val json = withContext(Dispatchers.IO) {
                val snapshot = repository.getAllDataSnapshot()
                ExportUtils.serializeBackupJson(snapshot)
            }
            _isExporting.value = false
            val today = FormatUtils.todayIso()
            _saveRequests.tryEmit(
                PendingFileSave(
                    suggestedName = "FleetLog_Backup_$today.json",
                    mimeType = "application/json",
                    contentText = json
                )
            )
        }
    }

    fun shareBackupJson(context: Context) {
        viewModelScope.launch {
            _isExporting.value = true
            val file = withContext(Dispatchers.IO) {
                val snapshot = repository.getAllDataSnapshot()
                val json = ExportUtils.serializeBackupJson(snapshot)
                ExportUtils.writeCacheTextFile(context, "FleetLog_Backup_${FormatUtils.todayIso()}.json", json)
            }
            _isExporting.value = false
            ExportUtils.shareFile(context, file, "application/json", "Share FleetLog Backup")
        }
    }

    fun writePendingFileToUri(context: Context, uri: Uri, pending: PendingFileSave) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        if (pending.sourceFile != null) {
                            pending.sourceFile.inputStream().use { it.copyTo(out) }
                        } else if (pending.contentText != null) {
                            out.write(pending.contentText.toByteArray(Charsets.UTF_8))
                        }
                    } ?: error("Could not open destination file")
                }
            }
            result.onSuccess {
                _messages.tryEmit("Saved ${pending.suggestedName}")
            }.onFailure {
                _messages.tryEmit("Save failed: ${it.message}")
            }
        }
    }

    fun savePendingFileFallback(context: Context, pending: PendingFileSave) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                ExportUtils.saveToAppDocuments(
                    context = context,
                    fileName = pending.suggestedName,
                    contentText = pending.contentText,
                    sourceFile = pending.sourceFile
                )
            }
            result.onSuccess { dest ->
                _messages.tryEmit("Downloaded ${dest.name} to Documents")
            }.onFailure { err ->
                _messages.tryEmit("Download failed: ${err.message}")
            }
        }
    }

    fun readBackupFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Could not read selected file")
                    ExportUtils.parseBackupJson(text).getOrThrow()
                }
            }
            result.onSuccess { payload ->
                _pendingBackupRestore.value = payload
            }.onFailure {
                _messages.tryEmit("Invalid backup file: ${it.message}")
            }
        }
    }

    fun confirmRestoreBackup(replaceExisting: Boolean) {
        val payload = _pendingBackupRestore.value ?: return
        viewModelScope.launch {
            _pendingBackupRestore.value = null
            val firstId = withContext(Dispatchers.IO) {
                repository.restoreSnapshot(payload, replaceExisting)
            }
            selectProfile(firstId)
            refreshStorageStats()
            val mode = if (replaceExisting) "Replaced with" else "Merged"
            _messages.tryEmit("$mode ${payload.logs.size} logs & ${payload.expenses.size} expenses")
        }
    }

    fun dismissPendingRestore() {
        _pendingBackupRestore.value = null
    }

    fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    companion object {
        private const val KEY_ACTIVE_PROFILE = "active_profile_id"
        private const val KEY_MIGRATED_12H_DUTY = "migrated_default_duty_12h"
    }
}
