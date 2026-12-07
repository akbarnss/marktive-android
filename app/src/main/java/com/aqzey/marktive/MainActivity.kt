package com.aqzey.marktive

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aqzey.marktive.data.model.AppSettings
import com.aqzey.marktive.ui.screens.camera.CameraScreen
import com.aqzey.marktive.ui.screens.camera.CameraViewModel
import com.aqzey.marktive.ui.screens.editor.WatermarkEditorScreen
import com.aqzey.marktive.ui.screens.gallery.GalleryScreen
import com.aqzey.marktive.ui.screens.gallery.GalleryViewModel
import com.aqzey.marktive.ui.screens.onboarding.OnboardingScreen
import com.aqzey.marktive.ui.screens.projects.ProjectsScreen
import com.aqzey.marktive.ui.screens.projects.ProjectsViewModel
import com.aqzey.marktive.ui.screens.settings.SettingsScreen
import com.aqzey.marktive.ui.screens.settings.SettingsViewModel
import com.aqzey.marktive.ui.theme.MarktiveTheme
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as MarktiveApp

        setContent {
            val settings by app.settingsDataStore.settingsFlow.collectAsState(initial = AppSettings())
            val scope = rememberCoroutineScope()

            MarktiveTheme(themeMode = settings.themeMode) {
                if (!settings.onboardingCompleted) {
                    OnboardingScreen(
                        onComplete = {
                            scope.launch {
                                app.settingsDataStore.update { it.copy(onboardingCompleted = true) }
                            }
                        }
                    )
                } else {
                    val navController = rememberNavController()
                    val backStack by navController.currentBackStackEntryAsState()
                    val currentRoute = backStack?.destination?.route

                    val topTabs = listOf(
                        Triple("camera", R.string.nav_camera, Icons.Default.CameraAlt),
                        Triple("gallery", R.string.nav_gallery, Icons.Default.PhotoLibrary),
                        Triple("projects", R.string.nav_projects, Icons.Default.Folder),
                        Triple("settings", R.string.nav_settings, Icons.Default.Settings)
                    )

                    val showBottomBar = currentRoute in topTabs.map { it.first }

                    Scaffold(
                        bottomBar = {
                            if (showBottomBar) {
                                NavigationBar {
                                    topTabs.forEach { (route, labelRes, icon) ->
                                        NavigationBarItem(
                                            selected = currentRoute == route,
                                            onClick = {
                                                navController.navigate(route) {
                                                    popUpTo(navController.graph.findStartDestination().id) {
                                                        saveState = true
                                                    }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = { Icon(icon, contentDescription = stringResource(labelRes)) },
                                            label = { Text(stringResource(labelRes)) }
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = "camera",
                            modifier = Modifier.padding(innerPadding)
                        ) {
                            composable("camera") {
                                val vm: CameraViewModel = viewModel()
                                CameraScreen(
                                    viewModel = vm,
                                    onOpenGallery = { navController.navigate("gallery") },
                                    onOpenEditor = { tplId -> navController.navigate("editor/$tplId") }
                                )
                            }
                            composable("gallery") {
                                val vm: GalleryViewModel = viewModel()
                                GalleryScreen(viewModel = vm)
                            }
                            composable("projects") {
                                val vm: ProjectsViewModel = viewModel()
                                ProjectsScreen(viewModel = vm)
                            }
                            composable("settings") {
                                val vm: SettingsViewModel = viewModel()
                                SettingsScreen(viewModel = vm)
                            }
                            composable("editor/{templateId}") { entry ->
                                val tplId = entry.arguments?.getString("templateId") ?: "tpl_professional_timestamp"
                                WatermarkEditorScreen(
                                    templateId = tplId,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
