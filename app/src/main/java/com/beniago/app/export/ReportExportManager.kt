package com.beniago.app.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.beniago.app.data.db.BusinessProfileEntity
import com.beniago.app.data.db.TransactionStatus
import com.beniago.app.data.db.TransactionType
import com.beniago.app.data.db.TransactionWithDetails
import com.beniago.app.domain.calculator.FinancialCalculator
import com.beniago.app.domain.calculator.FinancialSummary
import com.beniago.app.ui.components.DateUtil
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.File
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets

object ReportExportManager {

    private fun configureAndroidStax() {
        System.setProperty("javax.xml.stream.XMLInputFactory", "com.fasterxml.aalto.stax.InputFactoryImpl")
        System.setProperty("javax.xml.stream.XMLOutputFactory", "com.fasterxml.aalto.stax.OutputFactoryImpl")
        System.setProperty("javax.xml.stream.XMLEventFactory", "com.fasterxml.aalto.stax.EventFactoryImpl")
    }

    /**
     * Ekspor Laporan ke Excel (.xlsx) dengan angka numerik murni agar dapat dihitung ulang.
     */
    fun exportToExcel(
        context: Context,
        uri: Uri,
        profile: BusinessProfileEntity,
        periodLabel: String,
        dateFormat: String,
        summary: FinancialSummary,
        transactions: List<TransactionWithDetails>
    ) {
        configureAndroidStax()
        val workbook = XSSFWorkbook()
        val boldFont = workbook.createFont().apply { bold = true }
        val headerStyle = workbook.createCellStyle().apply { setFont(boldFont) }

        // Sheet 1: Ringkasan Keuangan
        val summarySheet = workbook.createSheet("Ringkasan Laporan")
        val metaRows = listOf(
            "Aplikasi" to "Beniago",
            "Nama Usaha" to profile.businessName,
            "Nama Pemilik" to profile.ownerName.ifBlank { "-" },
            "Jenis Usaha" to profile.businessType,
            "Periode Laporan" to periodLabel,
            "Mata Uang" to profile.currency
        )
        metaRows.forEachIndexed { idx, (label, value) ->
            val row = summarySheet.createRow(idx)
            row.createCell(0).apply {
                setCellValue(label)
                cellStyle = headerStyle
            }
            row.createCell(1).setCellValue(value)
        }

        val metricStartRow = metaRows.size + 2
        val metricHeader = summarySheet.createRow(metricStartRow)
        metricHeader.createCell(0).apply { setCellValue("Komponen Keuangan"); cellStyle = headerStyle }
        metricHeader.createCell(1).apply { setCellValue("Nominal (${profile.currency})"); cellStyle = headerStyle }

        val metrics = listOf(
            "Total Saldo Kas Akhir" to summary.totalCashBalance,
            "Pendapatan Penjualan" to summary.salesRevenue,
            "Pendapatan Lain-lain" to summary.otherIncome,
            "Harga Pokok Penjualan (HPP)" to summary.totalHpp,
            "Laba Kotor" to summary.grossProfit,
            "Biaya Operasional" to summary.operatingExpense,
            "Laba Bersih" to summary.netProfit,
            "Total Kas Masuk" to summary.totalCashIn,
            "Total Kas Keluar" to summary.totalCashOut,
            "Pembelian Stok" to summary.stockPurchases,
            "Tambahan Modal Pemilik" to summary.ownerCapitalIn,
            "Pengambilan Pemilik (Prive)" to summary.ownerDrawingsOut,
            "Nilai Persediaan Stok" to summary.totalInventoryValue,
            "Sisa Piutang Pelanggan" to summary.totalReceivablesRemaining,
            "Sisa Utang Usaha" to summary.totalPayablesRemaining
        )

        metrics.forEachIndexed { idx, (name, amount) ->
            val row = summarySheet.createRow(metricStartRow + 1 + idx)
            row.createCell(0).setCellValue(name)
            row.createCell(1).setCellValue(amount.toDouble())
        }
        summarySheet.setColumnWidth(0, 34 * 256)
        summarySheet.setColumnWidth(1, 22 * 256)

        // Sheet 2: Rincian Transaksi
        val txSheet = workbook.createSheet("Rincian Transaksi")
        val headers = listOf(
            "No. Transaksi",
            "Tanggal & Jam",
            "Jenis Transaksi",
            "Kategori",
            "Pihak Terkait",
            "Rincian Item",
            "Subtotal",
            "Diskon",
            "Pajak",
            "Total Transaksi",
            "HPP",
            "Status",
            "Catatan"
        )
        val headerRow = txSheet.createRow(0)
        headers.forEachIndexed { col, title ->
            headerRow.createCell(col).apply {
                setCellValue(title)
                cellStyle = headerStyle
            }
            txSheet.setColumnWidth(col, 20 * 256)
        }

        val activeTx = transactions.filter { it.transaction.deletedAt == null }
        activeTx.forEachIndexed { index, detail ->
            val tx = detail.transaction
            val row = txSheet.createRow(index + 1)
            val itemSummary = detail.items.joinToString("; ") { "${it.itemNameSnapshot} (${it.quantity}${it.unit})" }

            row.createCell(0).setCellValue(tx.transactionNumber)
            row.createCell(1).setCellValue(DateUtil.formatDateTime(tx.transactionDate, dateFormat))
            row.createCell(2).setCellValue(TransactionType.fromName(tx.transactionType).label)
            row.createCell(3).setCellValue(detail.category?.name ?: "-")
            row.createCell(4).setCellValue(detail.party?.name ?: "-")
            row.createCell(5).setCellValue(itemSummary.ifBlank { "-" })
            row.createCell(6).setCellValue(tx.subtotal.toDouble())
            row.createCell(7).setCellValue(tx.discountTotal.toDouble())
            row.createCell(8).setCellValue(tx.taxTotal.toDouble())
            row.createCell(9).setCellValue(tx.grandTotal.toDouble())
            row.createCell(10).setCellValue(tx.totalHpp.toDouble())
            row.createCell(11).setCellValue(if (tx.status == TransactionStatus.VOIDED.name) "Dibatalkan" else "Selesai")
            row.createCell(12).setCellValue(tx.notes)
        }

        context.contentResolver.openOutputStream(uri)?.use { out ->
            workbook.write(out)
        }
        workbook.close()
    }

