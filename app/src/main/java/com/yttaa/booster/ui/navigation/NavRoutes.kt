package com.yttaa.booster.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.ui.graphics.vector.ImageVector

sealed class NavRoute(val route: String, val title: String, val icon: ImageVector) {
    data object Home : NavRoute("home", "Home", Icons.Rounded.Home)
    data object Games : NavRoute("games", "Games", Icons.Rounded.SportsEsports)
    data object Optimizer : NavRoute("optimizer", "Optimizer", Icons.Rounded.Bolt)
    data object Background : NavRoute("background", "Background", Icons.Rounded.Memory)
    data object Fps : NavRoute("fps", "FPS Manager", Icons.Rounded.Speed)
    data object Touch : NavRoute("touch", "Touch", Icons.Rounded.TouchApp)
    data object SkinMlbb : NavRoute("skin_mlbb", "Skin MLBB", Icons.Rounded.AutoAwesome)
    data object Tools : NavRoute("tools", "Tools", Icons.Rounded.Build)
    data object AccessManager : NavRoute("access_manager", "Access Manager", Icons.Rounded.Security)
    data object ExecutionLog : NavRoute("execution_log", "Execution Log", Icons.Rounded.Terminal)
    data object Settings : NavRoute("settings", "Settings", Icons.Rounded.Settings)

    companion object {
        val allRoutes: List<NavRoute>
            get() = listOf(
                Home, Games, Optimizer, Background, Fps, Touch,
                SkinMlbb, Tools, AccessManager, ExecutionLog, Settings
            )
    }
}
