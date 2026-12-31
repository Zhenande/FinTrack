package com.lieumanh.fintracking.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

internal val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS ai_exports (
                id TEXT NOT NULL PRIMARY KEY,
                scope TEXT NOT NULL, month TEXT NOT NULL, periodEnd TEXT NOT NULL, walletId TEXT,
                zone TEXT NOT NULL, historyLength INTEGER NOT NULL, currency TEXT NOT NULL, language TEXT NOT NULL,
                fingerprint TEXT NOT NULL, generatedAt INTEGER NOT NULL, income TEXT NOT NULL, expenses TEXT NOT NULL,
                scopeSignature TEXT NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_ai_exports_scope_month ON ai_exports (scope, month)")
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS ai_reviews (
                id TEXT NOT NULL PRIMARY KEY,
                reportId TEXT NOT NULL, schemaVersion INTEGER NOT NULL, rubricVersion INTEGER NOT NULL,
                importedAt INTEGER NOT NULL, payload TEXT NOT NULL, provider TEXT,
                FOREIGN KEY(reportId) REFERENCES ai_exports(id) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_ai_reviews_reportId ON ai_reviews (reportId)")
    }
}
