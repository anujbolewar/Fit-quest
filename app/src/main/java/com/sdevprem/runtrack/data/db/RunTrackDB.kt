package com.sdevprem.runtrack.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.sdevprem.runtrack.data.db.dao.RunDao
import com.sdevprem.runtrack.data.db.mapper.DBConverters
import com.sdevprem.runtrack.data.local.h3.CapturedCellDao
import com.sdevprem.runtrack.data.local.h3.CapturedCellEntity
import com.sdevprem.runtrack.data.local.territory.TerritoryDao
import com.sdevprem.runtrack.data.local.territory.TerritoryEntity
import com.sdevprem.runtrack.data.local.fitquest.dao.AchievementUnlockDao
import com.sdevprem.runtrack.data.local.fitquest.dao.ObjectiveProgressDao
import com.sdevprem.runtrack.data.local.fitquest.entity.AchievementUnlockEntity
import com.sdevprem.runtrack.data.local.fitquest.entity.ObjectiveProgressEntity
import com.sdevprem.runtrack.data.model.Run

@Database(
    entities = [
        Run::class,
        ObjectiveProgressEntity::class,
        AchievementUnlockEntity::class,
        CapturedCellEntity::class,
        TerritoryEntity::class
    ],
    version = 4,
)

@TypeConverters(DBConverters::class)
abstract class RunTrackDB : RoomDatabase() {
    companion object {
        const val RUN_TRACK_DB_NAME = "run_track_db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS fitquest_objective_progress (
                        objectiveId TEXT NOT NULL,
                        current REAL NOT NULL,
                        target REAL NOT NULL,
                        lastUpdated INTEGER NOT NULL,
                        completedAt INTEGER,
                        PRIMARY KEY(objectiveId)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS fitquest_achievement_unlock (
                        achievementId TEXT NOT NULL,
                        unlockedAt INTEGER NOT NULL,
                        runId INTEGER,
                        PRIMARY KEY(achievementId)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS captured_cells (
                        h3Index TEXT NOT NULL,
                        capturedAt INTEGER NOT NULL,
                        visitCount INTEGER NOT NULL,
                        resolution INTEGER NOT NULL,
                        PRIMARY KEY(h3Index)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS hex_territory (
                        hexId TEXT NOT NULL,
                        ownerId TEXT NOT NULL,
                        state TEXT NOT NULL,
                        controlScore INTEGER NOT NULL,
                        lastTouchedAt INTEGER NOT NULL,
                        capturedAt INTEGER,
                        updatedAt INTEGER NOT NULL,
                        PRIMARY KEY(hexId)
                    )
                    """.trimIndent()
                )
            }
        }
    }

    abstract fun getRunDao(): RunDao
    abstract fun objectiveProgressDao(): ObjectiveProgressDao
    abstract fun achievementUnlockDao(): AchievementUnlockDao
    abstract fun capturedCellDao(): CapturedCellDao
    abstract fun territoryDao(): TerritoryDao

}