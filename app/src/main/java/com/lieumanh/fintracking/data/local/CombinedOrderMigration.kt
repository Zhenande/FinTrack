package com.lieumanh.fintracking.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS combined_orders (
                transactionId TEXT NOT NULL PRIMARY KEY,
                FOREIGN KEY(transactionId) REFERENCES transactions(id) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS shopee_order_items (
                id TEXT NOT NULL PRIMARY KEY, parentId TEXT NOT NULL, amount INTEGER NOT NULL,
                subcategoryId TEXT NOT NULL, description TEXT NOT NULL, note TEXT NOT NULL,
                reference TEXT NOT NULL, position INTEGER NOT NULL,
                insight_categoryId TEXT, insight_categoryName TEXT, insight_groupId TEXT,
                insight_groupName TEXT, insight_nature TEXT, insight_recurrence TEXT, insight_intent TEXT,
                FOREIGN KEY(parentId) REFERENCES combined_orders(transactionId) ON DELETE CASCADE,
                FOREIGN KEY(subcategoryId) REFERENCES categories(id) ON DELETE RESTRICT
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_shopee_order_items_parentId ON shopee_order_items(parentId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_shopee_order_items_subcategoryId ON shopee_order_items(subcategoryId)")
    }
}
