package com.sayurku.app.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sayurku.app.data.backup.AutoBackupWorker
import com.sayurku.app.domain.model.ReceiptPaperSize
import com.sayurku.app.domain.model.StoreSettingsBackup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sayurDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sayurku_store_settings"
)

class SettingsRepository(
    private val context: Context
) {
    private object Keys {
        val STORE_NAME = stringPreferencesKey("store_name")
        val TAGLINE = stringPreferencesKey("tagline")
        val ADDRESS = stringPreferencesKey("address")
        val WHATSAPP = stringPreferencesKey("whatsapp")
        val LOGO_URI = stringPreferencesKey("logo_uri")
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val DATE_FORMAT = stringPreferencesKey("date_format")
        val PAPER_SIZE = stringPreferencesKey("receipt_paper_size")
        val IMAGE_QUALITY = intPreferencesKey("receipt_image_quality")
        val THEME_MODE = stringPreferencesKey("theme_mode") // "SYSTEM", "LIGHT", "DARK"
        val AUTO_BACKUP = booleanPreferencesKey("auto_backup_enabled")
        val THANK_YOU = stringPreferencesKey("thank_you_message")
    }

    val settingsFlow: Flow<StoreSettingsBackup> = context.sayurDataStore.data.map { prefs ->
        val paperEnum = runCatching {
            ReceiptPaperSize.valueOf(prefs[Keys.PAPER_SIZE] ?: ReceiptPaperSize.FULL_HD.name)
        }.getOrDefault(ReceiptPaperSize.FULL_HD)

        val darkThemeFlag = when (prefs[Keys.THEME_MODE]) {
            "DARK" -> true
            "LIGHT" -> false
            else -> null
        }

        StoreSettingsBackup(
            storeName = prefs[Keys.STORE_NAME] ?: "SAYURKU",
            tagline = prefs[Keys.TAGLINE] ?: "TOKO SAYUR SEGAR",
            address = prefs[Keys.ADDRESS].orEmpty(),
            whatsapp = prefs[Keys.WHATSAPP].orEmpty(),
            logoUri = prefs[Keys.LOGO_URI]?.takeIf { it.isNotBlank() },
            currencyCode = prefs[Keys.CURRENCY_CODE] ?: "IDR",
            dateFormatPattern = prefs[Keys.DATE_FORMAT] ?: "dd/MM/yyyy HH:mm",
            receiptPaperSize = paperEnum,
            receiptImageQuality = (prefs[Keys.IMAGE_QUALITY] ?: 95).coerceIn(50, 100),
            darkThemeEnabled = darkThemeFlag,
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP] ?: false,
            thankYouMessage = prefs[Keys.THANK_YOU] ?: "Terima kasih telah berbelanja!"
        )
    }

    suspend fun updateStoreProfile(
        storeName: String,
        tagline: String,
        address: String,
        whatsapp: String,
        logoUri: String?,
        thankYouMessage: String
    ) {
        val cleanName = storeName.trim().ifEmpty { "SAYURKU" }
        context.sayurDataStore.edit { prefs ->
            prefs[Keys.STORE_NAME] = cleanName
            prefs[Keys.TAGLINE] = tagline.trim().ifEmpty { "TOKO SAYUR SEGAR" }
            prefs[Keys.ADDRESS] = address.trim()
            prefs[Keys.WHATSAPP] = whatsapp.trim()
            prefs[Keys.LOGO_URI] = logoUri.orEmpty()
            prefs[Keys.THANK_YOU] = thankYouMessage.trim().ifEmpty { "Terima kasih telah berbelanja!" }
        }
    }

    suspend fun updateDisplayAndReceiptSettings(
        currencyCode: String,
        dateFormatPattern: String,
        paperSize: ReceiptPaperSize,
        imageQuality: Int,
        darkThemeEnabled: Boolean?
    ) {
        context.sayurDataStore.edit { prefs ->
            prefs[Keys.CURRENCY_CODE] = currencyCode.ifBlank { "IDR" }
            prefs[Keys.DATE_FORMAT] = dateFormatPattern.ifBlank { "dd/MM/yyyy HH:mm" }
            prefs[Keys.PAPER_SIZE] = paperSize.name
            prefs[Keys.IMAGE_QUALITY] = imageQuality.coerceIn(50, 100)
            prefs[Keys.THEME_MODE] = when (darkThemeEnabled) {
                true -> "DARK"
                false -> "LIGHT"
                null -> "SYSTEM"
            }
        }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.sayurDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP] = enabled
        }
        AutoBackupWorker.scheduleDailyBackup(context, enabled)
    }

    suspend fun applyRestoredSettings(settings: StoreSettingsBackup) {
        context.sayurDataStore.edit { prefs ->
            prefs[Keys.STORE_NAME] = settings.storeName
            prefs[Keys.TAGLINE] = settings.tagline
            prefs[Keys.ADDRESS] = settings.address
            prefs[Keys.WHATSAPP] = settings.whatsapp
            prefs[Keys.LOGO_URI] = settings.logoUri.orEmpty()
            prefs[Keys.CURRENCY_CODE] = settings.currencyCode
            prefs[Keys.DATE_FORMAT] = settings.dateFormatPattern
            prefs[Keys.PAPER_SIZE] = settings.receiptPaperSize.name
            prefs[Keys.IMAGE_QUALITY] = settings.receiptImageQuality.coerceIn(50, 100)
            prefs[Keys.THEME_MODE] = when (settings.darkThemeEnabled) {
                true -> "DARK"
                false -> "LIGHT"
                null -> "SYSTEM"
            }
            prefs[Keys.AUTO_BACKUP] = settings.autoBackupEnabled
            prefs[Keys.THANK_YOU] = settings.thankYouMessage
        }
        AutoBackupWorker.scheduleDailyBackup(context, settings.autoBackupEnabled)
    }
}
