package com.sdevprem.runtrack.data.local.fitquest.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sdevprem.runtrack.data.local.fitquest.entity.ObjectiveProgressEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ObjectiveProgressDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(entity: ObjectiveProgressEntity)

    @Query("SELECT * FROM fitquest_objective_progress WHERE objectiveId = :objectiveId")
    fun getProgressForObjective(objectiveId: String): Flow<ObjectiveProgressEntity?>

    @Query("SELECT * FROM fitquest_objective_progress")
    fun getAllProgress(): Flow<List<ObjectiveProgressEntity>>
}
