package dev.ansung.dino.ui

import androidx.compose.runtime.Composable
import dev.ansung.dino.ui.history.HistoryScreen
import dev.ansung.dino.ui.main.MainScreen
import dev.ansung.dino.ui.settings.SettingsScreen

enum class DinoScreen(val title: String) {
    Main("Main"),
    History("History"),
    Settings("Settings")
}

@Composable
fun DinoNavigation(
    currentScreen: DinoScreen,
    onScreenSelected: (DinoScreen) -> Unit
) {
    when (currentScreen) {
        DinoScreen.Main -> MainScreen()
        DinoScreen.History -> HistoryScreen()
        DinoScreen.Settings -> SettingsScreen()
    }
}
