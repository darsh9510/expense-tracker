package com.darsh.expensetracker.feature.reports.data

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.feature.reports.domain.BreakdownLine
import com.darsh.expensetracker.feature.reports.domain.CsvExport
import com.darsh.expensetracker.feature.reports.domain.Period
import com.darsh.expensetracker.feature.reports.domain.ReportMath
import com.darsh.expensetracker.feature.reports.domain.Savings
import com.darsh.expensetracker.feature.reports.domain.Change
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Writes export files to the app's private cache and shares them through Android's share sheet (spec 5.9).
 * Each new export clears the earlier ones, so old files never pile up.
 */
object Exporter {
    /** Matches the FileProvider in the app's manifest. */
    private fun authority(context: Context) = context.packageName + ".exports"

    private fun freshDir(context: Context): File =
        File(context.cacheDir, "exports").apply { deleteRecursively(); mkdirs() }

    /** Writes the CSV text and returns a shareable link to it. */
    suspend fun writeCsv(context: Context, name: String, csv: String): Uri = withContext(Dispatchers.IO) {
        val file = File(freshDir(context), name)
        file.bufferedWriter(Charsets.UTF_8).use { w ->
            w.write("﻿") // a byte order mark, so Excel reads ₹ and other letters as UTF-8
            csv.chunked(64 * 1024).forEach { w.write(it) }
        }
        FileProvider.getUriForFile(context, authority(context), file)
    }

    /** What the report PDF shows. */
    data class PdfReport(
        val period: Period,
        val filters: String?,
        val spent: Change,
        val income: Change,
        val previousName: String,
        val savings: Savings,
        val categories: List<BreakdownLine>,
        val top: List<Triple<String, String, Long>>, // description, "Food · 3 Dec", amount
        val incomeLines: List<BreakdownLine>,
    )

    /** Draws the report on A4 pages and returns a shareable link to it. */
    suspend fun writePdf(context: Context, name: String, r: PdfReport): Uri = withContext(Dispatchers.IO) {
        val file = File(freshDir(context), name)
        val doc = PdfDocument()
        val w = 595 // A4 in points
        val h = 842
        val margin = 40f
        val title = Paint().apply { textSize = 20f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val heading = Paint().apply { textSize = 13f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val body = Paint().apply { textSize = 10.5f; isAntiAlias = true }
        val grey = Paint(body).apply { color = Color.DKGRAY }
        val right = Paint(body).apply { textAlign = Paint.Align.RIGHT }

        var pageNo = 0
        var page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, ++pageNo).create())
        var y = margin
        fun ensure(space: Float) {
            if (y + space > h - margin) {
                doc.finishPage(page)
                page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, ++pageNo).create())
                y = margin
            }
        }
        fun text(t: String, p: Paint = body, gap: Float = 15f) { ensure(gap); y += gap; page.canvas.drawText(t, margin, y, p) }
        fun row(left: String, value: String) {
            ensure(15f); y += 15f
            page.canvas.drawText(left, margin, y, body)
            page.canvas.drawText(value, w - margin, y, right)
        }

        text("Expense report", title, 22f)
        text(r.period.label(), heading, 20f)
        r.filters?.let { text("Filters: $it", grey) }
        text("Made on " + LocalDate.now().format(DateTimeFormatter.ofPattern("d MMMM yyyy")), grey)

        y += 10f
        text("Totals", heading, 22f)
        row("Spent", Money.formatList(r.spent.nowPaise))
        text("   " + ReportMath.changeText(r.spent, r.previousName), grey)
        row("Income", Money.formatList(r.income.nowPaise))
        text("   " + ReportMath.changeText(r.income, r.previousName), grey)
        row("Saved", Money.formatList(r.savings.savedPaise))
        row("Savings rate", r.savings.rateText)

        if (r.categories.isNotEmpty()) {
            y += 10f
            text("Spending by category", heading, 22f)
            // The donut, drawn as arcs in each category's colour.
            ensure(170f)
            val box = RectF(margin, y + 10f, margin + 150f, y + 160f)
            val total = r.categories.sumOf { it.paise }.toFloat()
            var start = -90f
            val arc = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 32f; isAntiAlias = true }
            r.categories.forEach { line ->
                val sweep = 360f * line.paise / total
                arc.color = runCatching { Color.parseColor(line.color) }.getOrDefault(Color.GRAY)
                page.canvas.drawArc(RectF(box.left + 16, box.top + 16, box.right - 16, box.bottom - 16), start, sweep, false, arc)
                start += sweep
            }
            // The table beside it.
            var ty = y + 20f
            val tx = margin + 180f
            r.categories.take(9).forEach { line ->
                val dot = Paint().apply { color = runCatching { Color.parseColor(line.color) }.getOrDefault(Color.GRAY); isAntiAlias = true }
                page.canvas.drawCircle(tx, ty - 4f, 4f, dot)
                page.canvas.drawText(line.name, tx + 10f, ty, body)
                page.canvas.drawText("${line.percent}%", w - margin - 90f, ty, right)
                page.canvas.drawText(Money.formatList(line.paise), w - margin, ty, right)
                ty += 15f
            }
            y += 170f
            r.categories.drop(9).forEach { line -> row(line.name + "  (${line.percent}%)", Money.formatList(line.paise)) }
        }

        if (r.top.isNotEmpty()) {
            y += 10f
            text("Top spends", heading, 22f)
            r.top.forEach { (what, detail, paise) ->
                row(what, Money.formatList(paise))
                text("   $detail", grey, 13f)
            }
        }

        if (r.incomeLines.isNotEmpty()) {
            y += 10f
            text("Income by category", heading, 22f)
            r.incomeLines.forEach { row(it.name, Money.formatList(it.paise)) }
        }

        doc.finishPage(page)
        file.outputStream().use(doc::writeTo)
        doc.close()
        FileProvider.getUriForFile(context, authority(context), file)
    }

    /** Opens Android's share sheet for the file. */
    fun share(context: Context, uri: Uri, mime: String, title: String) {
        val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
