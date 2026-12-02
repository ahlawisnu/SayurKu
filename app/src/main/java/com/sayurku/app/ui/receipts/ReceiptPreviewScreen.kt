package com.sayurku.app.ui.receipts

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sayurku.app.data.repository.OrderRepository
import com.sayurku.app.domain.model.ReceiptData
import com.sayurku.app.domain.model.ReceiptImageFormat
import com.sayurku.app.domain.model.ReceiptPaperSize
import com.sayurku.app.domain.model.StoreProfileSnapshot
import com.sayurku.app.utils.CurrencyFormatter
import com.sayurku.app.utils.ReceiptImageGenerator
import com.sayurku.app.utils.ReceiptShareManager
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReceiptPreviewScreen(
    orderId: String,
    orderRepository: OrderRepository,
    storeProfile: StoreProfileSnapshot = StoreProfileSnapshot(),
    paperSize: ReceiptPaperSize = ReceiptPaperSize.FULL_HD,
    imageQuality: Int = 95,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val orderWithItems by orderRepository.observeOrderWithItemsById(orderId)
        .collectAsState(initial = null)

    var selectedFormat by remember { mutableStateOf(ReceiptImageFormat.PNG) }
    var isBusy by remember { mutableStateOf(false) }

    val imageGenerator = remember(context) { ReceiptImageGenerator(context) }
    val shareManager = remember(context) { ReceiptShareManager(context) }

    val dateFormatter: (Long) -> String = remember(storeProfile.dateFormatPattern) {
        val sdf = SimpleDateFormat(storeProfile.dateFormatPattern, Locale("id", "ID"))
        val fn: (Long) -> String = { millis -> sdf.format(Date(millis)) }
        fn
    }

    val receiptData: ReceiptData? = remember(orderWithItems, storeProfile, dateFormatter) {
        orderWithItems?.let { owi ->
            ReceiptData.fromOrderWithItems(
                orderWithItems = owi,
                storeProfile = storeProfile,
                formatter = CurrencyFormatter::formatRupiah,
                dateFormatter = dateFormatter
            )
        }
    }

    suspend fun prepareReceiptBitmapAndFile(format: ReceiptImageFormat): Pair<Bitmap, java.io.File>? {
        val data = receiptData ?: return null
        val bitmap = imageGenerator.generateBitmap(
            receipt = data,
            paperSize = paperSize,
            formatRupiah = CurrencyFormatter::formatRupiah
        )
        val fileResult = imageGenerator.saveReceiptImage(
            receipt = data,
            format = format,
            paperSize = paperSize,
            quality = imageQuality,
            formatRupiah = CurrencyFormatter::formatRupiah
        )
        val file = fileResult.getOrThrow()
        return bitmap to file
    }

    LaunchedEffect(orderId) {
        if (orderRepository.getOrderWithItemsById(orderId) == null) {
            snackbarHostState.showSnackbar("Data pesanan tidak ditemukan.")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Struk Digital", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val data = receiptData
            if (data == null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Memuat struk pesanan...")
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Pilih Format Gambar Struk",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReceiptImageFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = selectedFormat == fmt,
                                onClick = { selectedFormat = fmt },
                                label = { Text(fmt.label) }
                            )
                        }
                    }

                    ReceiptPreviewCard(receipt = data)

                    Text(
                        text = "Bagikan & Cetak Struk",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            enabled = !isBusy,
                            onClick = {
                                scope.launch {
                                    isBusy = true
                                    runCatching {
                                        val (_, file) = prepareReceiptBitmapAndFile(selectedFormat)
                                            ?: error("Data struk kosong")
                                        val caption = "Struk ${data.orderNumber} - ${data.storeProfile.storeName} (${CurrencyFormatter.formatRupiah(data.totalAmount)})"
                                        shareManager.shareToWhatsApp(
                                            file = file,
                                            mimeType = selectedFormat.mimeType,
                                            phoneNumber = data.customerWhatsapp,
                                            captionText = caption
                                        ).getOrThrow()
                                    }.onFailure { err ->
                                        snackbarHostState.showSnackbar(err.message ?: "Gagal mengirim ke WhatsApp.")
                                    }
                                    isBusy = false
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("WhatsApp")
                        }

                        OutlinedButton(
                            enabled = !isBusy,
                            onClick = {
                                scope.launch {
                                    isBusy = true
                                    runCatching {
                                        val (_, file) = prepareReceiptBitmapAndFile(selectedFormat)
                                            ?: error("Data struk kosong")
                                        shareManager.shareViaBluetooth(
                                            file = file,
                                            mimeType = selectedFormat.mimeType
                                        ).getOrThrow()
                                    }.onFailure { err ->
                                        snackbarHostState.showSnackbar(err.message ?: "Gagal membagikan via Bluetooth.")
                                    }
                                    isBusy = false
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Bluetooth")
                        }

                        OutlinedButton(
                            enabled = !isBusy,
                            onClick = {
                                scope.launch {
                                    isBusy = true
                                    runCatching {
                                        val (_, file) = prepareReceiptBitmapAndFile(selectedFormat)
                                            ?: error("Data struk kosong")
                                        shareManager.shareImageGeneral(
                                            file = file,
                                            mimeType = selectedFormat.mimeType,
                                            title = "Bagikan Struk ${data.orderNumber}"
                                        ).getOrThrow()
                                    }.onFailure { err ->
                                        snackbarHostState.showSnackbar(err.message ?: "Gagal membuka menu bagikan.")
                                    }
                                    isBusy = false
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Lainnya")
                        }

                        OutlinedButton(
                            enabled = !isBusy,
                            onClick = {
                                scope.launch {
                                    isBusy = true
                                    runCatching {
                                        val (bitmap, _) = prepareReceiptBitmapAndFile(selectedFormat)
                                            ?: error("Data struk kosong")
                                        val baseName = "Struk_${data.orderNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")}"
                                        shareManager.saveBitmapToGallery(
                                            bitmap = bitmap,
                                            displayName = baseName,
                                            format = selectedFormat
                                        ).getOrThrow()
                                        snackbarHostState.showSnackbar("Gambar ${selectedFormat.label} tersimpan ke Galeri.")
                                    }.onFailure { err ->
                                        snackbarHostState.showSnackbar(err.message ?: "Gagal menyimpan ke Galeri.")
                                    }
                                    isBusy = false
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Simpan ${selectedFormat.label}")
                        }

                        OutlinedButton(
                            enabled = !isBusy,
                            onClick = {
                                scope.launch {
                                    isBusy = true
                                    runCatching {
                                        val bitmap = imageGenerator.generateBitmap(
                                            receipt = data,
                                            paperSize = paperSize,
                                            formatRupiah = CurrencyFormatter::formatRupiah
                                        )
                                        shareManager.printReceiptBitmap(
                                            bitmap = bitmap,
                                            jobName = "Struk_${data.orderNumber}"
                                        ).getOrThrow()
                                    }.onFailure { err ->
                                        snackbarHostState.showSnackbar(err.message ?: "Gagal mencetak struk.")
                                    }
                                    isBusy = false
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cetak")
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}
