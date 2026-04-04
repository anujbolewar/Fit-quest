package com.sdevprem.runtrack.ui.screen.achievements

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sdevprem.runtrack.data.repository.fitquest.FitQuestRepository
import com.sdevprem.runtrack.domain.model.fitquest.AchievementCatalog
import com.sdevprem.runtrack.domain.model.fitquest.AchievementDefinition
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class AchievementItemUiModel(
    val id: String,
    val title: String,
    val description: String,
    val iconRes: Int,
    val isUnlocked: Boolean,
    val unlockedAt: Long?,
    val progress: Float,
    val progressLabel: String
)

data class AchievementsUiState(
    val items: List<AchievementItemUiModel>,
    val totalPoints: Int,
    val isLoading: Boolean
)

@HiltViewModel
class AchievementsViewModel @Inject constructor(
    private val fitQuestRepository: FitQuestRepository
) : ViewModel() {

    private val achievementDefinitions: List<AchievementDefinition> = AchievementCatalog.definitions

    val uiState = combine(
        flowOf(achievementDefinitions),
        fitQuestRepository.observeAllProgress(),
        fitQuestRepository.observeUnlocks()
    ) { definitions, progressList, unlocks ->
        val progressByObjectiveId = progressList.associateBy { it.objectiveId }
        val unlockByAchievementId = unlocks.associateBy { it.achievementId }

        val items = definitions.map { definition ->
            val progress = progressByObjectiveId[definition.objectiveId]
            val unlock = unlockByAchievementId[definition.id]

            AchievementItemUiModel(
                id = definition.id,
                title = definition.title,
                description = definition.description,
                iconRes = definition.iconRes,
                isUnlocked = unlock != null,
                unlockedAt = unlock?.unlockedAt,
                progress = progress?.percentage ?: 0f,
                progressLabel = progressLabelFor(definition.objectiveId, progress?.current ?: 0.0, progress?.target ?: 0.0)
            )
        }

        val totalPoints = items
            .filter { it.isUnlocked }
            .sumOf { AchievementCatalog.pointsByObjectiveId[it.id] ?: 0 }

        AchievementsUiState(
            items = items,
            totalPoints = totalPoints,
            isLoading = false
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AchievementsUiState(
            items = emptyList(),
            totalPoints = 0,
            isLoading = true
        )
    )

    private fun progressLabelFor(objectiveId: String, current: Double, target: Double): String {
        if (target <= 0.0) return "0 / 0"

        val currentValue = current.toInt()
        val targetValue = target.toInt()

        return when {
            objectiveId.contains("hex") -> "$currentValue / $targetValue hexes"
            objectiveId.contains("steps") -> "$currentValue / $targetValue steps"
            else -> "$currentValue / $targetValue"
        }
    }
}
