package com.sdevprem.runtrack.domain.model.fitquest

import com.sdevprem.runtrack.R

object AchievementCatalog {

    val definitions: List<AchievementDefinition> = listOf(
        AchievementDefinition(
            id = "steps_500_run",
            title = "First 500 Steps",
            description = "Take 500 steps in a single run",
            objectiveId = "steps_500_run",
            iconRes = R.drawable.ic_trophy
        ),
        AchievementDefinition(
            id = "steps_1000_run",
            title = "1K Steps",
            description = "Take 1000 steps in a single run",
            objectiveId = "steps_1000_run",
            iconRes = R.drawable.ic_trophy
        ),
        AchievementDefinition(
            id = "hex_3_run",
            title = "Hex Explorer I",
            description = "Unlock 3 new hexes in a run",
            objectiveId = "hex_3_run",
            iconRes = R.drawable.ic_trophy
        ),
        AchievementDefinition(
            id = "hex_5_run",
            title = "Hex Explorer II",
            description = "Unlock 5 new hexes in a run",
            objectiveId = "hex_5_run",
            iconRes = R.drawable.ic_trophy
        ),
        AchievementDefinition(
            id = "hex_week_10",
            title = "Weekly Mapper",
            description = "Unlock 10 unique hexes this week",
            objectiveId = "hex_week_10",
            iconRes = R.drawable.ic_trophy
        ),
        AchievementDefinition(
            id = "combo_steps_hex",
            title = "Combo Master",
            description = "Take 3000 steps and unlock 5 hexes in the same run",
            objectiveId = "combo_steps_hex",
            iconRes = R.drawable.ic_trophy
        )
    )

    val pointsByObjectiveId: Map<String, Int> = mapOf(
        "steps_500_run" to 10,
        "steps_1000_run" to 20,
        "hex_3_run" to 15,
        "hex_5_run" to 25,
        "hex_week_10" to 50,
        "combo_steps_hex" to 40
    )
}
