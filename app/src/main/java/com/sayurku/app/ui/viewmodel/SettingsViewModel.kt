package com.sayurku.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sayurku.app.data.repository.SettingsRepository
import com.sayurku.app.domain.model.ReceiptPaperSize
import com.sayurku.app.domain.model.StoreSettingsBackup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsEditorUiState(
    val initialized: Boolean = false,
    val storeName: String = "SAYURKU",
    val tagline: String = "TOKO SAYUR SEGAR",
    val address: String = "",
    val whatsapp: String = "",
    val logoUri: String? = null,
    val currencyCode: String = "IDR",
    val dateFormatPattern: String = "dd/MM/yyyy HH:mm",
    val receiptPaperSize: ReceiptPaperSize = ReceiptPaperSize.FULL_HD,
    val receiptImageQuality: Int = 95,
    val darkThemeEnabled: Boolean? = null,
    val autoBackupEnabled: Boolean = false,
    val thankYouMessage: String = "Terima kasih telah berbelanja!",
    val feedbackMessage: String? = null
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val persistedSettings: StateFlow<StoreSettingsBackup> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StoreSettingsBackup()
        )

    private val _editorState = MutableStateFlow(SettingsEditorUiState())
    val editorState: StateFlow<SettingsEditorUiState> = _editorState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { saved ->
                _editorState.update { current ->
                    current.copy(
                        initialized = true,
                        storeName = saved.storeName,
                        tagline = saved.tagline,
                        address = saved.address,
                        whatsapp = saved.whatsapp,
                        logoUri = saved.logoUri,
                        currencyCode = saved.currencyCode,
                        dateFormatPattern = saved.dateFormatPattern,
                        receiptPaperSize = saved.receiptPaperSize,
                        receiptImageQuality = saved.receiptImageQuality,
                        darkThemeEnabled = saved.darkThemeEnabled,
                        autoBackupEnabled = saved.autoBackupEnabled,
                        thankYouMessage = saved.thankYouMessage
                    )
                }
            }
        }
    }

    fun updateStoreName(value: String) {
        _editorState.update { it.copy(storeName = value) }
    }

    fun updateTagline(value: String) {
        _editorState.update { it.copy(tagline = value) }
    }

    fun updateAddress(value: String) {
        _editorState.update { it.copy(address = value) }
    }

    fun updateWhatsapp(value: String) {
        _editorState.update { it.copy(whatsapp = value.filter { ch -> ch.isDigit() || ch == '+' }) }
    }

    fun updateLogoUri(uri: String?) {
        _editorState.update { it.copy(logoUri = uri) }
    }

    fun updateThankYouMessage(value: String) {
        _editorState.update { it.copy(thankYouMessage = value) }
    }

    fun updateDateFormatPattern(pattern: String) {
        _editorState.update { it.copy(dateFormatPattern = pattern) }
    }

    fun updatePaperSize(size: ReceiptPaperSize) {
        _editorState.update { it.copy(receiptPaperSize = size) }
    }

    fun updateImageQuality(quality: Int) {
        _editorState.update { it.copy(receiptImageQuality = quality.coerceIn(50, 100)) }
    }

    fun updateThemeSelection(darkEnabled: Boolean?) {
        _editorState.update { it.copy(darkThemeEnabled = darkEnabled) }
    }

    fun clearFeedback() {
        _editorState.update { it.copy(feedbackMessage = null) }
    }

    fun saveAllSettings() {
        val state = _editorState.value
        viewModelScope.launch {
            settingsRepository.updateStoreProfile(
                storeName = state.storeName,
                tagline = state.tagline,
                address = state.address,
                whatsapp = state.whatsapp,
                logoUri = state.logoUri,
                thankYouMessage = state.thankYouMessage
            )
            settingsRepository.updateDisplayAndReceiptSettings(
                currencyCode = state.currencyCode,
                dateFormatPattern = state.dateFormatPattern,
                paperSize = state.receiptPaperSize,
                imageQuality = state.receiptImageQuality,
                darkThemeEnabled = state.darkThemeEnabled
            )
            settingsRepository.setAutoBackupEnabled(state.autoBackupEnabled)
            _editorState.update { it.copy(feedbackMessage = "Pengaturan toko berhasil disimpan.") }
        }
    }

    fun toggleAutoBackup(enabled: Boolean) {
        _editorState.update { it.copy(autoBackupEnabled = enabled) }
        viewModelScope.launch {
            settingsRepository.setAutoBackupEnabled(enabled)
            _editorState.update {
                it.copy(
                    feedbackMessage = if (enabled) {
                        "Backup otomatis harian diaktifkan."
                    } else {
                        "Backup otomatis dinonaktifkan."
                    }
                )
            }
        }
    }

    companion object {
        fun factory(settingsRepository: SettingsRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SettingsViewModel(settingsRepository) as T
                }
            }
    }
}
