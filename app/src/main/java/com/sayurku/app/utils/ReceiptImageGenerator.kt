package com.sayurku.app.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.sayurku.app.domain.model.ReceiptData
import com.sayurku.app.domain.model.ReceiptImageFormat
import com.sayurku.app.domain.model.ReceiptPaperSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class ReceiptImageGenerator(
    private val context: Context
) {
    suspend fun generateBitmap(
        receipt: ReceiptData,
        paperSize: ReceiptPaperSize = ReceiptPaperSize.FULL_HD,
        formatRupiah: (Long) -> String
    ): Bitmap = withContext(Dispatchers.Default) {
        val width = paperSize.widthPx.coerceAtLeast(576)
        val scale = width / 720f
        val margin = (36f * scale).toInt()
        val contentWidth = (width - margin * 2).coerceAtLeast(240)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#143D20")
            textSize = 34f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2E5E3B")
            textSize = 20f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#181D19")
            textSize = 21f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4D574F")
            textSize = 18f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val boldBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#181D19")
            textSize = 22f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val totalPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F7A3B")
            textSize = 28f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B8C4BA")
            style = Paint.Style.STROKE
            strokeWidth = 2f * scale
            pathEffect = DashPathEffect(floatArrayOf(10f * scale, 8f * scale), 0f)
        }

        val logoBitmap = loadLogoBitmap(receipt.storeProfile.logoUri, (84f * scale).toInt())

        // Hitung tinggi total secara dinamis agar tidak pernah terpotong
        var estimatedHeight = (margin * 2) + (280f * scale).toInt()
        if (logoBitmap != null) {
            estimatedHeight += logoBitmap.height + (16f * scale).toInt()
        }
        if (receipt.storeProfile.address.isNotBlank()) {
            estimatedHeight += measureStaticLayout(receipt.storeProfile.address, mutedPaint, contentWidth).height + (8f * scale).toInt()
        }
        if (receipt.storeProfile.whatsapp.isNotBlank()) {
            estimatedHeight += (30f * scale).toInt()
        }
        receipt.items.forEach { item ->
            val nameLayout = measureStaticLayout(item.name, boldBodyPaint, (contentWidth * 0.62f).toInt())
            val qtyLayout = measureStaticLayout("${item.quantityText} @ ${item.priceText}", mutedPaint, (contentWidth * 0.62f).toInt())
            estimatedHeight += nameLayout.height + qtyLayout.height + (18f * scale).toInt()
        }
        if (receipt.notes.isNotBlank()) {
            estimatedHeight += measureStaticLayout("Catatan: ${receipt.notes}", mutedPaint, contentWidth).height + (16f * scale).toInt()
        }
        estimatedHeight += (340f * scale).toInt()

        val bitmap = Bitmap.createBitmap(width, estimatedHeight.coerceAtLeast(600), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        // Bingkai tipis profesional
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DCE5DE")
            style = Paint.Style.STROKE
            strokeWidth = 2f * scale
        }
        canvas.drawRoundRect(
            RectF(margin * 0.45f, margin * 0.45f, width - margin * 0.45f, estimatedHeight - margin * 0.45f),
            18f * scale,
            18f * scale,
            borderPaint
        )

        var y = margin.toFloat()

        if (logoBitmap != null) {
            val left = (width - logoBitmap.width) / 2f
            canvas.drawBitmap(logoBitmap, left, y, null)
            y += logoBitmap.height + (12f * scale)
        }

        val storeTitleLayout = measureStaticLayout(
            receipt.storeProfile.storeName.uppercase(),
            titlePaint,
            contentWidth,
            Layout.Alignment.ALIGN_CENTER
        )
        canvas.save()
        canvas.translate(margin.toFloat(), y)
        storeTitleLayout.draw(canvas)
        canvas.restore()
        y += storeTitleLayout.height + (4f * scale)

        if (receipt.storeProfile.tagline.isNotBlank()) {
            val taglineLayout = measureStaticLayout(
                receipt.storeProfile.tagline.uppercase(),
                subtitlePaint,
                contentWidth,
                Layout.Alignment.ALIGN_CENTER
            )
            canvas.save()
            canvas.translate(margin.toFloat(), y)
            taglineLayout.draw(canvas)
            canvas.restore()
            y += taglineLayout.height + (6f * scale)
        }

        if (receipt.storeProfile.address.isNotBlank()) {
            val addrLayout = measureStaticLayout(
                receipt.storeProfile.address,
                mutedPaint,
                contentWidth,
                Layout.Alignment.ALIGN_CENTER
            )
            canvas.save()
            canvas.translate(margin.toFloat(), y)
            addrLayout.draw(canvas)
            canvas.restore()
            y += addrLayout.height + (4f * scale)
        }

        if (receipt.storeProfile.whatsapp.isNotBlank()) {
            val waLayout = measureStaticLayout(
                "WA: ${receipt.storeProfile.whatsapp}",
                mutedPaint,
                contentWidth,
                Layout.Alignment.ALIGN_CENTER
            )
            canvas.save()
            canvas.translate(margin.toFloat(), y)
            waLayout.draw(canvas)
            canvas.restore()
            y += waLayout.height + (6f * scale)
        }

        y += (10f * scale)
        canvas.drawLine(margin.toFloat(), y, (width - margin).toFloat(), y, dividerPaint)
        y += (16f * scale)

        // Info Transaksi & Pelanggan
        drawTwoColumnRow(
            canvas = canvas,
            leftText = "No: ${receipt.orderNumber}",
            rightText = receipt.dateText,
            leftPaint = boldBodyPaint,
            rightPaint = bodyPaint,
            margin = margin.toFloat(),
            contentWidth = contentWidth.toFloat(),
            y = y
        )
        y += (30f * scale)

        drawTwoColumnRow(
            canvas = canvas,
            leftText = "Pelanggan: ${receipt.customerName}",
            rightText = receipt.orderStatusLabel,
            leftPaint = bodyPaint,
            rightPaint = mutedPaint,
            margin = margin.toFloat(),
            contentWidth = contentWidth.toFloat(),
            y = y
        )
        y += (34f * scale)

        canvas.drawLine(margin.toFloat(), y, (width - margin).toFloat(), y, dividerPaint)
        y += (16f * scale)

        // Header Kolom Barang
        drawTwoColumnRow(
            canvas = canvas,
            leftText = "Barang",
            rightText = "Total",
            leftPaint = boldBodyPaint,
            rightPaint = boldBodyPaint,
            margin = margin.toFloat(),
            contentWidth = contentWidth.toFloat(),
            y = y
        )
        y += (30f * scale)

        // Daftar Barang
        val leftColWidth = (contentWidth * 0.64f).toInt()
        receipt.items.forEach { line ->
            val nameLayout = measureStaticLayout(line.name, boldBodyPaint, leftColWidth)
            canvas.save()
            canvas.translate(margin.toFloat(), y)
            nameLayout.draw(canvas)
            canvas.restore()

            val subPaintRight = TextPaint(boldBodyPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(line.subtotalText, (width - margin).toFloat(), y + (22f * scale), subPaintRight)
            y += nameLayout.height + (2f * scale)

            val detailLayout = measureStaticLayout("${line.quantityText} • ${line.priceText}", mutedPaint, leftColWidth)
            canvas.save()
            canvas.translate(margin.toFloat(), y)
            detailLayout.draw(canvas)
            canvas.restore()
            y += detailLayout.height + (14f * scale)
        }

        canvas.drawLine(margin.toFloat(), y, (width - margin).toFloat(), y, dividerPaint)
        y += (16f * scale)

        // Ringkasan Pembayaran
        drawTwoColumnRow(
            canvas = canvas,
            leftText = "Subtotal",
            rightText = formatRupiah(receipt.subtotal),
            leftPaint = bodyPaint,
            rightPaint = bodyPaint,
            margin = margin.toFloat(),
            contentWidth = contentWidth.toFloat(),
            y = y
        )
        y += (28f * scale)

        drawTwoColumnRow(
            canvas = canvas,
            leftText = "Diskon",
            rightText = "- ${formatRupiah(receipt.discountAmount)}",
            leftPaint = bodyPaint,
            rightPaint = bodyPaint,
            margin = margin.toFloat(),
            contentWidth = contentWidth.toFloat(),
            y = y
        )
        y += (34f * scale)

        drawTwoColumnRow(
            canvas = canvas,
            leftText = "TOTAL",
            rightText = formatRupiah(receipt.totalAmount),
            leftPaint = totalPaint,
            rightPaint = totalPaint,
            margin = margin.toFloat(),
            contentWidth = contentWidth.toFloat(),
            y = y
        )
        y += (40f * scale)

        drawTwoColumnRow(
            canvas = canvas,
            leftText = "Bayar (${receipt.paymentStatusLabel})",
            rightText = formatRupiah(receipt.paidAmount),
            leftPaint = bodyPaint,
            rightPaint = bodyPaint,
            margin = margin.toFloat(),
            contentWidth = contentWidth.toFloat(),
            y = y
        )
        y += (28f * scale)

        drawTwoColumnRow(
            canvas = canvas,
            leftText = "Sisa Tagihan",
            rightText = formatRupiah(receipt.remainingAmount),
            leftPaint = boldBodyPaint,
            rightPaint = boldBodyPaint,
            margin = margin.toFloat(),
            contentWidth = contentWidth.toFloat(),
            y = y
        )
        y += (34f * scale)

        if (receipt.notes.isNotBlank()) {
            val notesLayout = measureStaticLayout("Catatan: ${receipt.notes}", mutedPaint, contentWidth)
            canvas.save()
            canvas.translate(margin.toFloat(), y)
            notesLayout.draw(canvas)
            canvas.restore()
            y += notesLayout.height + (12f * scale)
        }

        canvas.drawLine(margin.toFloat(), y, (width - margin).toFloat(), y, dividerPaint)
        y += (20f * scale)

        val thanksLayout = measureStaticLayout(
            receipt.storeProfile.thankYouMessage,
            boldBodyPaint,
            contentWidth,
            Layout.Alignment.ALIGN_CENTER
        )
        canvas.save()
        canvas.translate(margin.toFloat(), y)
        thanksLayout.draw(canvas)
        canvas.restore()
        y += thanksLayout.height + margin.toFloat()

        val finalHeight = y.toInt().coerceAtLeast(400)
        return@withContext if (finalHeight < bitmap.height) {
            Bitmap.createBitmap(bitmap, 0, 0, width, finalHeight)
        } else {
            bitmap
        }
    }

    suspend fun saveReceiptImage(
        receipt: ReceiptData,
        format: ReceiptImageFormat,
        paperSize: ReceiptPaperSize = ReceiptPaperSize.FULL_HD,
        quality: Int = 95,
        formatRupiah: (Long) -> String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = generateBitmap(receipt, paperSize, formatRupiah)
            val receiptsDir = File(context.cacheDir, "receipts").apply {
                if (!exists()) mkdirs()
            }
            val safeNumber = receipt.orderNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(receiptsDir, "Struk_${safeNumber}.${format.extension}")

            FileOutputStream(file).use { out ->
                val compressFormat = when (format) {
                    ReceiptImageFormat.PNG -> Bitmap.CompressFormat.PNG
                    ReceiptImageFormat.JPG -> Bitmap.CompressFormat.JPEG
                }
                val ok = bitmap.compress(compressFormat, quality.coerceIn(50, 100), out)
                out.flush()
                if (!ok) {
                    throw IllegalStateException("Gagal mengompres gambar struk ${format.label}.")
                }
            }
            file
        }
    }

    private fun drawTwoColumnRow(
        canvas: Canvas,
        leftText: String,
        rightText: String,
        leftPaint: TextPaint,
        rightPaint: TextPaint,
        margin: Float,
        contentWidth: Float,
        y: Float
    ) {
        val leftMaxWidth = (contentWidth * 0.62f).toInt()
        val leftLayout = measureStaticLayout(leftText, leftPaint, leftMaxWidth)
        canvas.save()
        canvas.translate(margin.toFloat(), y)
        leftLayout.draw(canvas)
        canvas.restore()

        val rightAlignedPaint = TextPaint(rightPaint).apply {
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(rightText, margin + contentWidth, y + (rightPaint.textSize * 0.85f), rightAlignedPaint)
    }

    private fun measureStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): StaticLayout {
        val safeWidth = width.coerceAtLeast(120)
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, safeWidth)
            .setAlignment(alignment)
            .setLineSpacing(0f, 1.15f)
            .setIncludePad(false)
            .build()
    }

    private fun loadLogoBitmap(uriString: String?, maxSize: Int): Bitmap? {
        if (uriString.isNullOrBlank()) return null
        return runCatching {
            val uri = Uri.parse(uriString)
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val decoded = BitmapFactory.decodeStream(stream) ?: return@use null
                val ratio = minOf(
                    maxSize.toFloat() / decoded.width.coerceAtLeast(1),
                    maxSize.toFloat() / decoded.height.coerceAtLeast(1)
                )
                val targetW = (decoded.width * ratio).toInt().coerceAtLeast(1)
                val targetH = (decoded.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
            }
        }.getOrNull()
    }
}
