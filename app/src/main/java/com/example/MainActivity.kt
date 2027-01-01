package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.domain.stringsFor
import com.example.ui.AnnouncementsScreen
import com.example.ui.AppRoute
import com.example.ui.GabbaiScreen
import com.example.ui.HomeScreen
import com.example.ui.OnboardingScreen
import com.example.ui.SettingsScreen
import com.example.ui.ShabbatModeScreen
import com.example.ui.ShulViewModel
import com.example.ui.TvDashboardScreen
import com.example.ui.theme.PocketShulTheme

private data class NavTab(
    val route: AppRoute,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: ShulViewModel = viewModel()
            PocketShulApp(vm = vm)
        }
    }
}

@Composable
fun PocketShulApp(vm: ShulViewModel) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val currentRoute by vm.currentRoute.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        vm.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val strings = stringsFor(state.prefs.language)

    PocketShulTheme(
        language = state.prefs.language,
        themeMode = state.prefs.themeMode
    ) {
        if (!state.isReady) {
            Box(Modifier.fillMaxSize())
            return@PocketShulTheme
        }

        if (!state.prefs.onboardingCompleted) {
            OnboardingScreen(
                strings = strings,
                initialNameEn = state.prefs.shulNameEn,
                initialNameHe = state.prefs.shulNameHe,
                onToggleLanguage = vm::toggleLanguage,
                onComplete = { en, he -> vm.completeOnboarding(en, he) }
            )
            return@PocketShulTheme
        }

        when (currentRoute) {
            AppRoute.SHABBAT_MODE -> {
                ShabbatModeScreen(
                    state = state,
                    strings = strings,
                    onToggleContrast = vm::toggleShabbatContrastMode,
                    onExit = { vm.navigateTo(AppRoute.HOME) }
                )
            }

            AppRoute.TV_DISPLAY -> {
                TvDashboardScreen(
                    state = state,
                    strings = strings,
                    onToggleLanguage = vm::toggleLanguage,
                    onEnterShabbatMode = { vm.navigateTo(AppRoute.SHABBAT_MODE) },
                    onExitTv = { vm.navigateTo(AppRoute.HOME) }
                )
            }

            else -> {
                val tabs = listOf(
                    NavTab(AppRoute.HOME, strings.navHome, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
                    NavTab(AppRoute.GABBAI, strings.navGabbai, Icons.Rounded.Groups, Icons.Outlined.Groups, "nav_gabbai"),
                    NavTab(AppRoute.ANNOUNCEMENTS, strings.navAnnouncements, Icons.Rounded.Campaign, Icons.Outlined.Campaign, "nav_announcements"),
                    NavTab(AppRoute.SETTINGS, strings.navSettings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
                )

                if (currentRoute != AppRoute.HOME) {
                    BackHandler { vm.navigateTo(AppRoute.HOME) }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        containerColor = MaterialTheme.colorScheme.background,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ) {
                                    tabs.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { vm.navigateTo(tab.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag(tab.tag)
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useRail) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxHeight()
                                ) {
                                    tabs.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { vm.navigateTo(tab.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag(tab.tag)
                                        )
                                    }
                                }
                            }

                            Crossfade(
                                targetState = currentRoute,
                                label = "main_tab_crossfade",
                                modifier = Modifier.weight(1f)
                            ) { route ->
                                when (route) {
                                    AppRoute.HOME -> HomeScreen(
                                        state = state,
                                        strings = strings,
                                        onToggleLanguage = vm::toggleLanguage,
                                        onEnterShabbatMode = { vm.navigateTo(AppRoute.SHABBAT_MODE) },
                                        onOpenTvDisplay = { vm.navigateTo(AppRoute.TV_DISPLAY) },
                                        onOpenAnnouncements = { vm.navigateTo(AppRoute.ANNOUNCEMENTS) }
                                    )

                                    AppRoute.GABBAI -> GabbaiScreen(
                                        state = state,
                                        strings = strings,
                                        onSaveCongregant = vm::saveCongregant,
                                        onDeleteCongregant = vm::deleteCongregant,
                                        onSavePledge = vm::savePledge,
                                        onTogglePledgePaid = vm::togglePledgePaid,
                                        onDeletePledge = vm::deletePledge
                                    )

                                    AppRoute.ANNOUNCEMENTS -> AnnouncementsScreen(
                                        state = state,
                                        strings = strings,
                                        onSaveAnnouncement = vm::saveAnnouncement,
                                        onTogglePin = vm::toggleAnnouncementPinned,
                                        onToggleShabbat = vm::toggleAnnouncementShabbat,
                                        onDelete = vm::deleteAnnouncement
                                    )

                                    AppRoute.SETTINGS -> SettingsScreen(
                                        state = state,
                                        strings = strings,
                                        onSetLanguage = vm::setLanguage,
                                        onSetThemeMode = vm::setThemeMode,
                                        onSetShabbatContrast = vm::setShabbatContrastMode,
                                        onSaveShulIdentity = vm::updateShulIdentity,
                                        onSetOffsets = vm::setOffsets,
                                        onSetShabbatOptions = vm::setShabbatDisplayOptions,
                                        onUpdateScheduleTime = vm::updateScheduleTime,
                                        onResetSchedule = vm::resetScheduleDefaults,
                                        onOpenShabbatMode = { vm.navigateTo(AppRoute.SHABBAT_MODE) },
                                        onOpenTvDisplay = { vm.navigateTo(AppRoute.TV_DISPLAY) },
                                        onExportJson = vm::exportBackupJson,
                                        onImportJson = vm::importBackupJson,
                                        onRestoreDemo = vm::restoreDemoData,
                                        onClearAll = vm::clearAllData,
                                        onShowMessage = vm::showMessage
                                    )

                                    else -> Unit
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
