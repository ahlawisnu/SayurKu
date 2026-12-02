package com.sayurku.app.utils

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.sayurku.app.domain.model.ReceiptImageFormat
import java.io.File
import java.io.FileOutputStream

class ReceiptShareManager(
    private val context: Context
) {
    private val authority: String = "${context.packageName}.fileprovider"

    fun uriForFile(file: File): Uri =
        FileProvider.getUriForFile(context, authority, file)

    fun shareImageGeneral(file: File, mimeType: String, title: String = "Bagikan Struk"): Result<Unit> =
        runCatching {
            val uri = uriForFile(file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }

    fun shareToWhatsApp(
        file: File,
        mimeType: String,
        phoneNumber: String = "",
        captionText: String = ""
    ): Result<Unit> = runCatching {
        val uri = uriForFile(file)
        val normalizedPhone = normalizeIndonesianWhatsappNumber(phoneNumber)

        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            if (captionText.isNotBlank()) {
                putExtra(Intent.EXTRA_TEXT, captionText)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        if (normalizedPhone.isNotEmpty()) {
            baseIntent.putExtra("jid", "$normalizedPhone@s.whatsapp.net")
        }

        val whatsappPackages = listOf("com.whatsapp", "com.whatsapp.w4b")
        val installedPackage = whatsappPackages.firstOrNull { pkg ->
            baseIntent.setPackage(pkg)
            baseIntent.resolveActivity(context.packageManager) != null
        }

        if (installedPackage != null) {
            baseIntent.setPackage(installedPackage)
            baseIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(baseIntent)
        } else {
            // Fallback ke Android Sharesheet jika WhatsApp tidak terpasang
            baseIntent.setPackage(null)
            val chooser = Intent.createChooser(baseIntent, "Kirim Struk via WhatsApp").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun shareViaBluetooth(file: File, mimeType: String): Result<Unit> = runCatching {
        val uri = uriForFile(file)
        val bluetoothIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val resolveInfos = context.packageManager.queryIntentActivities(bluetoothIntent, 0)
        val btComponent = resolveInfos.firstOrNull { info ->
            val pkg = info.activityInfo.packageName.lowercase()
            val cls = info.activityInfo.name.lowercase()
            pkg.contains("bluetooth") || cls.contains("bluetooth")
        }

        if (btComponent != null) {
            bluetoothIntent.setClassName(
                btComponent.activityInfo.packageName,
                btComponent.activityInfo.name
            )
            bluetoothIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(bluetoothIntent)
        } else {
            // Buka Sharesheet umum jika nama paket Bluetooth berbeda pada perangkat
            val chooser = Intent.createChooser(bluetoothIntent, "Bagikan via Bluetooth").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun saveBitmapToGallery(
        bitmap: Bitmap,
        displayName: String,
        format: ReceiptImageFormat
    ): Result<Uri> = runCatching {
        val compressFormat = when (format) {
            ReceiptImageFormat.PNG -> Bitmap.CompressFormat.PNG
            ReceiptImageFormat.JPG -> Bitmap.CompressFormat.JPEG
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "$displayName.${format.extension}")
                put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/SayurKu"
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Gagal membuat entri gambar di galeri.")

            resolver.openOutputStream(uri)?.use { out ->
                if (!bitmap.compress(compressFormat, 95, out)) {
                    throw IllegalStateException("Gagal menulis gambar ke galeri.")
                }
            } ?: throw IllegalStateException("Tidak dapat membuka aliran output galeri.")

            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } else {
            val picturesDir = Environment.getExternalStoragePublicDirectory(
                "${Environment.DIRECTORY_PICTURES}/SayurKu"
            )
            if (!picturesDir.exists()) picturesDir.mkdirs()
            val file = File(picturesDir, "$displayName.${format.extension}")
            FileOutputStream(file).use { out ->
                if (!bitmap.compress(compressFormat, 95, out)) {
                    throw IllegalStateException("Gagal menyimpan gambar ke galeri.")
                }
            }
            Uri.fromFile(file)
        }
    }

    fun printReceiptBitmap(
        bitmap: Bitmap,
        jobName: String
    ): Result<Unit> = runCatching {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: throw IllegalStateException("Layanan cetak tidak tersedia di perangkat ini.")

        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal,
                callback: LayoutResultCallback,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal.isCanceled) {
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
                pages: Array<out PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal,
                callback: WriteResultCallback
            ) {
                if (cancellationSignal.isCanceled) {
                    callback.onWriteCancelled()
                    return
                }
                try {
                    val pdfDocument = android.graphics.pdf.PdfDocument()
                    val pageWidth = bitmap.width
                    val pageHeight = bitmap.height
                    val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(
                        pageWidth,
                        pageHeight,
                        1
                    ).create()
                    val page = pdfDocument.startPage(pageInfo)
                    page.canvas.drawBitmap(bitmap, 0f, 0f, null)
                    pdfDocument.finishPage(page)

                    FileOutputStream(destination.fileDescriptor).use { out ->
                        pdfDocument.writeTo(out)
                    }
                    pdfDocument.close()
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }

        val attributes = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setResolution(PrintAttributes.Resolution("sayurku_dpi", "SayurKu Print", 300, 300))
            .setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME)
            .build()

        try {
            printManager.print(jobName, adapter, attributes)
        } catch (e: ActivityNotFoundException) {
            throw IllegalStateException("Tidak ada aplikasi printer yang terpasang.")
        }
    }

    fun normalizeIndonesianWhatsappNumber(raw: String): String {
        val digits = raw.filter(Char::isDigit)
        if (digits.isEmpty()) return ""
        return when {
            digits.startsWith("62") -> digits
            digits.startsWith("0") -> "62" + digits.drop(1)
            else -> "62$digits"
        }
    }
}
