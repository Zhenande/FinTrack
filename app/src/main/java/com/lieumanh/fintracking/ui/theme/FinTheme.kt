package com.lieumanh.fintracking.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import android.content.res.Configuration
import java.util.Locale
import com.lieumanh.fintracking.data.repository.AppSettings

val BrandGreen = Color(0xFF219653)
val ExpenseRed = Color(0xFFD9534F)
val TransferBlue = Color(0xFF5E82A3)
val LocalLanguage = compositionLocalOf { "EN" }

private val light = lightColorScheme(
    primary = BrandGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDF4E5),
    onPrimaryContainer = Color(0xFF0B5631),
    secondary = Color(0xFF287C4E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F1E6),
    onSecondaryContainer = Color(0xFF0B5631),
    background = Color(0xFFF7F9F7),
    surface = Color.White,
    surfaceVariant = Color(0xFFF1F4F1),
    outline = Color(0xFFD8E0D9),
    error = ExpenseRed
)

private val dark = darkColorScheme(
    primary = Color(0xFF79D7A0),
    onPrimary = Color(0xFF063C21),
    primaryContainer = Color(0xFF195B38),
    onPrimaryContainer = Color(0xFFDDF4E5),
    secondary = Color(0xFF8ACAA3),
    onSecondary = Color(0xFF0B3C23),
    secondaryContainer = Color(0xFF234B31),
    onSecondaryContainer = Color(0xFFDDF4E5),
    background = Color(0xFF111813),
    surface = Color(0xFF1A241D),
    surfaceVariant = Color(0xFF273329),
    outline = Color(0xFF46574A),
    error = Color(0xFFFF8D87)
)

@Composable
fun FinTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val configuration = LocalConfiguration.current
    val darkMode = when (settings.theme) {
        "LIGHT" -> false
        "DARK" -> true
        else -> isSystemInDarkTheme()
    }
    val language = when (settings.language) {
        "VI" -> "VI"
        "EN" -> "EN"
        else -> if (configuration.locales[0].language == "vi") "VI" else "EN"
    }
    CompositionLocalProvider(LocalLanguage provides language) {
        MaterialTheme(colorScheme = if (darkMode) dark else light, content = content)
    }
}

@Composable
fun tr(english: String, vietnamese: String): String =
    if (LocalLanguage.current == "VI") vietnamese else english

@Composable
fun tr(id: Int): String {
    val context = LocalContext.current
    val language = LocalLanguage.current
    val currentConfiguration = LocalConfiguration.current
    return remember(context, currentConfiguration, language, id) {
        val configuration = Configuration(currentConfiguration).apply {
            setLocale(Locale.forLanguageTag(if (language == "VI") "vi" else "en"))
        }
        context.createConfigurationContext(configuration).getString(id)
    }
}

@Composable
fun appLocale(): Locale {
    val language = LocalLanguage.current
    val device = LocalConfiguration.current.locales[0]
    val tag = if (language == "VI") "vi" else "en"
    return if (device.language == tag && device.country.isNotEmpty()) device
        else if (language == "VI") Locale.forLanguageTag("vi-VN") else Locale.US
}

@Composable
fun tr(id: Int, vararg args: Any): String =
    String.format(appLocale(), tr(id), *args)

@Composable
fun trQuantity(id: Int, count: Int): String {
    val context = LocalContext.current
    val locale = appLocale()
    val current = LocalConfiguration.current
    return remember(context, locale, current, id, count) {
        val configuration = Configuration(current).apply { setLocale(locale) }
        context.createConfigurationContext(configuration).resources.getQuantityString(id, count, count)
    }
}
