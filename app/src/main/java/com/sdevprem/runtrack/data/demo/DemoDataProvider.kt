package com.sdevprem.runtrack.data.demo

import android.graphics.Bitmap
import com.google.android.gms.maps.model.LatLng
import com.sdevprem.runtrack.data.model.Run
import com.sdevprem.runtrack.data.repository.H3RunStats
import com.sdevprem.runtrack.domain.model.fitquest.AchievementCatalog
import com.sdevprem.runtrack.domain.model.fitquest.AchievementUnlock
import com.sdevprem.runtrack.domain.model.fitquest.ObjectiveProgress
import com.sdevprem.runtrack.domain.model.ColoredPolygon
import com.sdevprem.runtrack.domain.model.CurrentRunStateWithCalories
import com.sdevprem.runtrack.domain.tracking.model.CurrentRunState
import com.sdevprem.runtrack.domain.tracking.model.LocationInfo
import com.sdevprem.runtrack.domain.tracking.model.PathPoint
import java.util.Calendar
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Singleton
class DemoDataProvider @Inject constructor() {

    enum class DemoProfile { NEW_USER, MID_PROGRESS, ALMOST_COMPLETE }

    var activeProfile: DemoProfile = DemoProfile.NEW_USER

    // Central Park, NY coordinates for demo
    private val demoCenterLat = 40.785091
    private val demoCenterLng = -73.968285

    val demoRunStateWithCalories: CurrentRunStateWithCalories
        get() = when (activeProfile) {
            DemoProfile.NEW_USER -> CurrentRunStateWithCalories(
                currentRunState = CurrentRunState(
                    distanceInMeters = 0,
                    speedInKMH = 0f,
                    isTracking = false,
                    pathPoints = emptyList()
                ),
                caloriesBurnt = 0
            )

            DemoProfile.MID_PROGRESS -> generateDemoCurrentRunState(distanceInMeters = 2100, calories = 140)

            DemoProfile.ALMOST_COMPLETE -> generateDemoCurrentRunState(distanceInMeters = 4800, calories = 320)
        }

    val demoH3Polygons: List<ColoredPolygon>
        get() = when (activeProfile) {
            DemoProfile.NEW_USER -> emptyList()
            DemoProfile.MID_PROGRESS -> generateDemoH3Polygons(hexCount = 4)
            DemoProfile.ALMOST_COMPLETE -> generateDemoH3Polygons(hexCount = 9)
        }

    val demoSteps: Int
        get() = when (activeProfile) {
            DemoProfile.NEW_USER -> 0
            DemoProfile.MID_PROGRESS -> 600
            DemoProfile.ALMOST_COMPLETE -> 2800
        }

    val demoDistanceKm: Double
        get() = when (activeProfile) {
            DemoProfile.NEW_USER -> 0.0
            DemoProfile.MID_PROGRESS -> 2.1
            DemoProfile.ALMOST_COMPLETE -> 4.8
        }

    val demoH3RunStats: H3RunStats
        get() = when (activeProfile) {
            DemoProfile.NEW_USER -> H3RunStats(newHexesThisRun = 0, totalUniqueHexesThisWeek = 0)
            DemoProfile.MID_PROGRESS -> H3RunStats(newHexesThisRun = 2, totalUniqueHexesThisWeek = 4)
            DemoProfile.ALMOST_COMPLETE -> H3RunStats(newHexesThisRun = 4, totalUniqueHexesThisWeek = 9)
        }

    val demoObjectiveProgress: List<ObjectiveProgress>
        get() {
            val now = System.currentTimeMillis()
            return when (activeProfile) {
                DemoProfile.NEW_USER -> AchievementCatalog.definitions.map {
                    ObjectiveProgress(
                        objectiveId = it.objectiveId,
                        current = 0.0,
                        target = when (it.objectiveId) {
                            "steps_500_run" -> 500.0
                            "steps_1000_run" -> 1000.0
                            "hex_3_run" -> 3.0
                            "hex_5_run" -> 5.0
                            "hex_week_10" -> 10.0
                            "combo_steps_hex" -> 1.0
                            else -> 1.0
                        },
                        lastUpdated = now,
                        completedAt = null
                    )
                }

                DemoProfile.MID_PROGRESS -> listOf(
                    ObjectiveProgress("steps_500_run", 500.0, 500.0, now, now),
                    ObjectiveProgress("hex_3_run", 2.0, 3.0, now, null)
                )

                DemoProfile.ALMOST_COMPLETE -> listOf(
                    ObjectiveProgress("steps_500_run", 500.0, 500.0, now, now),
                    ObjectiveProgress("steps_1000_run", 1000.0, 1000.0, now, now),
                    ObjectiveProgress("hex_3_run", 3.0, 3.0, now, now),
                    ObjectiveProgress("hex_5_run", 5.0, 5.0, now, now),
                    ObjectiveProgress("combo_steps_hex", 0.0, 1.0, now, null)
                )
            }
        }

