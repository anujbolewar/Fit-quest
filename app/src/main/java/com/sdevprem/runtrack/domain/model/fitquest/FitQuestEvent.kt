package com.sdevprem.runtrack.domain.model.fitquest

sealed class FitQuestEvent {
    data class ProgressUpdated(val progress: ObjectiveProgress) : FitQuestEvent()
    data class AchievementUnlocked(val unlock: AchievementUnlock) : FitQuestEvent()
}
