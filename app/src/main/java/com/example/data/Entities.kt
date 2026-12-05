package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import org.json.JSONArray
import org.json.JSONObject

data class TripStop(
    val from: String = "",
    val to: String = ""
)

object TripStopSerializer {
    fun toJson(stops: List<TripStop>): String {
        val arr = JSONArray()
        stops.forEach { stop ->
            val obj = JSONObject()
            obj.put("from", stop.from.trim())
            obj.put("to", stop.to.trim())
            arr.put(obj)
        }
        return arr.toString()
    }

    fun fromJson(json: String): List<TripStop> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                TripStop(
                    from = obj.optString("from", ""),
                    to = obj.optString("to", "")
                )
            }
        }.getOrElse { emptyList() }
    }
}

@Entity(tableName = "vehicle_profiles")
data class VehicleProfile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val companyName: String = "PHA INDIA PVT. LTD.",
    val driverName: String = "",
    val vehicleNo: String = "MH 14 KW 4108",
    val standardDutyHours: Double = 12.0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "car_log_entries",
    foreignKeys = [
        ForeignKey(
            entity = VehicleProfile::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId"), Index("dateIso")]
)
data class CarLogEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val profileId: Long,
    val dateIso: String,
    val startingTime: String,
    val closingTime: String,
    val startingKms: Double,
    val closingKms: Double,
    val totalKms: Double,
    val stopsJson: String,
    val direction: String = "",
    val dutyDurationMinutes: Int = 0,
    val extraHrs: Double = 0.0,
    val remark: String = "",
    val signatureBase64: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun stops(): List<TripStop> = TripStopSerializer.fromJson(stopsJson)
}

@Entity(
    tableName = "expense_entries",
    foreignKeys = [
        ForeignKey(
            entity = VehicleProfile::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId"), Index("dateIso")]
)
data class ExpenseEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val profileId: Long,
    val dateIso: String,
    val isAdvance: Boolean = false,
    val category: String,
    val amount: Double,
    val paymentMode: String = "Cash",
    val notes: String = "",
    val receiptBase64: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "saved_locations",
    indices = [Index(value = ["name"], unique = true)]
)
data class SavedLocation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

enum class ExpenseCategory(val label: String) {
    FUEL_CNG("Fuel/CNG"),
    TOLL_FASTAG("Toll/FASTag"),
    PARKING("Parking"),
    REPAIR_PUNCTURE("Repair/Puncture"),
    CAR_WASH("Car Wash"),
    TEA_FOOD("Tea/Food"),
    OTHER("Other");

    companion object {
        const val ADVANCE_LABEL = "Advance Received"
        fun allLabels(): List<String> = entries.map { it.label }
    }
}

enum class PaymentMode(val label: String) {
    CASH("Cash"),
    UPI("UPI"),
    COMPANY_CARD("Company Card");

    companion object {
        fun allLabels(): List<String> = entries.map { it.label }
    }
}

data class StorageStats(
    val profileCount: Int = 0,
    val logCount: Int = 0,
    val expenseCount: Int = 0,
    val advanceCount: Int = 0,
    val signatureCount: Int = 0,
    val receiptCount: Int = 0,
    val locationCount: Int = 0
)
