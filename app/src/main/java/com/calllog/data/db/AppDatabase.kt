package com.calllog.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Customer::class, RepairRecord::class, CallRecord::class], version = 7, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun customerDao(): CustomerDao
    abstract fun repairRecordDao(): RepairRecordDao
    abstract fun callRecordDao(): CallRecordDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        private val M1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS call_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, customerId INTEGER NOT NULL, calledAt INTEGER NOT NULL, FOREIGN KEY(customerId) REFERENCES customers(id) ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_call_records_customerId ON call_records(customerId)")
            }
        }

        private val M2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE repair_records ADD COLUMN deviceInfo TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE repair_records ADD COLUMN cost REAL NOT NULL DEFAULT 0")
            }
        }

        private val M3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE repair_records ADD COLUMN isPaid INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val M4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE repair_records ADD COLUMN status TEXT NOT NULL DEFAULT 'PENDING'")
                db.execSQL("ALTER TABLE repair_records ADD COLUMN amountReceived REAL NOT NULL DEFAULT 0")
                // Migrate old isPaid=1 rows to COMPLETED
                db.execSQL("UPDATE repair_records SET status='COMPLETED', amountReceived=cost WHERE isPaid=1")
            }
        }

        private val M5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE customers ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
            }
        }

        private val M6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Add phoneLong column (last-9-digit integer key for O(1) lookup)
                db.execSQL("ALTER TABLE customers ADD COLUMN phoneLong INTEGER NOT NULL DEFAULT 0")
                // Create index so findByPhoneLong() uses an index scan, not a full scan
                db.execSQL("CREATE INDEX IF NOT EXISTS index_customers_phoneLong ON customers(phoneLong)")
                // Populate existing rows: strip non-digits, take last 9, cast to integer
                db.execSQL("""
                    UPDATE customers SET phoneLong = CAST(
                        SUBSTR(
                            REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(phoneNumber,' ',''),'-',''),'+',''),'(',''),')',''),
                            MAX(1, LENGTH(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(phoneNumber,' ',''),'-',''),'+',''),'(',''),')','')) - 8),
                            9
                        ) AS INTEGER
                    )
                """.trimIndent())
            }
        }

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext, AppDatabase::class.java, "calllog_db"
                ).addMigrations(M1_2, M2_3, M3_4, M4_5, M5_6, M6_7).build().also { INSTANCE = it }
            }
    }
}
