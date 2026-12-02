package com.sayurku.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import com.sayurku.app.data.backup.BackupRestoreManager
import com.sayurku.app.data.repository.SettingsRepository
import com.sayurku.app.domain.model.BackupFileFormat
import com.sayurku.app.domain.model.BackupValidationResult
import com.sayurku.app.domain.model.StoreSettingsBackup
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreScreen(
    backupRestoreManager: BackupRestoreManager,
    settingsRepository: SettingsRepository,
    currentStoreSettings: StoreSettingsBackup,
    onNavigateBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedFormat by remember { mutableStateOf(BackupFileFormat.ZIP) }
    var isProcessing by remember { mutableStateOf(false) }
    var pendingValidation by remember { mutableStateOf<BackupValidationResult?>(null) }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(selectedFormat.mimeType)
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessing = true
            backupRestoreManager.exportBackupToUri(
                targetUri = uri,
                format = selectedFormat,
                storeSettings = currentStoreSettings
            ).fold(
                onSuccess = {
                    snackbarHostState.showSnackbar("Backup (${selectedFormat.label}) berhasil disimpan.")
                },
                onFailure = { err ->
                    snackbarHostState.showSnackbar(err.message ?: "Gagal menyimpan file backup.")
                }
            )
            isProcessing = false
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessing = true
            val validation = backupRestoreManager.validateBackupUri(uri)
            isProcessing = false
            if (!validation.isValid || validation.payload == null) {
                snackbarHostState.showSnackbar(
                    validation.errorMessage ?: "File backup tidak valid."
                )
            } else {
                pendingValidation = validation
            }
        }
    }

    fun launchBackupFilePicker() {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale("id", "ID")).format(Date())
        createDocumentLauncher.launch("SayurKu_Backup_$stamp.${selectedFormat.extension}")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Backup & Restore Data", fontWeight = FontWeight.Bold) },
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Backup Seluruh Data Toko",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Mencakup seluruh barang, stok & riwayat pergerakan stok, pesanan, riwayat transaksi, dan pengaturan toko.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = "Pilih Format File",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BackupFileFormat.entries.forEach { fmt ->
                                FilterChip(
                                    selected = selectedFormat == fmt,
                                    onClick = { selectedFormat = fmt },
                                    label = { Text(fmt.label) }
                                )
                            }
                        }

                        Button(
                            enabled = !isProcessing,
                            onClick = { launchBackupFilePicker() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isProcessing) "Memproses..." else "Backup Manual Sekarang")
                        }
                    }
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Pulihkan Data (Restore)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "File akan divalidasi terlebih dahulu dan data lama tidak akan dihapus sebelum validasi berhasil.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedButton(
                            enabled = !isProcessing,
                            onClick = {
                                openDocumentLauncher.launch(
                                    arrayOf("application/zip", "application/json", "application/octet-stream", "*/*")
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Pilih File Backup & Restore")
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Pemulihan menggunakan transaksi database atomik & deduplikasi ID otomatis.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    pendingValidation?.let { validation ->
        val payload = validation.payload
        if (payload != null) {
            AlertDialog(
                onDismissRequest = { pendingValidation = null },
                title = { Text("Konfirmasi Restore Data?") },
                text = {
                    Text(
                        "File backup valid (Database v${payload.databaseVersion}).\n" +
                            "Isi backup: ${validation.summaryText}.\n\n" +
                            "Data saat ini akan diganti dengan data dari file backup ini. Lanjutkan?"
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            pendingValidation = null
                            scope.launch {
                                isProcessing = true
                                backupRestoreManager.restoreFromValidatedPayload(
                                    payload = payload,
                                    onRestoreStoreSettings = { restored ->
                                        settingsRepository.applyRestoredSettings(restored)
                                    }
                                ).fold(
                                    onSuccess = {
                                        snackbarHostState.showSnackbar("Seluruh data berhasil dipulihkan.")
                                    },
                                    onFailure = { err ->
                                        snackbarHostState.showSnackbar(err.message ?: "Restore data gagal.")
                                    }
                                )
                                isProcessing = false
                            }
                        }
                    ) {
                        Text("Ya, Pulihkan")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingValidation = null }) {
                        Text("Batal")
                    }
                }
            )
        }
    }
}
