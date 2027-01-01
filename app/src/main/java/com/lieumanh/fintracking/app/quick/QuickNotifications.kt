package com.lieumanh.fintracking.app.quick

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.provider.Settings
import android.view.View
import android.widget.RemoteViews
import com.lieumanh.fintracking.R
import com.lieumanh.fintracking.data.local.AppDatabase
import com.lieumanh.fintracking.data.mapper.toDomain
import com.lieumanh.fintracking.data.repository.AppPreferences
import com.lieumanh.fintracking.data.repository.AppSettings
import com.lieumanh.fintracking.domain.model.Wallet
import com.lieumanh.fintracking.domain.model.selectedQuickWallets
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal enum class QuickNotificationPermission { AVAILABLE, APP_BLOCKED, CHANNEL_BLOCKED }

internal class QuickNotifications private constructor(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val preferences = AppPreferences(context)
    private val wallets get() = AppDatabase.get(context).financeDao().wallets()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val currentPermission = MutableStateFlow(readPermission())
    val permission = currentPermission.asStateFlow()
    private val systemLanguage = MutableStateFlow(context.resources.configuration.locales[0].language)
    private var observing = false
    private var dismissed = false
    private var lastPosted: Content? = null

    fun start() {
        if (observing) return
        observing = true
        scope.launch {
            combine(
                preferences.settings, wallets, currentPermission, systemLanguage
            ) { settings, rows, permission, language ->
                state(settings, rows.map { it.toDomain() }, permission, language)
            }.distinctUntilChanged().collect(::sync)
        }
    }

    fun refreshPermission() {
        currentPermission.value = readPermission()
        systemLanguage.value = context.resources.configuration.locales[0].language
    }

    fun hasRuntimePermission(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    suspend fun takePermissionRequest(): Boolean {
        return !hasRuntimePermission() && preferences.claimPermissionRequest()
    }

    fun settingsIntent(): Intent {
        val channelBlocked = permission.value == QuickNotificationPermission.CHANNEL_BLOCKED
        return Intent(if (channelBlocked) Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
            else Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            if (channelBlocked) putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL)
        }
    }

    private fun readPermission(): QuickNotificationPermission = when {
        !hasRuntimePermission() || !manager.areNotificationsEnabled() ->
            QuickNotificationPermission.APP_BLOCKED
        manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE ->
            QuickNotificationPermission.CHANNEL_BLOCKED
        else -> QuickNotificationPermission.AVAILABLE
    }

    private fun state(
        settings: AppSettings, wallets: List<Wallet>, permission: QuickNotificationPermission, system: String
    ): Content {
        val language = when (settings.language) {
            "VI" -> "vi"
            "EN" -> "en"
            else -> if (system == "vi") "vi" else "en"
        }
        return Content(
            settings.quickEnabled, permission, language,
            selectedQuickWallets(wallets, settings.quickWalletIds).map { Shortcut(it.id, it.name, it.icon, it.type) }
        )
    }

    private fun sync(content: Content) {
        if (!content.enabled) dismissed = false
        if (!content.enabled || content.wallets.isEmpty() ||
            content.permission != QuickNotificationPermission.AVAILABLE) {
            manager.cancel(NOTIFICATION_ID)
            lastPosted = null
            return
        }
        if (dismissed || lastPosted == content) return
        val localized = context.createConfigurationContext(
            Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(content.language)) }
        )
        val title = localized.getString(R.string.quick_title)
        // Preserve channel controls chosen in Android Settings.
        val channel = manager.getNotificationChannel(CHANNEL)
        val description = localized.getString(R.string.quick_channel_description)
        if (channel == null || channel.name != title || channel.description != description) {
            manager.createNotificationChannel((channel ?: NotificationChannel(CHANNEL, title,
                NotificationManager.IMPORTANCE_LOW).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            }).apply {
                name = title
                this.description = description
            })
        }
        val publicVersion = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_fintrack_notification)
            .setContentTitle(title)
            .setShowWhen(false)
            .build()
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_fintrack_notification)
            .setContentTitle(title)
            .setContentText(localized.getString(R.string.quick_choose_wallet))
            .setSubText(localized.getString(R.string.quick_access))
            .setContentIntent(QuickTransactionIntents.pending(context))
            .setDeleteIntent(dismissIntent())
            .setCustomBigContentView(expanded(localized, content.wallets))
            .setStyle(Notification.DecoratedCustomViewStyle())
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setOngoing(true)
            .build()
        if (readPermission() == QuickNotificationPermission.AVAILABLE) {
            try {
                manager.notify(NOTIFICATION_ID, notification)
                lastPosted = content
            } catch (_: SecurityException) {
                refreshPermission()
            }
        }
    }

    private fun expanded(localized: Context, wallets: List<Shortcut>): RemoteViews =
        RemoteViews(context.packageName, R.layout.notification_quick_expanded).apply {
            val displayed = wallets.take(MAX_VISIBLE_WALLETS)
            setTextViewText(R.id.quick_notification_title, localized.getString(R.string.quick_title))
            removeAllViews(R.id.quick_notification_rows)
            displayed.forEach { wallet ->
                addView(R.id.quick_notification_rows, RemoteViews(context.packageName, R.layout.notification_quick_wallet).apply {
                    setTextViewText(R.id.quick_wallet_name, wallet.name)
                    setImageViewResource(R.id.quick_wallet_icon, iconFor(wallet))
                    if (wallet.type == "CASH") {
                        setInt(R.id.quick_wallet_icon, "setBackgroundResource", R.drawable.quick_notification_cash_badge)
                    }
                    setContentDescription(R.id.quick_wallet_row, localized.getString(R.string.quick_add_for_wallet, wallet.name))
                    setOnClickPendingIntent(R.id.quick_wallet_row, QuickTransactionIntents.pending(context, wallet.id))
                })
            }
            val overflow = wallets.size > displayed.size
            setTextViewText(R.id.quick_notification_hint, localized.getString(R.string.quick_add_hint))
            setTextViewText(R.id.quick_notification_manage, localized.getString(R.string.quick_manage))
            setOnClickPendingIntent(R.id.quick_notification_manage, QuickTransactionIntents.manage(context))
            setViewVisibility(R.id.quick_notification_hint, if (overflow) View.GONE else View.VISIBLE)
            setViewVisibility(R.id.quick_overflow, if (overflow) View.VISIBLE else View.GONE)
            if (overflow) {
                setTextViewText(R.id.quick_overflow, localized.getString(R.string.quick_more_wallets))
                setOnClickPendingIntent(R.id.quick_overflow, QuickTransactionIntents.pending(context))
            }
        }

    private fun iconFor(wallet: Shortcut): Int = when (wallet.icon) {
        "bank" -> R.drawable.ic_quick_bank
        "card", "credit" -> R.drawable.ic_quick_card
        "wallet", "cash" -> R.drawable.ic_fintrack_notification
        else -> when (wallet.type) {
            "BANK" -> R.drawable.ic_quick_bank
            "CREDIT" -> R.drawable.ic_quick_card
            else -> R.drawable.ic_fintrack_notification
        }
    }

    private fun dismissIntent(): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, QuickNotificationReceiver::class.java).setAction(DISMISS),
        PendingIntent.FLAG_IMMUTABLE
    )

    fun onDismissed() {
        dismissed = true
        lastPosted = null
    }

    fun restoreAfterBoot(finish: () -> Unit) {
        scope.launch {
            try {
                withTimeoutOrNull(8_000) {
                    val settings = preferences.settings.first()
                    if (settings.quickEnabled && readPermission() == QuickNotificationPermission.AVAILABLE) {
                        sync(state(settings, wallets.first().map { it.toDomain() }, readPermission(), systemLanguage.value))
                    }
                }
            } catch (_: IOException) {
                // Normal app startup retries after storage becomes available.
            } finally {
                finish()
            }
        }
    }

    private data class Shortcut(val id: String, val name: String, val icon: String, val type: String)
    private data class Content(
        val enabled: Boolean,
        val permission: QuickNotificationPermission,
        val language: String,
        val wallets: List<Shortcut>
    )

    companion object {
        private const val CHANNEL = "quick_transactions"
        private const val NOTIFICATION_ID = 2101
        private const val MAX_VISIBLE_WALLETS = 3
        const val DISMISS = "com.lieumanh.fintracking.DISMISS_QUICK_TRANSACTION"
        private var instance: QuickNotifications? = null

        // Activities and manifest receivers call this on the main thread.
        fun get(context: Context): QuickNotifications =
            instance ?: QuickNotifications(context.applicationContext).also { instance = it }
    }
}

class QuickNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = QuickNotifications.get(context)
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                val result = goAsync()
                manager.restoreAfterBoot(result::finish)
            }
            QuickNotifications.DISMISS -> manager.onDismissed()
            NotificationManager.ACTION_APP_BLOCK_STATE_CHANGED,
            NotificationManager.ACTION_NOTIFICATION_CHANNEL_BLOCK_STATE_CHANGED -> manager.refreshPermission()
        }
    }
}
