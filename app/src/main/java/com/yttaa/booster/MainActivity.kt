package com.yttaa.booster

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.yttaa.booster.core.access.DualAccessManager
import com.yttaa.booster.ui.navigation.NavRoute
import com.yttaa.booster.ui.screens.AccessManagerScreen
import com.yttaa.booster.ui.screens.BackgroundScreen
import com.yttaa.booster.ui.screens.DashboardScreen
import com.yttaa.booster.ui.screens.ExecutionLogScreen
import com.yttaa.booster.ui.screens.FpsScreen
import com.yttaa.booster.ui.screens.GamesScreen
import com.yttaa.booster.ui.screens.OptimizerScreen
import com.yttaa.booster.ui.screens.SettingsScreen
import com.yttaa.booster.ui.screens.SkinMlbbScreen
import com.yttaa.booster.ui.screens.ToolsScreen
import com.yttaa.booster.ui.screens.TouchScreen
import com.yttaa.booster.ui.screens.WelcomeScreen
import com.yttaa.booster.ui.theme.YttaBgDark
import com.yttaa.booster.ui.theme.YttaBoosterTheme
import com.yttaa.booster.ui.theme.YttaElectricViolet
import com.yttaa.booster.ui.theme.YttaNeonBlue
import com.yttaa.booster.ui.theme.YttaTextPrimary
import kotlinx.coroutines.launch
import kotlin.system.exitProcess

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            val intent = Intent(this, CrashActivity::class.java).apply {
                putExtra("error", throwable.stackTraceToString())
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
            startActivity(intent)
            exitProcess(1)
        }

        super.onCreate(savedInstanceState)
        DualAccessManager.init(this)

        try {
            setContent {
                YttaBoosterTheme {
                    var showWelcome by remember { mutableStateOf(true) }
                    if (showWelcome) {
                        WelcomeScreen(onFinished = { showWelcome = false })
                    } else {
                        YttaMainShell()
                    }
                }
            }
        } catch (t: Throwable) {
            val intent = Intent(this, CrashActivity::class.java).apply {
                putExtra("error", t.stackTraceToString())
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
            startActivity(intent)
            finish()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun YttaMainShell() {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val currentBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStack?.destination?.route ?: NavRoute.Home.route

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = Color(0xEE0D0820)) {
                Text(
                    text = "YTTA BOOSTER",
                    color = YttaNeonBlue,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)
                )
                NavRoute.allRoutes.forEach { item ->
                    NavigationDrawerItem(
                        label = { Text(item.title) },
                        icon = { Icon(item.icon, contentDescription = item.title) },
                        selected = currentRoute == item.route,
                        onClick = {
                            navController.navigate(item.route) {
                                popUpTo(NavRoute.Home.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                            scope.launch { drawerState.close() }
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = YttaElectricViolet.copy(alpha = 0.28f),
                            selectedTextColor = Color.White,
                            selectedIconColor = YttaNeonBlue,
                            unselectedTextColor = YttaTextPrimary,
                            unselectedIconColor = YttaTextPrimary
                        ),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )
                }
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.ytta_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xBB070412),
                                Color(0xCC090517),
                                YttaBgDark.copy(alpha = 0.94f)
                            )
                        )
                    )
            )

            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = NavRoute.allRoutes.find { it.route == currentRoute }?.title
                                    ?: "YTTA BOOSTER",
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(
                                    imageVector = Icons.Rounded.Menu,
                                    contentDescription = "Menu",
                                    tint = YttaNeonBlue
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color(0x88070412)
                        )
                    )
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = NavRoute.Home.route,
                    modifier = Modifier.padding(innerPadding)
                ) {
                    composable(NavRoute.Home.route) {
                        DashboardScreen(onNavigate = { target ->
                            navController.navigate(target.route) { launchSingleTop = true }
                        })
                    }
                    composable(NavRoute.Games.route) { GamesScreen() }
                    composable(NavRoute.Optimizer.route) { OptimizerScreen() }
                    composable(NavRoute.Background.route) { BackgroundScreen() }
                    composable(NavRoute.Fps.route) { FpsScreen() }
                    composable(NavRoute.Touch.route) { TouchScreen() }
                    composable(NavRoute.SkinMlbb.route) { SkinMlbbScreen() }
                    composable(NavRoute.Tools.route) { ToolsScreen() }
                    composable(NavRoute.AccessManager.route) { AccessManagerScreen() }
                    composable(NavRoute.ExecutionLog.route) { ExecutionLogScreen() }
                    composable(NavRoute.Settings.route) { SettingsScreen() }
                }
            }
        }
    }
}
