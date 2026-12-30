package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [PlaylistSourceEntity::class, ChannelEntity::class, EpgProgramEntity::class],
  version = 3,
  exportSchema = false,
)
abstract class NovaTvDatabase : RoomDatabase() {
  abstract fun tvDao(): TvDao

  companion object {
    @Volatile private var INSTANCE: NovaTvDatabase? = null

    private val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE channels ADD COLUMN isHidden INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE channels ADD COLUMN description TEXT")
        }
      }

    fun getInstance(context: Context): NovaTvDatabase =
      INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                NovaTvDatabase::class.java,
                "nova_tv_offline_cache.db",
              )
              .addMigrations(MIGRATION_2_3)
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
              .also { INSTANCE = it }
        }
  }
}
