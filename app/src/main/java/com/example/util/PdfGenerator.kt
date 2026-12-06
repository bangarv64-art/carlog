package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.CarLogEntry
import com.example.data.ExpenseEntry
import com.example.data.VehicleProfile
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max

object PdfGenerator {

    private const val NAVY = 0xFF1D4ED8.toInt()
    private const val STEEL = 0xFF1E3A8A.toInt()
    private const val HEADER_TINT = 0xFFF1F5F9.toInt()
    private const val TABLE_HEADER_BG = 0xFFE2E8F0.toInt()
    private const val ROW_ALT = 0xFFF8FAFC.toInt()
    private const val BORDER = 0xFF64748B.toInt()
    private const val BORDER_DARK = 0xFF334155.toInt()
    private const val TEXT_MAIN = 0xFF0F172A.toInt()
    private const val TEXT_MUTED = 0xFF475569.toInt()
    private const val EMERALD = 0xFF059669.toInt()
    private const val CRIMSON = 0xFFDC2626.toInt()
    private const val AMBER_BG = 0xFFFEF3C7.toInt()

    /**
     * Generates an A4 Landscape (842 x 595 pt) corporate Daily Car Log Sheet PDF.
     * Contains ONLY Car Log Sheet rows, embedded offline signatures, and totals.
     */
    fun generateLogSheetPdf(
        context: Context,
        profile: VehicleProfile,
        year: Int,
        month: Int,
        logs: List<CarLogEntry>
    ): File {
        val pageWidth = 842
        val pageHeight = 595
        val margin = 24f
        val contentWidth = pageWidth - margin * 2 // 794f

        // 12 columns proportional sum = 794f
        val colWidths = floatArrayOf(
            52f, // DATE
            54f, // Starting Time
            54f, // Closing Time
            56f, // Starting KMS
            56f, // Closing KMS
            48f, // Total KMS
            96f, // From
            96f, // To
            58f, // Direction
            44f, // Extra Hrs
            92f, // Remark
            88f  // Sign
        )
        val colTitles = arrayOf(
            "DATE",
            "Starting\nTime",
            "Closing\nTime",
            "Starting\nKMS",
            "Closing\nKMS",
            "Total\nKMS",
            "From",
            "To",
            "Direction",
            "Extra\nHrs",
            "Remark",
            "Sign"
        )

        val sorted = logs.sortedWith(compareBy({ it.dateIso }, { it.startingTime }, { it.id }))
        val doc = PdfDocument()

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val metaLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val metaValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MAIN
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MAIN
            textSize = 7.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MAIN
            textSize = 7.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val cellBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MAIN
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val totalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.4f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val linePaint = Paint().apply {
            color = BORDER
            strokeWidth = 0.9f
            style = Paint.Style.STROKE
        }
        val darkLinePaint = Paint().apply {
            color = BORDER_DARK
            strokeWidth = 1f
            style = Paint.Style.STROKE
        }
        val fillPaint = Paint().apply { style = Paint.Style.FILL }

        fun drawHeader(canvas: Canvas, pageNum: Int, totalPages: Int, pageDateRange: String): Float {
            var y = margin
            // Blue top band (Year only in subtitle)
            fillPaint.color = NAVY
            canvas.drawRect(margin, y, margin + contentWidth, y + 36f, fillPaint)
            canvas.drawText(profile.companyName.ifBlank { "DAILY CAR LOG SHEET" }, margin + 12f, y + 17f, titlePaint)
            canvas.drawText("DAILY CAR LOG SHEET  •  $year", margin + 12f, y + 30f, subtitlePaint)

            val pageLabelPaint = Paint(subtitlePaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("Page $pageNum of $totalPages", margin + contentWidth - 12f, y + 22f, pageLabelPaint)
            y += 36f

            // Metadata bar (3 equal columns — STD. DAILY DUTY removed)
            fillPaint.color = HEADER_TINT
            canvas.drawRect(margin, y, margin + contentWidth, y + 26f, fillPaint)
            canvas.drawRect(margin, y, margin + contentWidth, y + 26f, darkLinePaint)

            val colThird = contentWidth / 3f
            val items = listOf(
                "DRIVER NAME" to profile.driverName.ifBlank { "________________" },
                "VEHICLE NO." to profile.vehicleNo.ifBlank { "-" },
                "MONTH & YEAR" to pageDateRange
            )
            items.forEachIndexed { idx, (label, value) ->
                val x = margin + idx * colThird
                if (idx > 0) canvas.drawLine(x, y, x, y + 26f, linePaint)
                canvas.drawText(label, x + 8f, y + 10f, metaLabelPaint)
                canvas.drawText(value, x + 8f, y + 21f, metaValPaint)
            }
            y += 32f

            // Table Header Row
            val headerH = 26f
            fillPaint.color = TABLE_HEADER_BG
            canvas.drawRect(margin, y, margin + contentWidth, y + headerH, fillPaint)
            canvas.drawRect(margin, y, margin + contentWidth, y + headerH, darkLinePaint)

            var cx = margin
            colTitles.forEachIndexed { i, title ->
                val w = colWidths[i]
                if (i > 0) canvas.drawLine(cx, y, cx, y + headerH, linePaint)
                val lines = title.split("\n")
                if (lines.size == 1) {
                    canvas.drawText(lines[0], cx + w / 2f, y + 16f, thPaint)
                } else {
                    canvas.drawText(lines[0], cx + w / 2f, y + 11f, thPaint)
                    canvas.drawText(lines[1], cx + w / 2f, y + 21f, thPaint)
                }
                cx += w
            }
            return y + headerH
        }

        // Pre-compute row heights and split into pages so each page knows its exact date range & independent totals
        data class PreparedLogRow(
            val log: CarLogEntry,
            val stops: List<com.example.data.TripStop>,
            val dirLines: List<String>,
            val remarkLines: List<String>,
            val rowH: Float
        )

        val headerTotalH = 36f + 32f + 26f // 94f
        val totalRowH = 26f
        val signOffReserveH = 50f // room below page total row for signature lines & footer
        val maxRowsHeight = (pageHeight - margin * 2) - headerTotalH - totalRowH - signOffReserveH

        val prepared = sorted.map { log ->
            val stops = log.stops().ifEmpty { listOf(com.example.data.TripStop("-", "-")) }
            val stopLineH = 12.5f
            val remarkLines = wrapText(log.remark, cellPaint, colWidths[10] - 6f)
            val dirLines = wrapText(log.direction, cellPaint, colWidths[8] - 6f)
            val contentLines = max(stops.size, max(remarkLines.size, dirLines.size))
            val rowH = max(28f, contentLines * stopLineH + 8f)
            PreparedLogRow(log, stops, dirLines, remarkLines, rowH)
        }

        val pagedRows = mutableListOf<List<PreparedLogRow>>()
        if (prepared.isEmpty()) {
            pagedRows.add(emptyList())
        } else {
            var currentPage = mutableListOf<PreparedLogRow>()
            var accH = 0f
            for (row in prepared) {
                if (currentPage.isNotEmpty() && accH + row.rowH > maxRowsHeight) {
                    pagedRows.add(currentPage)
                    currentPage = mutableListOf()
                    accH = 0f
                }
                currentPage.add(row)
                accH += row.rowH
            }
            if (currentPage.isNotEmpty()) pagedRows.add(currentPage)
        }

        val totalPages = pagedRows.size
        val kmX = margin + colWidths.take(5).sum()
        val extraX = margin + colWidths.take(9).sum()
        val kmCenterPaint = Paint(totalPaint).apply { textAlign = Paint.Align.CENTER }
        val sigLabelPaint = Paint(metaLabelPaint).apply { textAlign = Paint.Align.CENTER }

        pagedRows.forEachIndexed { pageIdx, pageRows ->
            val pageNum = pageIdx + 1
            val pageDates = pageRows.map { it.log.dateIso }
            val pageDateRange = FormatUtils.formatPageDateRange(
                dateIsos = pageDates,
                fallback = FormatUtils.formatMonthYear(year, month)
            )

            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            var y = drawHeader(canvas, pageNum, totalPages, pageDateRange)

            // Independent per-page totals (NO carry-forward / NO combined grand total)
            var pageKms = 0.0
            var pageExtra = 0.0

            if (pageRows.isEmpty()) {
                val emptyH = 44f
                canvas.drawRect(margin, y, margin + contentWidth, y + emptyH, linePaint)
                val emptyPaint = Paint(cellPaint).apply {
                    textAlign = Paint.Align.CENTER
                    color = TEXT_MUTED
                    textSize = 9.5f
                }
                canvas.drawText(
                    "No car log entries recorded for ${FormatUtils.formatMonthYear(year, month)}.",
                    margin + contentWidth / 2f,
                    y + 26f,
                    emptyPaint
                )
                y += emptyH
            } else {
                pageRows.forEachIndexed { rowIdx, item ->
                    val log = item.log
                    val stops = item.stops
                    val dirLines = item.dirLines
                    val remarkLines = item.remarkLines
                    val rowH = item.rowH

                    // Apply strict 12-hour OT rule internally for both regular days and Sundays
                    val (_, computedExtra) = FormatUtils.calculateDutyAndExtra(
                        log.startingTime,
                        log.closingTime,
                        FormatUtils.STANDARD_DUTY_HOURS
                    )
                    pageKms += log.totalKms
                    pageExtra += computedExtra

                    if (rowIdx % 2 == 1) {
                        fillPaint.color = ROW_ALT
                        canvas.drawRect(margin, y, margin + contentWidth, y + rowH, fillPaint)
                    }
                    canvas.drawRect(margin, y, margin + contentWidth, y + rowH, linePaint)

                    var cx = margin
                    fun drawCentered(text: String, width: Float, paint: Paint = cellPaint) {
                        val p = Paint(paint).apply { textAlign = Paint.Align.CENTER }
                        canvas.drawText(text, cx + width / 2f, y + rowH / 2f + 3f, p)
                    }

                    // 0: DATE
                    drawCentered(FormatUtils.formatDateCorporate(log.dateIso), colWidths[0], cellBoldPaint)
                    cx += colWidths[0]
                    canvas.drawLine(cx, y, cx, y + rowH, linePaint)

                    // 1: Starting Time
                    drawCentered(FormatUtils.formatTime12Hr(log.startingTime), colWidths[1])
                    cx += colWidths[1]
                    canvas.drawLine(cx, y, cx, y + rowH, linePaint)

                    // 2: Closing Time
                    drawCentered(FormatUtils.formatTime12Hr(log.closingTime), colWidths[2])
                    cx += colWidths[2]
                    canvas.drawLine(cx, y, cx, y + rowH, linePaint)

                    // 3: Starting KMS
                    drawCentered(FormatUtils.formatKmPlain(log.startingKms), colWidths[3])
                    cx += colWidths[3]
                    canvas.drawLine(cx, y, cx, y + rowH, linePaint)

                    // 4: Closing KMS
                    drawCentered(FormatUtils.formatKmPlain(log.closingKms), colWidths[4])
                    cx += colWidths[4]
                    canvas.drawLine(cx, y, cx, y + rowH, linePaint)

                    // 5: Total KMS
                    drawCentered(FormatUtils.formatKmPlain(log.totalKms), colWidths[5], cellBoldPaint)
                    cx += colWidths[5]
                    canvas.drawLine(cx, y, cx, y + rowH, linePaint)

                    // 6: From (stacked stops)
                    val fromX = cx
                    val fromW = colWidths[6]
                    val slotH = rowH / stops.size
                    stops.forEachIndexed { sIdx, stop ->
                        if (sIdx > 0) {
                            val sy = y + sIdx * slotH
                            canvas.drawLine(fromX, sy, fromX + fromW + colWidths[7], sy, linePaint)
                        }
                        val txt = truncateToWidth(stop.from.ifBlank { "-" }, cellPaint, fromW - 6f)
                        canvas.drawText(txt, fromX + 3f, y + sIdx * slotH + slotH / 2f + 2.8f, cellPaint)
                    }
                    cx += fromW
                    canvas.drawLine(cx, y, cx, y + rowH, linePaint)

                    // 7: To (stacked stops)
                    val toW = colWidths[7]
                    stops.forEachIndexed { sIdx, stop ->
                        val txt = truncateToWidth(stop.to.ifBlank { "-" }, cellPaint, toW - 6f)
                        canvas.drawText(txt, cx + 3f, y + sIdx * slotH + slotH / 2f + 2.8f, cellPaint)
                    }
                    cx += toW
                    canvas.drawLine(cx, y, cx, y + rowH, linePaint)

                    // 8: Direction
                    val dirStartY = y + (rowH - dirLines.size * 10f) / 2f + 8f
                    dirLines.forEachIndexed { li, lText ->
                        val p = Paint(cellPaint).apply { textAlign = Paint.Align.CENTER }
                        canvas.drawText(lText, cx + colWidths[8] / 2f, dirStartY + li * 10f, p)
                    }
                    cx += colWidths[8]
                    canvas.drawLine(cx, y, cx, y + rowH, linePaint)

                    // 9: Extra Hrs (strictly > 12h for all days including Sundays)
                    if (computedExtra > 0.0) {
                        fillPaint.color = AMBER_BG
                        canvas.drawRect(cx + 0.5f, y + 0.5f, cx + colWidths[9] - 0.5f, y + rowH - 0.5f, fillPaint)
                        drawCentered(FormatUtils.formatExtraHours(computedExtra), colWidths[9], cellBoldPaint)
                    } else {
                        drawCentered("0", colWidths[9])
                    }
                    cx += colWidths[9]
                    canvas.drawLine(cx, y, cx, y + rowH, linePaint)

                    // 10: Remark (strictly user-entered text only — never auto-filled on Sundays)
                    if (log.remark.isNotBlank()) {
                        val remStartY = y + (rowH - remarkLines.size * 10f) / 2f + 8f
                        remarkLines.forEachIndexed { li, lText ->
                            canvas.drawText(lText, cx + 3f, remStartY + li * 10f, cellPaint)
                        }
                    }
                    cx += colWidths[10]
                    canvas.drawLine(cx, y, cx, y + rowH, linePaint)

                    // 11: Sign (embedded offline Base64 PNG!)
                    val sigBmp = ImageUtils.decodeBase64Bitmap(log.signatureBase64)
                    if (sigBmp != null && !sigBmp.isRecycled && sigBmp.width > 0 && sigBmp.height > 0) {
                        val pad = 2.5f
                        val boxW = colWidths[11] - pad * 2
                        val boxH = rowH - pad * 2
                        val ratio = minOf(boxW / sigBmp.width, boxH / sigBmp.height)
                        val dw = sigBmp.width * ratio
                        val dh = sigBmp.height * ratio
                        val left = cx + (colWidths[11] - dw) / 2f
                        val top = y + (rowH - dh) / 2f
                        canvas.drawBitmap(
                            sigBmp,
                            Rect(0, 0, sigBmp.width, sigBmp.height),
                            RectF(left, top, left + dw, top + dh),
                            null
                        )
                    }

                    y += rowH
                }
            }

            // Blue Page-Wise Independent Summary Footer
            val (pageWorkingDays, pageSundayDays) = FormatUtils.countWorkingAndSundayDays(pageDates)
            fillPaint.color = NAVY
            canvas.drawRect(margin, y, margin + contentWidth, y + totalRowH, fillPaint)
            canvas.drawRect(margin, y, margin + contentWidth, y + totalRowH, darkLinePaint)

            val footerSummaryPaint = Paint(totalPaint).apply { textSize = 7.8f }
            canvas.drawText(
                "Working Days: $pageWorkingDays  |  Sunday Duty: $pageSundayDays",
                margin + 8f,
                y + 16.5f,
                footerSummaryPaint
            )

            canvas.drawText(FormatUtils.formatKm(pageKms), kmX + colWidths[5] / 2f, y + 16.5f, kmCenterPaint)
            canvas.drawText(
                if (pageExtra > 0.0) FormatUtils.formatExtraHours(pageExtra) else "0h",
                extraX + colWidths[9] / 2f,
                y + 16.5f,
                kmCenterPaint
            )
            y += totalRowH

            // Sign-off strip at bottom of each page
            val sigLineY = (y + 32f).coerceAtMost(pageHeight - margin - 14f)
            canvas.drawLine(margin + 20f, sigLineY, margin + 200f, sigLineY, darkLinePaint)
            canvas.drawText("Driver Signature", margin + 110f, sigLineY + 10f, sigLabelPaint)

            canvas.drawLine(margin + contentWidth - 220f, sigLineY, margin + contentWidth - 20f, sigLineY, darkLinePaint)
            canvas.drawText("Authorized Signatory / User", margin + contentWidth - 120f, sigLineY + 10f, sigLabelPaint)

            drawFooter(canvas, margin, contentWidth, pageHeight, "Offline Corporate Car Log Sheet • Generated by FleetLog")
            doc.finishPage(page)
        }

        val slug = FormatUtils.safeFileSlug(profile.vehicleNo)
        val fileName = "CarLogSheet_${slug}_${year}_${String.format("%02d", month)}.pdf"
        val outFile = File(ExportUtils.getExportDir(context), fileName)
        try {
            FileOutputStream(outFile).use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        return outFile
    }

    /**
     * Generates an A4 Portrait (595 x 842 pt) Petty Cash & Car Expense Statement PDF.
     * Contains ONLY Expenses & Advances, category-wise totals, net balance, and optional receipt thumbnails.
     */
    fun generateExpenseSheetPdf(
        context: Context,
        profile: VehicleProfile,
        year: Int,
        month: Int,
        entries: List<ExpenseEntry>,
        includeReceipts: Boolean = true
    ): File {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 28f
        val contentWidth = pageWidth - margin * 2 // 539f

        val sorted = entries.sortedWith(compareBy({ it.dateIso }, { it.id }))
        val totalAdvance = sorted.filter { it.isAdvance }.sumOf { it.amount }
        val totalSpent = sorted.filter { !it.isAdvance }.sumOf { it.amount }
        val netBalance = totalAdvance - totalSpent
        val balanceStatus = when {
            netBalance > 0.005 -> "Remaining Cash in Hand"
            netBalance < -0.005 -> "Payable to Driver"
            else -> "Settled"
        }

        val doc = PdfDocument()
        val fillPaint = Paint().apply { style = Paint.Style.FILL }
        val linePaint = Paint().apply {
            color = BORDER
            strokeWidth = 0.7f
            style = Paint.Style.STROKE
        }
        val darkLinePaint = Paint().apply {
            color = BORDER_DARK
            strokeWidth = 1f
            style = Paint.Style.STROKE
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            textSize = 8.8f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NAVY
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 7.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MAIN
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MAIN
            textSize = 8f
        }
        val cellBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MAIN
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        fun drawTopHeader(canvas: Canvas, pageNum: Int): Float {
            var y = margin
            fillPaint.color = NAVY
            canvas.drawRect(margin, y, margin + contentWidth, y + 38f, fillPaint)
            canvas.drawText(profile.companyName.ifBlank { "PETTY CASH STATEMENT" }, margin + 12f, y + 17f, titlePaint)
            canvas.drawText("PETTY CASH & CAR EXPENSE STATEMENT  •  ${FormatUtils.formatMonthYear(year, month).uppercase()}", margin + 12f, y + 31f, subPaint)
            val rp = Paint(subPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("Page $pageNum", margin + contentWidth - 12f, y + 22f, rp)
            y += 38f

            fillPaint.color = HEADER_TINT
            canvas.drawRect(margin, y, margin + contentWidth, y + 26f, fillPaint)
            canvas.drawRect(margin, y, margin + contentWidth, y + 26f, darkLinePaint)
            val t = contentWidth / 3f
            val metas = listOf(
                "DRIVER NAME" to profile.driverName.ifBlank { "________________" },
                "VEHICLE NO." to profile.vehicleNo.ifBlank { "-" },
                "STATEMENT PERIOD" to FormatUtils.formatMonthYear(year, month)
            )
            metas.forEachIndexed { idx, (k, v) ->
                val x = margin + idx * t
                if (idx > 0) canvas.drawLine(x, y, x, y + 26f, linePaint)
                canvas.drawText(k, x + 8f, y + 10f, labelPaint)
                canvas.drawText(v, x + 8f, y + 21f, valPaint)
            }
            return y + 34f
        }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = drawTopHeader(canvas, pageNum)

        // Summary 3 cards
        val cardW = (contentWidth - 16f) / 3f
        val cardH = 48f
        val summaryItems = listOf(
            Triple("TOTAL ADVANCE RECEIVED", FormatUtils.formatRupees(totalAdvance), EMERALD),
            Triple("TOTAL EXPENSES SPENT", FormatUtils.formatRupees(totalSpent), CRIMSON),
            Triple(balanceStatus.uppercase(), FormatUtils.formatRupees(abs(netBalance)), if (netBalance >= 0) EMERALD else CRIMSON)
        )
        summaryItems.forEachIndexed { idx, (lbl, amt, accent) ->
            val x = margin + idx * (cardW + 8f)
            fillPaint.color = ROW_ALT
            canvas.drawRect(x, y, x + cardW, y + cardH, fillPaint)
            fillPaint.color = accent
            canvas.drawRect(x, y, x + cardW, y + 3.5f, fillPaint)
            canvas.drawRect(x, y, x + cardW, y + cardH, linePaint)
            canvas.drawText(lbl, x + 8f, y + 17f, labelPaint)
            val ap = Paint(valPaint).apply {
                textSize = 13f
                color = accent
            }
            canvas.drawText(amt, x + 8f, y + 37f, ap)
        }
        y += cardH + 18f

        // Ledger Table
        canvas.drawText("EXPENSE & ADVANCE LEDGER", margin, y, sectionPaint)
        y += 8f

        val colW = floatArrayOf(56f, 48f, 84f, 64f, 143f, 72f, 72f) // sum = 539f
        val colH = arrayOf("DATE", "TYPE", "CATEGORY", "MODE", "NOTES", "ADVANCE (₹)", "EXPENSE (₹)")

        fun drawLedgerHeader(c: Canvas, topY: Float): Float {
            val h = 22f
            fillPaint.color = TABLE_HEADER_BG
            c.drawRect(margin, topY, margin + contentWidth, topY + h, fillPaint)
            c.drawRect(margin, topY, margin + contentWidth, topY + h, darkLinePaint)
            var cx = margin
            val hp = Paint(cellBoldPaint).apply { color = TEXT_MAIN; textSize = 7.4f; textAlign = Paint.Align.CENTER }
            colH.forEachIndexed { idx, text ->
                if (idx > 0) c.drawLine(cx, topY, cx, topY + h, linePaint)
                c.drawText(text, cx + colW[idx] / 2f, topY + 14f, hp)
                cx += colW[idx]
            }
            return topY + h
        }

        y = drawLedgerHeader(canvas, y)

        if (sorted.isEmpty()) {
            val eh = 36f
            canvas.drawRect(margin, y, margin + contentWidth, y + eh, linePaint)
            val ep = Paint(cellPaint).apply { textAlign = Paint.Align.CENTER; color = TEXT_MUTED }
            canvas.drawText("No expenses or advances recorded for this month.", margin + contentWidth / 2f, y + 21f, ep)
            y += eh
        } else {
            sorted.forEachIndexed { idx, item ->
                val noteLines = wrapText(item.notes.ifBlank { "-" }, cellPaint, colW[4] - 8f)
                val rowH = max(21f, noteLines.size * 10.5f + 8f)
                if (y + rowH > pageHeight - margin - 45f) {
                    drawFooter(canvas, margin, contentWidth, pageHeight, "Offline Petty Cash Statement • Generated by FleetLog")
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = drawTopHeader(canvas, pageNum)
                    y = drawLedgerHeader(canvas, y)
                }

                if (idx % 2 == 1) {
                    fillPaint.color = ROW_ALT
                    canvas.drawRect(margin, y, margin + contentWidth, y + rowH, fillPaint)
                }
                canvas.drawRect(margin, y, margin + contentWidth, y + rowH, linePaint)

                var cx = margin
                val midY = y + rowH / 2f + 3f
                val centerP = Paint(cellPaint).apply { textAlign = Paint.Align.CENTER }
                val rightP = Paint(cellBoldPaint).apply { textAlign = Paint.Align.RIGHT }

                canvas.drawText(FormatUtils.formatDateCorporate(item.dateIso), cx + colW[0] / 2f, midY, centerP)
                cx += colW[0]; canvas.drawLine(cx, y, cx, y + rowH, linePaint)

                val typeP = Paint(centerP).apply {
                    color = if (item.isAdvance) EMERALD else CRIMSON
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                canvas.drawText(if (item.isAdvance) "Advance" else "Expense", cx + colW[1] / 2f, midY, typeP)
                cx += colW[1]; canvas.drawLine(cx, y, cx, y + rowH, linePaint)

                canvas.drawText(truncateToWidth(item.category, cellPaint, colW[2] - 6f), cx + 4f, midY, cellPaint)
                cx += colW[2]; canvas.drawLine(cx, y, cx, y + rowH, linePaint)

                canvas.drawText(truncateToWidth(item.paymentMode, cellPaint, colW[3] - 4f), cx + colW[3] / 2f, midY, centerP)
                cx += colW[3]; canvas.drawLine(cx, y, cx, y + rowH, linePaint)

                val ny = y + (rowH - noteLines.size * 10.5f) / 2f + 8f
                noteLines.forEachIndexed { li, line ->
                    canvas.drawText(line, cx + 4f, ny + li * 10.5f, cellPaint)
                }
                cx += colW[4]; canvas.drawLine(cx, y, cx, y + rowH, linePaint)

                if (item.isAdvance) {
                    rightP.color = EMERALD
                    canvas.drawText(FormatUtils.formatRupees(item.amount, false), cx + colW[5] - 5f, midY, rightP)
                } else {
                    canvas.drawText("-", cx + colW[5] / 2f, midY, centerP)
                }
                cx += colW[5]; canvas.drawLine(cx, y, cx, y + rowH, linePaint)

                if (!item.isAdvance) {
                    rightP.color = CRIMSON
                    canvas.drawText(FormatUtils.formatRupees(item.amount, false), cx + colW[6] - 5f, midY, rightP)
                } else {
                    canvas.drawText("-", cx + colW[6] / 2f, midY, centerP)
                }
                y += rowH
            }
        }

        // Totals row
        val th = 24f
        fillPaint.color = NAVY
        canvas.drawRect(margin, y, margin + contentWidth, y + th, fillPaint)
        val tp = Paint(cellBoldPaint).apply { color = Color.WHITE; textSize = 8.4f }
        val trp = Paint(tp).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("TOTAL", margin + 8f, y + 15.5f, tp)
        val advX = margin + colW.take(5).sum()
        canvas.drawText(FormatUtils.formatRupees(totalAdvance, false), advX + colW[5] - 5f, y + 15.5f, trp)
        canvas.drawText(FormatUtils.formatRupees(totalSpent, false), advX + colW[5] + colW[6] - 5f, y + 15.5f, trp)
        y += th + 18f

        // Category-wise totals table
        val catTotals = sorted.filter { !it.isAdvance }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.size to list.sumOf { it.amount } }
            .toList()
            .sortedByDescending { it.second.second }

        if (catTotals.isNotEmpty()) {
            val neededH = 38f + catTotals.size * 19f
            if (y + neededH > pageHeight - margin - 55f) {
                drawFooter(canvas, margin, contentWidth, pageHeight, "Offline Petty Cash Statement • Generated by FleetLog")
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = drawTopHeader(canvas, pageNum)
            }
            canvas.drawText("CATEGORY-WISE EXPENSE SUMMARY", margin, y, sectionPaint)
            y += 7f
            val cw = 290f
            fillPaint.color = HEADER_TINT
            canvas.drawRect(margin, y, margin + cw, y + 20f, fillPaint)
            canvas.drawRect(margin, y, margin + cw, y + 20f, darkLinePaint)
            canvas.drawText("Category", margin + 8f, y + 13f, cellBoldPaint)
            val rp = Paint(cellBoldPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("Entries", margin + 190f, y + 13f, rp)
            canvas.drawText("Total (₹)", margin + cw - 8f, y + 13f, rp)
            y += 20f

            catTotals.forEachIndexed { idx, (cat, pair) ->
                val (count, sum) = pair
                if (idx % 2 == 1) {
                    fillPaint.color = ROW_ALT
                    canvas.drawRect(margin, y, margin + cw, y + 19f, fillPaint)
                }
                canvas.drawRect(margin, y, margin + cw, y + 19f, linePaint)
                canvas.drawText(cat, margin + 8f, y + 12.5f, cellPaint)
                val crp = Paint(cellPaint).apply { textAlign = Paint.Align.RIGHT }
                canvas.drawText(count.toString(), margin + 190f, y + 12.5f, crp)
                canvas.drawText(FormatUtils.formatRupees(sum), margin + cw - 8f, y + 12.5f, rp)
                y += 19f
            }
            y += 18f
        }

        // Sign-off block
        val signY = (y + 28f).coerceAtMost(pageHeight - margin - 26f)
        val slp = Paint(labelPaint).apply { textAlign = Paint.Align.CENTER }
        canvas.drawLine(margin + 16f, signY, margin + 186f, signY, darkLinePaint)
        canvas.drawText("Driver Signature", margin + 101f, signY + 11f, slp)
        canvas.drawLine(margin + contentWidth - 186f, signY, margin + contentWidth - 16f, signY, darkLinePaint)
        canvas.drawText("Accounts / Approved By", margin + contentWidth - 101f, signY + 11f, slp)

        drawFooter(canvas, margin, contentWidth, pageHeight, "Offline Petty Cash Statement • Generated by FleetLog")
        doc.finishPage(page)

        // Optional Receipt Photo Thumbnails Appendix
        val withReceipts = if (includeReceipts) sorted.filter { !it.receiptBase64.isNullOrBlank() } else emptyList()
        if (withReceipts.isNotEmpty()) {
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas
            y = drawTopHeader(canvas, pageNum)
            canvas.drawText("ATTACHED RECEIPT PHOTOS (${withReceipts.size})", margin, y, sectionPaint)
            y += 12f

            val gap = 14f
            val boxW = (contentWidth - gap) / 2f
            val boxH = 210f
            var col = 0

            withReceipts.forEach { item ->
                if (y + boxH > pageHeight - margin - 24f) {
                    drawFooter(canvas, margin, contentWidth, pageHeight, "Receipt Appendix • Generated by FleetLog")
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = drawTopHeader(canvas, pageNum)
                    canvas.drawText("ATTACHED RECEIPT PHOTOS (CONT.)", margin, y, sectionPaint)
                    y += 12f
                    col = 0
                }
                val bx = margin + col * (boxW + gap)
                fillPaint.color = ROW_ALT
                canvas.drawRect(bx, y, bx + boxW, y + boxH, fillPaint)
                canvas.drawRect(bx, y, bx + boxW, y + boxH, linePaint)

                val bmp = ImageUtils.decodeBase64Bitmap(item.receiptBase64)
                if (bmp != null && !bmp.isRecycled && bmp.width > 0 && bmp.height > 0) {
                    val imgMaxW = boxW - 12f
                    val imgMaxH = boxH - 38f
                    val ratio = minOf(imgMaxW / bmp.width, imgMaxH / bmp.height)
                    val dw = bmp.width * ratio
                    val dh = bmp.height * ratio
                    val left = bx + (boxW - dw) / 2f
                    val top = y + 6f + (imgMaxH - dh) / 2f
                    canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), RectF(left, top, left + dw, top + dh), null)
                }

                val captionY = y + boxH - 22f
                canvas.drawLine(bx, captionY - 8f, bx + boxW, captionY - 8f, linePaint)
                canvas.drawText(
                    "${FormatUtils.formatDateCorporate(item.dateIso)} • ${item.category}",
                    bx + 8f,
                    captionY + 4f,
                    cellBoldPaint
                )
                val amtP = Paint(cellBoldPaint).apply { textAlign = Paint.Align.RIGHT; color = STEEL }
                canvas.drawText(FormatUtils.formatRupees(item.amount), bx + boxW - 8f, captionY + 4f, amtP)
                if (item.notes.isNotBlank()) {
                    canvas.drawText(truncateToWidth(item.notes, labelPaint, boxW - 16f), bx + 8f, captionY + 15f, labelPaint)
                }

                if (col == 0) {
                    col = 1
                } else {
                    col = 0
                    y += boxH + gap
                }
            }

            drawFooter(canvas, margin, contentWidth, pageHeight, "Receipt Appendix • Generated by FleetLog")
            doc.finishPage(page)
        }

        val slug = FormatUtils.safeFileSlug(profile.vehicleNo)
        val fileName = "ExpenseSheet_${slug}_${year}_${String.format("%02d", month)}.pdf"
        val outFile = File(ExportUtils.getExportDir(context), fileName)
        try {
            FileOutputStream(outFile).use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        return outFile
    }

    private fun drawFooter(canvas: Canvas, margin: Float, contentWidth: Float, pageHeight: Int, text: String) {
        val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 7f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(text, margin + contentWidth / 2f, pageHeight - 10f, fp)
    }

    private fun truncateToWidth(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int = 4): List<String> {
        if (text.isBlank()) return listOf("")
        val words = text.trim().split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var current = ""
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (current.isNotEmpty()) lines.add(current)
                current = truncateToWidth(word, paint, maxWidth)
                if (lines.size >= maxLines - 1) break
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) lines.add(current)
        return lines.ifEmpty { listOf("") }
    }
}
