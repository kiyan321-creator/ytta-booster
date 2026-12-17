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
import com.yttaa.booster.ui.navigation.NavRoute
import com.yttaa.booster.ui.screens.DashboardScreen
import com.yttaa.booster.ui.screens.PlaceholderScreen
import com.yttaa.booster.ui.screens.SkinMlbbScreen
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
            val stack = throwable.stackTraceToString()
            val intent = Intent(this, CrashActivity::class.java).apply {
                putExtra("error", stack)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
            startActivity(intent)
            exitProcess(1)
        }

        super.onCreate(savedInstanceState)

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
                    composable(NavRoute.SkinMlbb.route) {
                        SkinMlbbScreen()
                    }
                    composable(NavRoute.Games.route) {
                        PlaceholderScreen("Games", "Tahap 5", "Deteksi game terinstal, profil optimasi per game, dan Game Session Monitor.")
                    }
                    composable(NavRoute.Optimizer.route) {
                        PlaceholderScreen("Optimizer", "Tahap 9", "Optimization Engine dan eksekusi nyata BOOST NOW.")
                    }
                    composable(NavRoute.Background.route) {
                        PlaceholderScreen("Background & Freeze", "Tahap 6", "Force-stop, Background Restriction, Suspend/Freeze, Whitelist & Blacklist.")
                    }
                    composable(NavRoute.Fps.route) {
                        PlaceholderScreen("FPS Manager", "Tahap 7", "Pengaturan refresh rate layar, profil Game Mode, dan pemantauan FPS aktual.")
                    }
                    composable(NavRoute.Touch.route) {
                        PlaceholderScreen("Touch Manager", "Tahap 7", "Pengaturan pointer speed, info DPI/resolusi, dan Touch Test canvas.")
                    }
                    composable(NavRoute.Tools.route) {
                        PlaceholderScreen("Tools", "Tahap 8", "CPU/GPU/Battery/Temperature/Storage/Network Monitor, DND, & System Info.")
                    }
                    composable(NavRoute.AccessManager.route) {
                        PlaceholderScreen("Access Manager", "Tahap 4", "Koneksi nyata Shizuku API, iAdb-api, mode AUTO/SHIZUKU/IADB, dan fallback otomatis.")
                    }
                    composable(NavRoute.ExecutionLog.route) {
                        PlaceholderScreen("Execution Log", "Tahap 10", "Live Execution Logger terpusat 12 channel, filter, copy, dan Export TXT.")
                    }
                    composable(NavRoute.Settings.route) {
                        PlaceholderScreen("Settings", "Tahap 11", "Pengaturan tema, Access Mode, Whitelist, Restore Manager, & Backup.")
                    }
                }
            }
        }
    }
}
