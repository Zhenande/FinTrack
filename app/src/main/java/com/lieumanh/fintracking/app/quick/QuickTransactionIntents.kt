package com.lieumanh.fintracking.app.quick

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.lieumanh.fintracking.MainActivity

internal data class QuickTransactionRequest(val walletId: String?)

internal object QuickTransactionIntents {
    private const val OPEN = "com.lieumanh.fintracking.OPEN_QUICK_TRANSACTION"
    private const val SCHEME = "fintracking-quick"
    private const val AUTHORITY = "transaction"

    fun pending(context: Context, walletId: String? = null): PendingIntent {
        val data = Uri.Builder().scheme(SCHEME).authority(AUTHORITY).apply {
            if (walletId != null) appendPath(walletId)
        }.build()
        val intent = Intent(context, MainActivity::class.java).apply {
            action = OPEN
            this.data = data
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    fun read(intent: Intent?): QuickTransactionRequest? {
        if (intent?.action != OPEN) return null
        val data = intent.data ?: return null
        if (data.scheme != SCHEME || data.authority != AUTHORITY || data.query != null ||
            data.fragment != null || data.pathSegments.size > 1) return null
        val id = data.pathSegments.firstOrNull()
        if (id?.isBlank() == true) return null
        return QuickTransactionRequest(id)
    }
}