    /**
     * Ekspor Laporan ke PDF (A4) lengkap dengan logo usaha, identitas pemilik, ringkasan, dan tabel transaksi.
     */
    fun exportToPdf(
        context: Context,
        uri: Uri,
        profile: BusinessProfileEntity,
        periodLabel: String,
        dateFormat: String,
        summary: FinancialSummary,
        transactions: List<TransactionWithDetails>
    ) {
        val pdfDocument = PdfDocument()
        val pageWidth = 595 // A4 width in points (72 dpi)
        val pageHeight = 842 // A4 height in points
        val margin = 36f

        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 10f
        }
        val sectionPaint = Paint().apply {
            color = Color.rgb(15, 118, 110)
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            color = Color.BLACK
            textSize = 9.5f
        }
        val boldBodyPaint = Paint().apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        var pageNumber = 1
        var page = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas: Canvas = page.canvas
        var y = margin

        // Header Logo & Identitas Usaha
        var textStartX = margin
        if (!profile.logoPath.isNullOrBlank() && File(profile.logoPath).exists()) {
            val rawBmp = BitmapFactory.decodeFile(profile.logoPath)
            if (rawBmp != null) {
                val scaled = Bitmap.createScaledBitmap(rawBmp, 46, 46, true)
                canvas.drawBitmap(scaled, margin, y, null)
                textStartX = margin + 56f
            }
        }

        canvas.drawText(profile.businessName, textStartX, y + 15f, titlePaint)
        val ownerInfo = if (profile.ownerName.isNotBlank()) "Pemilik: ${profile.ownerName} •${profile.businessType}" else profile.businessType
        canvas.drawText(ownerInfo, textStartX, y + 30f, subtitlePaint)
        canvas.drawText("Periode Laporan: $periodLabel", textStartX, y + 43f, subtitlePaint)

        y += 60f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 18f

        // Ringkasan Keuangan
        canvas.drawText("RINGKASAN KEUANGAN", margin, y, sectionPaint)
        y += 16f

        val cur = profile.currency
        val summaryPairs = listOf(
            "Total Saldo Kas Akhir" to FinancialCalculator.formatRupiah(summary.totalCashBalance, cur),
            "Pendapatan Penjualan" to FinancialCalculator.formatRupiah(summary.salesRevenue, cur),
            "Harga Pokok Penjualan (HPP)" to FinancialCalculator.formatRupiah(summary.totalHpp, cur),
            "Laba Kotor" to FinancialCalculator.formatRupiah(summary.grossProfit, cur),
            "Biaya Operasional" to FinancialCalculator.formatRupiah(summary.operatingExpense, cur),
            "Laba Bersih" to FinancialCalculator.formatRupiah(summary.netProfit, cur),
            "Total Kas Masuk / Keluar" to "${FinancialCalculator.formatRupiah(summary.totalCashIn, cur)} /${FinancialCalculator.formatRupiah(summary.totalCashOut, cur)}",
            "Nilai Persediaan Stok" to FinancialCalculator.formatRupiah(summary.totalInventoryValue, cur),
            "Sisa Piutang / Utang" to "${FinancialCalculator.formatRupiah(summary.totalReceivablesRemaining, cur)} /${FinancialCalculator.formatRupiah(summary.totalPayablesRemaining, cur)}"
        )

