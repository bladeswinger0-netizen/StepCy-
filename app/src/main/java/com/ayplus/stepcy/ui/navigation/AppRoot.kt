package com.ayplus.stepcy.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ayplus.stepcy.R
import com.ayplus.stepcy.di.AppContainer
import com.ayplus.stepcy.domain.model.UserSettings
import com.ayplus.stepcy.ui.history.HistoryScreen
import com.ayplus.stepcy.ui.history.HistoryViewModel
import com.ayplus.stepcy.ui.home.HomeScreen
import com.ayplus.stepcy.ui.home.HomeViewModel
import com.ayplus.stepcy.ui.insights.InsightsScreen
import com.ayplus.stepcy.ui.insights.InsightsViewModel
import com.ayplus.stepcy.ui.onboarding.OnboardingScreen
import com.ayplus.stepcy.ui.settings.SettingsScreen
import com.ayplus.stepcy.ui.settings.SettingsViewModel
import kotlinx.coroutines.launch

private enum class Tab(val label: String, @DrawableRes val icon: Int) {
    TODAY("Today", R.drawable.ic_today),
    HISTORY("History", R.drawable.ic_history),
    INSIGHTS("Insights", R.drawable.ic_insights),
    SETTINGS("Settings", R.drawable.ic_settings),
}

@Composable
fun AppRoot(container: AppContainer, settings: UserSettings?) {
    Surface(Modifier.fillMaxSize()) {
        when {
            settings == null -> Unit
            !settings.onboarded -> OnboardingScreen(container)
            else -> MainTabs(container)
        }
    }
}

@Composable
private fun MainTabs(container: AppContainer) {
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    val scope = rememberCoroutineScope()
    // Reconcile whenever the app comes back: restart a killed service if wanted.
    LifecycleResumeEffect(container) {
        scope.launch { container.tracking.ensureRunning() }
        onPauseOrDispose { }
    }
    BackHandler(enabled = tab != Tab.TODAY) { tab = Tab.TODAY }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = { Icon(painterResource(item.icon), contentDescription = null) },
                        label = { Text(item.label) },
                    )
                }
            }
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (tab) {
            Tab.TODAY -> HomeScreen(viewModel { HomeViewModel(container) }, modifier)
            Tab.HISTORY -> HistoryScreen(viewModel { HistoryViewModel(container) }, modifier)
            Tab.INSIGHTS -> InsightsScreen(viewModel { InsightsViewModel(container) }, modifier)
            Tab.SETTINGS -> SettingsScreen(viewModel { SettingsViewModel(container) }, modifier)
        }
    }
}
