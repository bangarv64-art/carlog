package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VehicleProfileDao {
    @Query("SELECT * FROM vehicle_profiles ORDER BY id ASC")
    fun observeAll(): Flow<List<VehicleProfile>>

    @Query("SELECT * FROM vehicle_profiles ORDER BY id ASC")
    suspend fun getAll(): List<VehicleProfile>

    @Query("SELECT COUNT(*) FROM vehicle_profiles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: VehicleProfile): Long

    @Update
    suspend fun update(profile: VehicleProfile)

    @Delete
    suspend fun delete(profile: VehicleProfile)

    @Query("DELETE FROM vehicle_profiles")
    suspend fun deleteAll()
}

@Dao
interface CarLogDao {
    @Query(
        "SELECT * FROM car_log_entries " +
            "WHERE profileId = :profileId AND dateIso LIKE :monthPrefix " +
            "ORDER BY dateIso ASC, startingTime ASC, id ASC"
    )
    fun observeByProfileAndMonth(profileId: Long, monthPrefix: String): Flow<List<CarLogEntry>>

    @Query(
        "SELECT closingKms FROM car_log_entries " +
            "WHERE profileId = :profileId " +
            "ORDER BY dateIso DESC, closingTime DESC, id DESC LIMIT 1"
    )
    suspend fun getLatestClosingKms(profileId: Long): Double?

    @Query(
        "SELECT closingKms FROM car_log_entries " +
            "WHERE profileId = :profileId AND dateIso <= :dateIso AND id != :excludeId " +
            "ORDER BY dateIso DESC, closingTime DESC, id DESC LIMIT 1"
    )
    suspend fun getPreviousClosingKms(profileId: Long, dateIso: String, excludeId: Long): Double?

    @Query("SELECT * FROM car_log_entries ORDER BY dateIso ASC, id ASC")
    suspend fun getAll(): List<CarLogEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: CarLogEntry): Long

    @Update
    suspend fun update(entry: CarLogEntry)

    @Query("DELETE FROM car_log_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM car_log_entries")
    suspend fun deleteAll()
}

@Dao
interface ExpenseDao {
    @Query(
        "SELECT * FROM expense_entries " +
            "WHERE profileId = :profileId AND dateIso LIKE :monthPrefix " +
            "ORDER BY dateIso DESC, id DESC"
    )
    fun observeByProfileAndMonth(profileId: Long, monthPrefix: String): Flow<List<ExpenseEntry>>

    @Query("SELECT * FROM expense_entries ORDER BY dateIso ASC, id ASC")
    suspend fun getAll(): List<ExpenseEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: ExpenseEntry): Long

    @Update
    suspend fun update(entry: ExpenseEntry)

    @Query("DELETE FROM expense_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM expense_entries")
    suspend fun deleteAll()
}

@Dao
interface SavedLocationDao {
    @Query("SELECT * FROM saved_locations ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<SavedLocation>>

    @Query("SELECT * FROM saved_locations ORDER BY id ASC")
    suspend fun getAll(): List<SavedLocation>

    @Query("SELECT COUNT(*) FROM saved_locations")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(location: SavedLocation): Long

    @Query("DELETE FROM saved_locations WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM saved_locations")
    suspend fun deleteAll()
}