        for ((label, value) in summaryPairs) {
            canvas.drawText(label, margin, y, bodyPaint)
            canvas.drawText(value, pageWidth - margin - boldBodyPaint.measureText(value), y, boldBodyPaint)
            y += 14f
        }

        y += 10f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 18f

        // Header Tabel Transaksi
        canvas.drawText("DAFTAR TRANSAKSI", margin, y, sectionPaint)
        y += 16f

        fun drawTableHeader(targetCanvas: Canvas, startY: Float): Float {
            targetCanvas.drawText("Tanggal", margin, startY, boldBodyPaint)
            targetCanvas.drawText("No. Transaksi", margin + 88f, startY, boldBodyPaint)
            targetCanvas.drawText("Jenis & Keterangan", margin + 185f, startY, boldBodyPaint)
            val totalLabel = "Total"
            targetCanvas.drawText(totalLabel, pageWidth - margin - boldBodyPaint.measureText(totalLabel), startY, boldBodyPaint)
            targetCanvas.drawLine(margin, startY + 4f, pageWidth - margin, startY + 4f, linePaint)
            return startY + 16f
        }

        y = drawTableHeader(canvas, y)

        val validTransactions = transactions.filter { it.transaction.deletedAt == null }
        var sumTotal = 0L

        for (detail in validTransactions) {
            if (y > pageHeight - 60f) {
                pdfDocument.finishPage(page)
                pageNumber++
                page = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = drawTableHeader(canvas, margin + 12f)
            }

            val tx = detail.transaction
            val typeLabel = TransactionType.fromName(tx.transactionType).label
            val desc = detail.category?.name ?: detail.items.firstOrNull()?.itemNameSnapshot ?: tx.notes.ifBlank { "-" }
            val combinedDesc = "$typeLabel:$desc".take(34)
            val amountStr = FinancialCalculator.formatRupiah(tx.grandTotal, cur)

            if (tx.status == TransactionStatus.COMPLETED.name) {
                sumTotal += tx.grandTotal
            }

            canvas.drawText(DateUtil.formatDate(tx.transactionDate, dateFormat), margin, y, bodyPaint)
            canvas.drawText(tx.transactionNumber, margin + 88f, y, bodyPaint)
            canvas.drawText(combinedDesc, margin + 185f, y, bodyPaint)
            canvas.drawText(amountStr, pageWidth - margin - bodyPaint.measureText(amountStr), y, bodyPaint)
            y += 14f
        }

        y += 6f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 15f
        val grandTotalText = "Total Nilai Transaksi Tercatat (${validTransactions.size} transaksi):${FinancialCalculator.formatRupiah(sumTotal, cur)}"
        canvas.drawText(grandTotalText, margin, y, boldBodyPaint)

        pdfDocument.finishPage(page)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            pdfDocument.writeTo(out)
        }
        pdfDocument.close()
    }

    /**
     * Ekspor Laporan ke CSV UTF-8 dengan Byte Order Mark (BOM) agar langsung terbaca rapi di spreadsheet.
     */
    fun exportToCsv(
        context: Context,
        uri: Uri,
        profile: BusinessProfileEntity,
        periodLabel: String,
        dateFormat: String,
        transactions: List<TransactionWithDetails>
    ) {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            // Tulis UTF-8 BOM
            out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
            OutputStreamWriter(out, StandardCharsets.UTF_8).use { writer ->
                writer.appendLine("Usaha,${escapeCsv(profile.businessName)}")
                writer.appendLine("Pemilik,${escapeCsv(profile.ownerName)}")
                writer.appendLine("Periode,${escapeCsv(periodLabel)}")
                writer.appendLine()
                writer.appendLine("No_Transaksi,Tanggal_Jam,Jenis,Kategori,Pihak_Terkait,Rincian_Item,Subtotal,Diskon,Pajak,Total,HPP,Status,Catatan")

                val validTx = transactions.filter { it.transaction.deletedAt == null }
                for (detail in validTx) {
                    val tx = detail.transaction
                    val itemText = detail.items.joinToString("; ") { "${it.itemNameSnapshot} (${it.quantity}${it.unit})" }
                    val row = listOf(
                        tx.transactionNumber,
                        DateUtil.formatDateTime(tx.transactionDate, dateFormat),
                        TransactionType.fromName(tx.transactionType).label,
                        detail.category?.name ?: "",
                        detail.party?.name ?: "",
                        itemText,
                        tx.subtotal.toString(),
                        tx.discountTotal.toString(),
                        tx.taxTotal.toString(),
                        tx.grandTotal.toString(),
                        tx.totalHpp.toString(),
                        tx.status,
                        tx.notes
                    ).joinToString(",") { escapeCsv(it) }
                    writer.appendLine(row)
                }
            }
        }
    }

    private fun escapeCsv(raw: String): String {
        val clean = raw.replace("\n", " ").replace("\r", " ")
        return if (clean.contains(",") || clean.contains("\"")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }
}
