package com.lieumanh.fintracking.data.repository

import android.content.ContentResolver
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Keeps document picker I/O and JSON encoding outside presentation state handling. */
class BackupDocumentStore(private val resolver: ContentResolver) {
    suspend fun write(uri: Uri, snapshot: LedgerSnapshot) {
        val json = withContext(Dispatchers.Default) { BackupCodec.encode(snapshot) }
        withContext(Dispatchers.IO) {
            resolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                ?: error("Cannot write backup")
        }
    }

    suspend fun read(uri: Uri): LedgerSnapshot {
        val json = withContext(Dispatchers.IO) {
            resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Cannot open backup")
        }
        return withContext(Dispatchers.Default) { BackupCodec.decode(json) }
    }
}
