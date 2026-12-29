package com.lieumanh.fintracking.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore by preferencesDataStore("settings")

data class AppSettings(
    val theme: String = "SYSTEM",
    val language: String = "SYSTEM",
    val currencyStyle: String = "SYMBOL",
    val lastWalletId: String? = null
)

class AppPreferences(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme")
    private val languageKey = stringPreferencesKey("language")
    private val currencyKey = stringPreferencesKey("currency_style")
    private val walletKey = stringPreferencesKey("last_wallet_id")

    val settings: Flow<AppSettings> = context.settingsStore.data.map { values ->
        AppSettings(
            theme = values[themeKey] ?: "SYSTEM",
            language = values[languageKey] ?: "SYSTEM",
            currencyStyle = values[currencyKey] ?: "SYMBOL",
            lastWalletId = values[walletKey]
        )
    }

    suspend fun update(settings: AppSettings) {
        context.settingsStore.edit {
            it[themeKey] = settings.theme
            it[languageKey] = settings.language
            it[currencyKey] = settings.currencyStyle
            if (settings.lastWalletId == null) it.remove(walletKey)
            else it[walletKey] = settings.lastWalletId
        }
    }
}
