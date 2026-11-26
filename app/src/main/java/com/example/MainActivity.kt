package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.CameraHudScreen
import com.example.ui.SettingsScreen
import com.example.ui.theme.VisionAiTheme
import com.example.viewmodel.VisionViewModel

const val ROUTE_CAMERA_HUD = "camera_hud"
const val ROUTE_SETTINGS = "settings"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            VisionAiTheme {
                val navController = rememberNavController()
                val visionViewModel: VisionViewModel = viewModel()
                val uiState by visionViewModel.uiState.collectAsStateWithLifecycle()

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_CAMERA_HUD
                ) {
                    composable(ROUTE_CAMERA_HUD) {
                        CameraHudScreen(
                            uiState = uiState,
                            viewModel = visionViewModel,
                            onOpenSettings = {
                                navController.navigate(ROUTE_SETTINGS) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            uiState = uiState,
                            viewModel = visionViewModel,
                            onNavigateBack = {
                                navController.popBackStack()
                            }
                        )
                    }
                }
            }
        }
    }
}
