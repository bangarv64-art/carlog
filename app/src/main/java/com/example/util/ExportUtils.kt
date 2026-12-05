package com.example.util

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.BackupPayload
import com.example.data.CarLogEntry
import com.example.data.ExpenseEntry
import com.example.data.SavedLocation
import com.example.data.VehicleProfile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object ExportUtils {

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    /**
     * Independent CSV export containing ONLY the Daily Car Log Sheet entries and totals.
     */
    fun buildLogSheetCsv(
        profile: VehicleProfile,
        year: Int,
        month: Int,
        logs: List<CarLogEntry>
    ): String {
        val sb = StringBuilder()
        sb.append("\uFEFF") // UTF-8 BOM for clean Excel compatibility
        sb.appendLine(listOf("DAILY CAR LOG SHEET").joinToString(",") { csvEscape(it) })
        sb.appendLine(
            listOf(
                "Company Name", profile.companyName,
                "Driver Name", profile.driverName.ifBlank { "-" },
                "Vehicle No.", profile.vehicleNo,
                "Month", FormatUtils.formatMonthYear(year, month),
                "Std Duty Hrs", FormatUtils.formatExtraHoursDecimal(profile.standardDutyHours)
            ).joinToString(",") { csvEscape(it) }
        )
        sb.appendLine()

        val headers = listOf(
            "DATE",
            "Starting Time",
            "Closing Time",
            "Starting KMS",
            "Closing KMS",
            "Total KMS",
            "From",
            "To",
            "Direction",
            "Extra Hrs",
            "Remark",
            "Sign"
        )
        sb.appendLine(headers.joinToString(",") { csvEscape(it) })

        var sumKms = 0.0
        var sumExtraHrs = 0.0
        logs.sortedWith(compareBy({ it.dateIso }, { it.startingTime }, { it.id })).forEach { log ->
            sumKms += log.totalKms
            sumExtraHrs += log.extraHrs
            val stops = log.stops()
            val fromJoined = stops.map { it.from }.filter { it.isNotBlank() }.joinToString("\n")
            val toJoined = stops.map { it.to }.filter { it.isNotBlank() }.joinToString("\n")
            val row = listOf(
                FormatUtils.formatDateCorporate(log.dateIso),
                FormatUtils.formatTime12Hr(log.startingTime),
                FormatUtils.formatTime12Hr(log.closingTime),
                FormatUtils.formatKmPlain(log.startingKms),
                FormatUtils.formatKmPlain(log.closingKms),
                FormatUtils.formatKmPlain(log.totalKms),
                fromJoined,
                toJoined,
                log.direction,
                FormatUtils.formatExtraHoursDecimal(log.extraHrs),
                log.remark,
                if (!log.signatureBase64.isNullOrBlank()) "Signed" else ""
            )
            sb.appendLine(row.joinToString(",") { csvEscape(it) })
        }

        val workingDays = logs.map { it.dateIso }.distinct().size
        val totalRow = listOf(
            "TOTAL ($workingDays Days)",
            "",
            "",
            "",
            "",
            FormatUtils.formatKmPlain(sumKms),
            "",
            "",
            "",
            FormatUtils.formatExtraHoursDecimal(sumExtraHrs),
            "",
            ""
        )
        sb.appendLine(totalRow.joinToString(",") { csvEscape(it) })
        return sb.toString()
    }

    /**
     * Independent CSV export containing ONLY Petty Cash Expenses & Advance Received entries.
     */
    fun buildExpenseSheetCsv(
        profile: VehicleProfile,
        year: Int,
        month: Int,
        entries: List<ExpenseEntry>
    ): String {
        val sb = StringBuilder()
        sb.append("\uFEFF")
        sb.appendLine(listOf("PETTY CASH & CAR EXPENSE SHEET").joinToString(",") { csvEscape(it) })
        sb.appendLine(
            listOf(
                "Company Name", profile.companyName,
                "Driver Name", profile.driverName.ifBlank { "-" },
                "Vehicle No.", profile.vehicleNo,
                "Month", FormatUtils.formatMonthYear(year, month)
            ).joinToString(",") { csvEscape(it) }
        )
        sb.appendLine()

        val totalAdvance = entries.filter { it.isAdvance }.sumOf { it.amount }
        val totalSpent = entries.filter { !it.isAdvance }.sumOf { it.amount }
        val netBalance = totalAdvance - totalSpent
        val status = when {
            netBalance > 0.005 -> "Remaining Cash in Hand"
            netBalance < -0.005 -> "Payable to Driver"
            else -> "Settled"
        }

        sb.appendLine(listOf("SUMMARY", "Amount (INR)", "Status").joinToString(",") { csvEscape(it) })
        sb.appendLine(listOf("Total Advance Received", String.format("%.2f", totalAdvance), "").joinToString(",") { csvEscape(it) })
        sb.appendLine(listOf("Total Expenses Spent", String.format("%.2f", totalSpent), "").joinToString(",") { csvEscape(it) })
        sb.appendLine(listOf("Net Balance", String.format("%.2f", netBalance), status).joinToString(",") { csvEscape(it) })
        sb.appendLine()

        val headers = listOf(
            "DATE",
            "Type",
            "Category",
            "Payment Mode",
            "Advance Received (INR)",
            "Expense Spent (INR)",
            "Notes",
            "Receipt Attached"
        )
        sb.appendLine(headers.joinToString(",") { csvEscape(it) })

        entries.sortedWith(compareBy({ it.dateIso }, { it.id })).forEach { item ->
            val row = listOf(
                FormatUtils.formatDateCorporate(item.dateIso),
                if (item.isAdvance) "Advance" else "Expense",
                item.category,
                item.paymentMode,
                if (item.isAdvance) String.format("%.2f", item.amount) else "",
                if (!item.isAdvance) String.format("%.2f", item.amount) else "",
                item.notes,
                if (!item.receiptBase64.isNullOrBlank()) "Yes" else "No"
            )
            sb.appendLine(row.joinToString(",") { csvEscape(it) })
        }

        sb.appendLine(
            listOf(
                "TOTAL",
                "",
                "",
                "",
                String.format("%.2f", totalAdvance),
                String.format("%.2f", totalSpent),
                "$status: ${FormatUtils.formatRupees(kotlin.math.abs(netBalance), includeSymbol = false)} INR",
                ""
            ).joinToString(",") { csvEscape(it) }
        )

        val categoryTotals = entries.filter { !it.isAdvance }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .toList()
            .sortedByDescending { it.second }

        if (categoryTotals.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine(listOf("CATEGORY-WISE TOTALS", "Amount (INR)").joinToString(",") { csvEscape(it) })
            categoryTotals.forEach { (cat, amt) ->
                sb.appendLine(listOf(cat, String.format("%.2f", amt)).joinToString(",") { csvEscape(it) })
            }
        }

        return sb.toString()
    }

    fun serializeBackupJson(payload: BackupPayload): String {
        val root = JSONObject()
        root.put("app", "FleetLog")
        root.put("version", 1)
        root.put("exportedAt", payload.exportedAt)

        val profilesArr = JSONArray()
        payload.profiles.forEach { p ->
            profilesArr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("companyName", p.companyName)
                    put("driverName", p.driverName)
                    put("vehicleNo", p.vehicleNo)
                    put("standardDutyHours", p.standardDutyHours)
                    put("createdAt", p.createdAt)
                }
            )
        }
        root.put("profiles", profilesArr)

        val logsArr = JSONArray()
        payload.logs.forEach { l ->
            logsArr.put(
                JSONObject().apply {
                    put("id", l.id)
                    put("profileId", l.profileId)
                    put("dateIso", l.dateIso)
                    put("startingTime", l.startingTime)
                    put("closingTime", l.closingTime)
                    put("startingKms", l.startingKms)
                    put("closingKms", l.closingKms)
                    put("totalKms", l.totalKms)
                    put("stopsJson", l.stopsJson)
                    put("direction", l.direction)
                    put("dutyDurationMinutes", l.dutyDurationMinutes)
                    put("extraHrs", l.extraHrs)
                    put("remark", l.remark)
                    put("signatureBase64", l.signatureBase64 ?: JSONObject.NULL)
                    put("createdAt", l.createdAt)
                }
            )
        }
        root.put("logs", logsArr)

        val expArr = JSONArray()
        payload.expenses.forEach { e ->
            expArr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("profileId", e.profileId)
                    put("dateIso", e.dateIso)
                    put("isAdvance", e.isAdvance)
                    put("category", e.category)
                    put("amount", e.amount)
                    put("paymentMode", e.paymentMode)
                    put("notes", e.notes)
                    put("receiptBase64", e.receiptBase64 ?: JSONObject.NULL)
                    put("createdAt", e.createdAt)
                }
            )
        }
        root.put("expenses", expArr)

        val locArr = JSONArray()
        payload.locations.forEach { loc ->
            locArr.put(
                JSONObject().apply {
                    put("id", loc.id)
                    put("name", loc.name)
                    put("createdAt", loc.createdAt)
                }
            )
        }
        root.put("locations", locArr)

        return root.toString(2)
    }

    fun parseBackupJson(json: String): Result<BackupPayload> = runCatching {
        val root = JSONObject(json)
        val profilesArr = root.optJSONArray("profiles")
            ?: throw IllegalArgumentException("Invalid backup: missing profiles list.")

        val profiles = List(profilesArr.length()) { i ->
            val o = profilesArr.getJSONObject(i)
            VehicleProfile(
                id = o.optLong("id", (i + 1).toLong()),
                companyName = o.optString("companyName", "PHA INDIA PVT. LTD."),
                driverName = o.optString("driverName", ""),
                vehicleNo = o.optString("vehicleNo", ""),
                standardDutyHours = o.optDouble("standardDutyHours", 12.0),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }

        val logsArr = root.optJSONArray("logs") ?: JSONArray()
        val logs = List(logsArr.length()) { i ->
            val o = logsArr.getJSONObject(i)
            CarLogEntry(
                id = o.optLong("id", 0L),
                profileId = o.optLong("profileId", 0L),
                dateIso = o.getString("dateIso"),
                startingTime = o.optString("startingTime", "09:00"),
                closingTime = o.optString("closingTime", "19:00"),
                startingKms = o.optDouble("startingKms", 0.0),
                closingKms = o.optDouble("closingKms", 0.0),
                totalKms = o.optDouble("totalKms", 0.0),
                stopsJson = o.optString("stopsJson", "[]"),
                direction = o.optString("direction", ""),
                dutyDurationMinutes = o.optInt("dutyDurationMinutes", 0),
                extraHrs = o.optDouble("extraHrs", 0.0),
                remark = o.optString("remark", ""),
                signatureBase64 = if (o.isNull("signatureBase64")) null else o.optString("signatureBase64", "").ifBlank { null },
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }

        val expArr = root.optJSONArray("expenses") ?: JSONArray()
        val expenses = List(expArr.length()) { i ->
            val o = expArr.getJSONObject(i)
            ExpenseEntry(
                id = o.optLong("id", 0L),
                profileId = o.optLong("profileId", 0L),
                dateIso = o.getString("dateIso"),
                isAdvance = o.optBoolean("isAdvance", false),
                category = o.optString("category", "Other"),
                amount = o.optDouble("amount", 0.0),
                paymentMode = o.optString("paymentMode", "Cash"),
                notes = o.optString("notes", ""),
                receiptBase64 = if (o.isNull("receiptBase64")) null else o.optString("receiptBase64", "").ifBlank { null },
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }

        val locArr = root.optJSONArray("locations") ?: JSONArray()
        val locations = List(locArr.length()) { i ->
            val o = locArr.getJSONObject(i)
            SavedLocation(
                id = o.optLong("id", 0L),
                name = o.optString("name", ""),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }

        BackupPayload(
            profiles = profiles,
            logs = logs,
            expenses = expenses,
            locations = locations,
            exportedAt = root.optLong("exportedAt", System.currentTimeMillis())
        )
    }

    fun getExportDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun writeCacheTextFile(context: Context, fileName: String, content: String): File {
        val file = File(getExportDir(context), fileName)
        file.writeText(content, Charsets.UTF_8)
        return file
    }

    fun saveToAppDocuments(
        context: Context,
        fileName: String,
        contentText: String? = null,
        sourceFile: File? = null
    ): Result<File> = runCatching {
        val dir = context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOCUMENTS)
            ?: File(context.filesDir, "documents")
        if (!dir.exists()) dir.mkdirs()
        val dest = File(dir, fileName)
        if (sourceFile != null && sourceFile.exists()) {
            sourceFile.copyTo(dest, overwrite = true)
        } else if (contentText != null) {
            dest.writeText(contentText, Charsets.UTF_8)
        } else {
            error("No content available to save")
        }
        dest
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
        }.isSuccess
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String, isLandscape: Boolean): Boolean {
        return runCatching {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                ?: return false
            val adapter = object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder(pdfFile.name)
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                        .build()
                    callback.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>,
                    destination: ParcelFileDescriptor,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback
                ) {
                    runCatching {
                        FileInputStream(pdfFile).use { input ->
                            FileOutputStream(destination.fileDescriptor).use { output ->
                                input.copyTo(output)
                            }
                        }
                    }.onSuccess {
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    }.onFailure { err ->
                        callback.onWriteFailed(err.message)
                    }
                }
            }

            val mediaSize = if (isLandscape) {
                PrintAttributes.MediaSize.ISO_A4.asLandscape()
            } else {
                PrintAttributes.MediaSize.ISO_A4.asPortrait()
            }
            val attrs = PrintAttributes.Builder()
                .setMediaSize(mediaSize)
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build()
            printManager.print(jobName, adapter, attrs)
        }.isSuccess
    }
}