    val demoAchievementUnlocks: List<AchievementUnlock>
        get() {
            val now = System.currentTimeMillis()
            return when (activeProfile) {
                DemoProfile.NEW_USER -> emptyList()
                DemoProfile.MID_PROGRESS -> listOf(
                    AchievementUnlock(
                        achievementId = "steps_500_run",
                        unlockedAt = now,
                        runId = null
                    )
                )

                DemoProfile.ALMOST_COMPLETE -> listOf(
                    AchievementUnlock("steps_500_run", now, null),
                    AchievementUnlock("steps_1000_run", now, null),
                    AchievementUnlock("hex_3_run", now, null)
                )
            }
        }

    fun getDemoRuns(): List<Run> {
        if (activeProfile == DemoProfile.NEW_USER) return emptyList()

        if (activeProfile == DemoProfile.MID_PROGRESS) {
            val now = Date()
            val dummyBitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
            return listOf(
                Run(
                    img = dummyBitmap,
                    timestamp = now,
                    avgSpeedInKMH = 9.2f,
                    distanceInMeters = 2100,
                    durationInMillis = 820000,
                    caloriesBurned = 140
                )
            )
        }

        if (activeProfile == DemoProfile.ALMOST_COMPLETE) {
            val now = Date()
            val dummyBitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
            return listOf(
                Run(
                    img = dummyBitmap,
                    timestamp = now,
                    avgSpeedInKMH = 10.1f,
                    distanceInMeters = 4800,
                    durationInMillis = 1710000,
                    caloriesBurned = 320
                )
            )
        }

        val runs = mutableListOf<Run>()
        val calendar = Calendar.getInstance()

        // Create a dummy 1x1 bitmap for demo purposes to satisfy non-nullable requirement
        val dummyBitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)

        // Generate 10 runs over the last 20 days
        for (i in 0 until 10) {
            calendar.add(Calendar.DAY_OF_YEAR, -2)
            val distance = Random.nextDouble(2000.0, 8000.0).toFloat()
            val duration = (distance * Random.nextDouble(0.004, 0.006)).toLong() // Approx 4-6 min/km
            val calories = (distance * 0.06).toInt()

            runs.add(
                Run(
                    img = dummyBitmap, 
                    timestamp = calendar.time,
                    avgSpeedInKMH = (distance / 1000f) / (duration / 3600000f),
                    distanceInMeters = distance.toInt(),
                    durationInMillis = duration,
                    caloriesBurned = calories
                )
            )
        }

        // One long run
        calendar.add(Calendar.DAY_OF_YEAR, -5)
        runs.add(
            Run(
                img = dummyBitmap,
                timestamp = calendar.time,
                avgSpeedInKMH = 10.5f,
                distanceInMeters = 12500,
                durationInMillis = 3900000, // ~65 mins
                caloriesBurned = 950
            )
        )

        return runs.sortedByDescending { it.timestamp }
    }

    private fun generateDemoCurrentRunState(
        distanceInMeters: Int,
        calories: Int
    ): CurrentRunStateWithCalories {
        val pathPoints = mutableListOf<PathPoint>()
        // Generate a simple loop path in Central Park
        val center = LatLng(demoCenterLat, demoCenterLng)
        val radius = 0.005
        for (i in 0..100) {
            val angle = 2.0 * Math.PI * i / 100
            val lat = center.latitude + radius * cos(angle)
            val lng = center.longitude + radius * sin(angle)
            pathPoints.add(
                PathPoint.LocationPoint(
                    LocationInfo(lat, lng)
                )
            )
        }

        return CurrentRunStateWithCalories(
            currentRunState = CurrentRunState(
                distanceInMeters = distanceInMeters,
                speedInKMH = 0f, // Stopped
                isTracking = false,
                pathPoints = pathPoints
            ),
            caloriesBurnt = calories
        )
    }

    private fun generateDemoH3Polygons(hexCount: Int): List<ColoredPolygon> {
        val polygons = mutableListOf<ColoredPolygon>()
        val center = LatLng(demoCenterLat, demoCenterLng)
        val hexSize = 0.0015

        for (i in 0 until hexCount) {
            // Spiral out or random scattering logic, simple random for demo
            val angle = Random.nextDouble(0.0, 2 * Math.PI)
            val dist = Random.nextDouble(0.0, 0.01) // random distance from center
            val hexCenterLat = center.latitude + dist * cos(angle)
            val hexCenterLng = center.longitude + dist * sin(angle)
            
            // Generate hex points
            val points = mutableListOf<LatLng>()
            for (j in 0 until 6) {
                val hexAngle = 2.0 * Math.PI * j / 6
                points.add(
                    LatLng(
                        hexCenterLat + hexSize * cos(hexAngle),
                        hexCenterLng + hexSize * sin(hexAngle)
                    )
                )
            }

            // Assign random realistic color based on "visit count" (simulated)
            val color = when (Random.nextInt(4)) {
                0 -> 0x80F44336L // Red (High traffic)
                1 -> 0x80FFEB3BL // Yellow
                2 -> 0x804CAF50L // Green
                else -> 0x802196F3L // Blue (Low traffic)
            }

            polygons.add(
                ColoredPolygon(
                    id = i.toLong(),
                    points = points,
                    color = color
                )
            )
        }
        return polygons
    }
}
