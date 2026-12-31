package com.lieumanh.fintracking.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private val Context.settingsStore by preferencesDataStore("settings")

data class AppSettings(
    val theme: String = "SYSTEM",
    val language: String = "SYSTEM",
    val currencyStyle: String = "SYMBOL",
    val lastWalletId: String? = null,
    val groupTransactionsByCategory: Boolean = false,
    val quickEnabled: Boolean = false,
    val quickWalletIds: List<String> = emptyList()
)

class AppPreferences(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme")
    private val languageKey = stringPreferencesKey("language")
    private val currencyKey = stringPreferencesKey("currency_style")
    private val groupingKey = booleanPreferencesKey("group_transactions_by_category")
    private val walletKey = stringPreferencesKey("last_wallet_id")

    private val quickEnabledKey = booleanPreferencesKey("quick_transaction_enabled")
    private val quickWalletsKey = stringPreferencesKey("quick_transaction_wallets")
    private val permissionRequestedKey = booleanPreferencesKey("quick_transaction_permission_requested")

    val settings: Flow<AppSettings> = context.settingsStore.data.map { values ->
        AppSettings(
            theme = values[themeKey] ?: "SYSTEM",
            language = values[languageKey] ?: "SYSTEM",
            currencyStyle = values[currencyKey] ?: "SYMBOL",
            lastWalletId = values[walletKey],
            groupTransactionsByCategory = values[groupingKey] ?: false,
            quickEnabled = values[quickEnabledKey] ?: false,
            quickWalletIds = decodeWalletIds(values[quickWalletsKey])
        )
    }

    suspend fun setTransactionGrouping(byCategory: Boolean) {
        context.settingsStore.edit { it[groupingKey] = byCategory }
    }

    suspend fun setQuickEnabled(enabled: Boolean) {
        context.settingsStore.edit { it[quickEnabledKey] = enabled }
    }

    suspend fun claimPermissionRequest(): Boolean {
        var claimed = false
        context.settingsStore.edit {
            if (it[permissionRequestedKey] != true) {
                it[permissionRequestedKey] = true
                claimed = true
            }
        }
        return claimed
    }

    suspend fun setQuickWallet(id: String, selected: Boolean) {
        require(id.isNotBlank())
        context.settingsStore.edit { values ->
            val current = decodeWalletIds(values[quickWalletsKey])
            val next = if (selected) (current + id).distinct() else current - id
            values[quickWalletsKey] = JSONArray(next).toString()
        }
    }

    suspend fun moveQuickWallet(id: String, targetId: String) {
        context.settingsStore.edit { values ->
            val current = decodeWalletIds(values[quickWalletsKey]).toMutableList()
            val index = current.indexOf(id)
            val target = current.indexOf(targetId)
            if (index >= 0 && target in current.indices) {
                current.removeAt(index)
                current.add(target, id)
                values[quickWalletsKey] = JSONArray(current).toString()
            }
        }
    }

    private fun decodeWalletIds(raw: String?): List<String> =
        raw?.let { JSONArray(it).let { array -> List(array.length()) { array.getString(it) } } }.orEmpty()

    suspend fun update(
        settings: AppSettings, restoreGrouping: Boolean = false, restoreQuick: Boolean = false
    ) {
        context.settingsStore.edit {
            it[themeKey] = settings.theme
            it[languageKey] = settings.language
            it[currencyKey] = settings.currencyStyle
            if (restoreGrouping) it[groupingKey] = settings.groupTransactionsByCategory
            if (restoreQuick) {
                it[quickEnabledKey] = settings.quickEnabled
                it[quickWalletsKey] = JSONArray(settings.quickWalletIds).toString()
            }
            if (settings.lastWalletId == null) it.remove(walletKey)
            else it[walletKey] = settings.lastWalletId
        }
    }
}
