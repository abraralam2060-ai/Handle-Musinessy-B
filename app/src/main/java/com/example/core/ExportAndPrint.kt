package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.BillType
import com.example.data.BillWithLines
import com.example.data.OrganizationEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExportAndPrint {

    fun exportCsvAndShare(
        context: Context,
        fileName: String,
        headers: List<String>,
        rows: List<List<String>>
    ) {
        val exportDir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
        val safeName = fileName.replace(Regex("[^A-Za-z0-9_.-]"), "_")
        val file = File(exportDir, if (safeName.endsWith(".csv")) safeName else "$safeName.csv")

        val sb = StringBuilder()
        // UTF-8 BOM so Excel opens Nepali Unicode / Devanagari cleanly
        sb.append('\uFEFF')
        sb.append(headers.joinToString(",") { escapeCsv(it) }).append("\n")
        for (row in rows) {
            sb.append(row.joinToString(",") { escapeCsv(it) }).append("\n")
        }
        file.writeText(sb.toString(), Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, safeName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export Report (Excel / CSV)"))
    }

    private fun escapeCsv(value: String): String {
        val needsQuote = value.contains(",") || value.contains("\"") || value.contains("\n")
        return if (needsQuote) "\"${value.replace("\"", "\"\"")}\"" else value
    }

    fun printBillPdf(
        context: Context,
        org: OrganizationEntity,
        billWithLines: BillWithLines,
        reprintLabel: String
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val jobName = "IRD_Bill_${billWithLines.bill.billNumber}"
        printManager.print(
            jobName,
            object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes?,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder("$jobName.pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(1)
                        .build()
                    callback.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback
                ) {
                    val doc = PdfDocument()
                    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
                    val page = doc.startPage(pageInfo)
                    drawSchedule6InvoicePage(page.canvas, org, billWithLines, reprintLabel)
                    doc.finishPage(page)

                    try {
                        FileOutputStream(destination.fileDescriptor).use { out ->
                            doc.writeTo(out)
                        }
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback.onWriteFailed(e.message)
                    } finally {
                        doc.close()
                    }
                }
            },
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .build()
        )
    }

    fun printReportPdf(
        context: Context,
        title: String,
        subtitle: String,
        headers: List<String>,
        rows: List<List<String>>
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val jobName = "IRD_Report_${title.replace(" ", "_")}"
        printManager.print(
            jobName,
            object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes?,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder("$jobName.pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(1)
                        .build()
                    callback.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback
                ) {
                    val doc = PdfDocument()
                    val pageInfo = PdfDocument.PageInfo.Builder(842, 595, 1).create() // A4 Landscape for wide IRD tables
                    val page = doc.startPage(pageInfo)
                    drawReportTablePage(page.canvas, title, subtitle, headers, rows)
                    doc.finishPage(page)
                    try {
                        FileOutputStream(destination.fileDescriptor).use { out -> doc.writeTo(out) }
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback.onWriteFailed(e.message)
                    } finally {
                        doc.close()
                    }
                }
            },
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape())
                .build()
        )
    }

    private fun drawSchedule6InvoicePage(
        canvas: Canvas,
        org: OrganizationEntity,
        billWithLines: BillWithLines,
        reprintLabel: String
    ) {
        val bill = billWithLines.bill
        val mainColor = runCatching { Color.parseColor(org.mainColorHex) }.getOrDefault(0xFF1E3A5F.toInt())
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mainColor
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 9.5f
        }
        val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GRAY
            textSize = 8f
        }

        var y = 46f
        canvas.drawText(org.name, 40f, y, titlePaint)
        val typeTitle = BillType.displayName(bill.billType).uppercase(Locale.US)
        val typeWidth = titlePaint.measureText(typeTitle)
        canvas.drawText(typeTitle, 555f - typeWidth, y, titlePaint)

        y += 15f
        if (org.address.isNotBlank()) {
            canvas.drawText(org.address, 40f, y, bodyPaint)
        }
        val noText = "No. ${bill.billNumber}"
        canvas.drawText(noText, 555f - bodyPaint.measureText(noText), y, bodyPaint)

        y += 13f
        val vatLabel = if (org.isVatRegistered) "VAT No: ${org.panVatNumber}" else "PAN No: ${org.panVatNumber}"
        canvas.drawText(vatLabel, 40f, y, bodyPaint)
        if (org.phone.isNotBlank()) {
            y += 13f
            canvas.drawText("Phone: ${org.phone}", 40f, y, bodyPaint)
        }

        y += 18f
        if (reprintLabel.isNotBlank()) {
            val reprintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFC81E32.toInt()
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val w = reprintPaint.measureText(reprintLabel)
            canvas.drawText(reprintLabel, (595f - w) / 2f, y, reprintPaint)
            y += 14f
        }

        val boxPaint = Paint().apply {
            color = 0xFFF1F5F9.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawRect(40f, y, 555f, y + 66f, boxPaint)

        canvas.drawText("BILL TO", 50f, y + 14f, smallPaint)
        canvas.drawText(bill.buyerNameSnapshot, 50f, y + 28f, boldPaint)
        if (bill.buyerPanSnapshot.isNotBlank()) {
            canvas.drawText("PAN/VAT: ${bill.buyerPanSnapshot}", 50f, y + 42f, bodyPaint)
        }
        if (bill.buyerAddressSnapshot.isNotBlank()) {
            canvas.drawText(bill.buyerAddressSnapshot, 50f, y + 55f, bodyPaint)
        }

        canvas.drawText("INVOICE DETAILS", 330f, y + 14f, smallPaint)
        canvas.drawText("Date (BS): ${bill.bsDate}", 330f, y + 28f, bodyPaint)
        canvas.drawText("Date (AD): ${bill.adDate}", 330f, y + 40f, bodyPaint)
        canvas.drawText("Fiscal year: ${bill.fiscalYear} | Payment: ${bill.paymentMethod}", 330f, y + 52f, bodyPaint)

        y += 82f
        val headerBg = Paint().apply { color = mainColor }
        canvas.drawRect(40f, y, 555f, y + 22f, headerBg)
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("#", 46f, y + 14f, whiteBold)
        canvas.drawText("Description", 68f, y + 14f, whiteBold)
        canvas.drawText("Qty", 290f, y + 14f, whiteBold)
        canvas.drawText("Unit", 325f, y + 14f, whiteBold)
        canvas.drawText("Rate", 365f, y + 14f, whiteBold)
        canvas.drawText("Taxable", 425f, y + 14f, whiteBold)
        canvas.drawText("VAT", 480f, y + 14f, whiteBold)
        canvas.drawText("Total", 522f, y + 14f, whiteBold)

        y += 22f
        val lineBorder = Paint().apply {
            color = 0xFFE2E8F0.toInt()
            strokeWidth = 0.8f
        }
        billWithLines.lines.forEachIndexed { idx, line ->
            y += 18f
            canvas.drawText("${idx + 1}", 46f, y, bodyPaint)
            canvas.drawText(line.description.take(36), 68f, y, bodyPaint)
            canvas.drawText(Formatters.number(line.qty).removeSuffix(".00"), 290f, y, bodyPaint)
            canvas.drawText(line.unit, 325f, y, bodyPaint)
            canvas.drawText(Formatters.number(line.rate), 365f, y, bodyPaint)
            canvas.drawText(Formatters.number(line.taxableAmount), 425f, y, bodyPaint)
            canvas.drawText(Formatters.number(line.vatAmount), 480f, y, bodyPaint)
            canvas.drawText(Formatters.number(line.lineTotal), 515f, y, bodyPaint)
            canvas.drawLine(40f, y + 5f, 555f, y + 5f, lineBorder)
        }

        y += 24f
        // QR Code on left
        val qrMatrix = QrCodeGenerator.encode("${org.panVatNumber}|${bill.billNumber}|${bill.bsDate}|${bill.grandTotal}")
        val qrSize = 72f
        val cell = qrSize / qrMatrix.size
        val darkPaint = Paint().apply { color = Color.BLACK }
        for (r in qrMatrix.indices) {
            for (c in qrMatrix[r].indices) {
                if (qrMatrix[r][c]) {
                    canvas.drawRect(
                        40f + c * cell,
                        y + r * cell,
                        40f + (c + 1) * cell,
                        y + (r + 1) * cell,
                        darkPaint
                    )
                }
            }
        }

        // Totals on right
        var ty = y + 10f
        fun drawTotalRow(label: String, valStr: String, bold: Boolean = false) {
            val p = if (bold) boldPaint else bodyPaint
            canvas.drawText(label, 330f, ty, p)
            canvas.drawText(valStr, 555f - p.measureText(valStr), ty, p)
            ty += 16f
        }
        drawTotalRow("Subtotal", Formatters.number(bill.subtotal))
        drawTotalRow("Discount", Formatters.number(bill.discountTotal))
        drawTotalRow("Taxable amount", Formatters.number(bill.taxableAmount))
        if (bill.vatAmount > 0.0 || org.isVatRegistered) {
            drawTotalRow("VAT (13%)", Formatters.number(bill.vatAmount))
        }
        canvas.drawRect(325f, ty - 10f, 555f, ty + 10f, headerBg)
        canvas.drawText("Total (NPR)", 332f, ty + 3f, whiteBold)
        val totStr = Formatters.number(bill.grandTotal)
        canvas.drawText(totStr, 548f - whiteBold.measureText(totStr), ty + 3f, whiteBold)

        y = maxOf(y + qrSize + 18f, ty + 24f)
        canvas.drawText("In words: ${Formatters.amountInWords(bill.grandTotal)}", 40f, y, bodyPaint)
        y += 18f
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        canvas.drawText("Issued by: ${bill.issuedBy}   Printed: $stamp   ${org.footerNote}", 40f, y, smallPaint)
    }

    private fun drawReportTablePage(
        canvas: Canvas,
        title: String,
        subtitle: String,
        headers: List<String>,
        rows: List<List<String>>
    ) {
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0F1D3D.toInt()
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 9.5f
        }
        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.5f
        }
        val headerBg = Paint().apply { color = 0xFF154596.toInt() }
        val linePaint = Paint().apply { color = 0xFFE2E8F0.toInt() }

        var y = 38f
        canvas.drawText(title, 32f, y, titlePaint)
        y += 16f
        canvas.drawText(subtitle, 32f, y, subPaint)
        y += 18f

        val colCount = headers.size.coerceAtLeast(1)
        val tableWidth = 778f
        val colWidth = tableWidth / colCount

        canvas.drawRect(32f, y, 32f + tableWidth, y + 20f, headerBg)
        headers.forEachIndexed { i, h ->
            canvas.drawText(h.take(16), 36f + i * colWidth, y + 13f, hdrPaint)
        }
        y += 22f

        for (row in rows.take(26)) {
            y += 16f
            row.forEachIndexed { i, cell ->
                if (i < colCount) {
                    canvas.drawText(cell.take(18), 36f + i * colWidth, y, cellPaint)
                }
            }
            canvas.drawLine(32f, y + 4f, 32f + tableWidth, y + 4f, linePaint)
        }
    }
}
