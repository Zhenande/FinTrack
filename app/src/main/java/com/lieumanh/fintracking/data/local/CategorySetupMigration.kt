package com.lieumanh.fintracking.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Entity(tableName = "category_setup")
data class CategorySetupEntity(val choice: String, @PrimaryKey val id: Int = 1)

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS category_setup (choice TEXT NOT NULL, id INTEGER NOT NULL PRIMARY KEY)")
        db.execSQL("INSERT INTO category_setup (choice, id) VALUES ('EXISTING', 1)")
    }
}
