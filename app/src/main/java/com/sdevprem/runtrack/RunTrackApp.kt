package com.sdevprem.runtrack

import com.sdevprem.runtrack.BuildConfig
import android.app.Application
import com.sdevprem.runtrack.background.tracking.service.notification.TrackingNotificationHelper
import dagger.hilt.android.HiltAndroidApp
import timber.log.Timber
import javax.inject.Inject

@HiltAndroidApp
class RunTrackApp : Application() {
    @Inject
    lateinit var notificationHelper: TrackingNotificationHelper
    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) { Timber.plant(Timber.DebugTree()) }
        
        // OSMDroid configuration removed - using Google Maps
        // configuration block removed
        
        notificationHelper.createNotificationChannel()
    }
}