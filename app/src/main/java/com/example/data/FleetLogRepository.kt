package com.example.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

class FleetLogRepository(private val db: AppDatabase) {
    private val profileDao = db.vehicleProfileDao()
    private val logDao = db.carLogDao()
    private val expenseDao = db.expenseDao()
    private val locationDao = db.savedLocationDao()

    fun observeProfiles(): Flow<List<VehicleProfile>> = profileDao.observeAll()

    fun observeLocations(): Flow<List<SavedLocation>> = locationDao.observeAll()

    fun observeLogsForMonth(profileId: Long, year: Int, month: Int): Flow<List<CarLogEntry>> {
        val prefix = String.format("%04d-%02d-%%", year, month)
        return logDao.observeByProfileAndMonth(profileId, prefix)
    }

    fun observeExpensesForMonth(profileId: Long, year: Int, month: Int): Flow<List<ExpenseEntry>> {
        val prefix = String.format("%04d-%02d-%%", year, month)
        return expenseDao.observeByProfileAndMonth(profileId, prefix)
    }

    suspend fun ensureDefaultsSeeded(): Long {
        val existingProfiles = profileDao.getAll()
        val firstProfileId = if (existingProfiles.isEmpty()) {
            profileDao.insert(
                VehicleProfile(
                    companyName = "PHA INDIA PVT. LTD.",
                    driverName = "",
                    vehicleNo = "MH 14 KW 4108",
                    standardDutyHours = 12.0
                )
            )
        } else {
            existingProfiles.first().id
        }

        if (locationDao.count() == 0) {
            DEFAULT_LOCATIONS.forEach { loc ->
                locationDao.insert(SavedLocation(name = loc))
            }
        }
        return firstProfileId
    }

    suspend fun insertProfile(profile: VehicleProfile): Long = profileDao.insert(profile)

    suspend fun updateProfile(profile: VehicleProfile) = profileDao.update(profile)

    suspend fun migrateDefaultDutyTo12Hours() {
        db.withTransaction {
            val profiles = profileDao.getAll()
            val updatedIds = mutableSetOf<Long>()
            for (p in profiles) {
                if (p.standardDutyHours == 10.0) {
                    profileDao.update(p.copy(standardDutyHours = 12.0))
                    updatedIds.add(p.id)
                }
            }
            if (updatedIds.isNotEmpty()) {
                val allLogs = logDao.getAll()
                for (log in allLogs) {
                    if (log.profileId in updatedIds) {
                        val (durationMins, extraHrs) = com.example.util.FormatUtils.calculateDutyAndExtra(
                            log.startingTime,
                            log.closingTime,
                            12.0
                        )
                        logDao.update(
                            log.copy(
                                dutyDurationMinutes = durationMins,
                                extraHrs = extraHrs
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun deleteProfile(profile: VehicleProfile) {
        if (profileDao.count() > 1) {
            profileDao.delete(profile)
        }
    }

    suspend fun getSuggestedStartingKms(
        profileId: Long,
        dateIso: String,
        excludeId: Long = 0L
    ): Double? {
        return logDao.getPreviousClosingKms(profileId, dateIso, excludeId)
            ?: logDao.getLatestClosingKms(profileId)
    }

    suspend fun saveLogEntry(entry: CarLogEntry): Long {
        return if (entry.id == 0L) {
            logDao.insert(entry)
        } else {
            logDao.update(entry)
            entry.id
        }
    }

    suspend fun deleteLogEntry(id: Long) = logDao.deleteById(id)

    suspend fun saveExpenseEntry(entry: ExpenseEntry): Long {
        return if (entry.id == 0L) {
            expenseDao.insert(entry)
        } else {
            expenseDao.update(entry)
            entry.id
        }
    }

    suspend fun deleteExpenseEntry(id: Long) = expenseDao.deleteById(id)

    suspend fun addLocation(name: String) {
        val cleaned = name.trim()
        if (cleaned.isNotEmpty()) {
            locationDao.insert(SavedLocation(name = cleaned))
        }
    }

    suspend fun deleteLocation(id: Long) = locationDao.deleteById(id)

    suspend fun getStorageStats(): StorageStats {
        val profiles = profileDao.getAll()
        val logs = logDao.getAll()
        val expenses = expenseDao.getAll()
        val locations = locationDao.getAll()
        return StorageStats(
            profileCount = profiles.size,
            logCount = logs.size,
            expenseCount = expenses.count { !it.isAdvance },
            advanceCount = expenses.count { it.isAdvance },
            signatureCount = logs.count { !it.signatureBase64.isNullOrBlank() },
            receiptCount = expenses.count { !it.receiptBase64.isNullOrBlank() },
            locationCount = locations.size
        )
    }

    suspend fun getAllDataSnapshot(): BackupPayload {
        return BackupPayload(
            profiles = profileDao.getAll(),
            logs = logDao.getAll(),
            expenses = expenseDao.getAll(),
            locations = locationDao.getAll()
        )
    }

    suspend fun restoreSnapshot(payload: BackupPayload, replaceExisting: Boolean): Long {
        return db.withTransaction {
            val idMap = mutableMapOf<Long, Long>()
            if (replaceExisting) {
                logDao.deleteAll()
                expenseDao.deleteAll()
                profileDao.deleteAll()
                locationDao.deleteAll()
            }

            for (profile in payload.profiles) {
                val newId = profileDao.insert(profile.copy(id = 0L))
                idMap[profile.id] = newId
            }

            val fallbackProfileId = idMap.values.firstOrNull()
                ?: profileDao.getAll().firstOrNull()?.id
                ?: profileDao.insert(VehicleProfile())

            for (log in payload.logs) {
                val mappedProfileId = idMap[log.profileId] ?: fallbackProfileId
                logDao.insert(log.copy(id = 0L, profileId = mappedProfileId))
            }

            for (expense in payload.expenses) {
                val mappedProfileId = idMap[expense.profileId] ?: fallbackProfileId
                expenseDao.insert(expense.copy(id = 0L, profileId = mappedProfileId))
            }

            for (location in payload.locations) {
                if (location.name.isNotBlank()) {
                    locationDao.insert(SavedLocation(name = location.name.trim()))
                }
            }

            fallbackProfileId
        }
    }

    companion object {
        val DEFAULT_LOCATIONS = listOf(
            "Panchashil",
            "PHA",
            "Rodem",
            "Wellington",
            "HMI"
        )
    }
}

data class BackupPayload(
    val profiles: List<VehicleProfile>,
    val logs: List<CarLogEntry>,
    val expenses: List<ExpenseEntry>,
    val locations: List<SavedLocation>,
    val exportedAt: Long = System.currentTimeMillis()
)
