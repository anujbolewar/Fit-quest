package com.sdevprem.runtrack.domain.demo

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.sdevprem.runtrack.data.demo.DemoDataProvider
import com.sdevprem.runtrack.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DemoModeManager @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val demoDataProvider: DemoDataProvider,
    @ApplicationScope private val applicationScope: CoroutineScope
) {

    companion object {
        private val DEMO_PROFILE_ID = stringPreferencesKey("demo_profile_id")
    }

    private val _isDemoMode = MutableStateFlow(false)
    val isDemoMode = _isDemoMode.asStateFlow()

    private val _activeProfile = MutableStateFlow(DemoDataProvider.DemoProfile.NEW_USER)
    val activeProfile = _activeProfile.asStateFlow()

    fun setDemoMode(isEnabled: Boolean) {
        _isDemoMode.update { isEnabled }
    }

    fun toggle() {
        _isDemoMode.update { !it }
    }

    fun setProfile(profile: DemoDataProvider.DemoProfile) {
        _activeProfile.update { profile }
        demoDataProvider.activeProfile = profile
        applicationScope.launch {
            dataStore.edit { prefs ->
                prefs[DEMO_PROFILE_ID] = profile.name
            }
        }
    }
}
