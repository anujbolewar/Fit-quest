package com.sdevprem.runtrack.ui.screen.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sdevprem.runtrack.data.repository.SettingsRepository
import com.sdevprem.runtrack.data.demo.DemoDataProvider
import com.sdevprem.runtrack.domain.demo.DemoModeManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val demoModeManager: DemoModeManager
) : ViewModel() {

    val isDarkMode = settingsRepository.isDarkMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val unit = settingsRepository.unit
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "km")

    val areNotificationsEnabled = settingsRepository.areNotificationsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val isDemoMode = demoModeManager.isDemoMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val activeDemoProfile = demoModeManager.activeProfile
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            DemoDataProvider.DemoProfile.NEW_USER
        )


    fun setDarkMode(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setDarkMode(enabled)
    }

    fun setUnit(unit: String) = viewModelScope.launch {
        settingsRepository.setUnit(unit)
    }

    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setNotificationsEnabled(enabled)
    }

    fun setDemoMode(enabled: Boolean) {
        demoModeManager.setDemoMode(enabled)
    }

    fun setDemoProfile(profile: DemoDataProvider.DemoProfile) {
        demoModeManager.setProfile(profile)
    }

}
