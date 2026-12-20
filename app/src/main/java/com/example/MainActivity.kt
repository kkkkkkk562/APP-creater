package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.ui.StudioScreen
import com.example.ui.StudioViewModel
import com.example.ui.components.CodeBootSplashScreen
import com.example.ui.components.PrivacyPolicyScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.StudioDarkBg

class MainActivity : ComponentActivity() {

    private val viewModel: StudioViewModel by viewModels()

    private enum class RootDestination {
        PRIVACY_POLICY,
        BOOT_SPLASH,
        STUDIO
    }

    private fun closeAppOnPrivacyRejection() {
        try {
            finishAndRemoveTask()
        } catch (_: Throwable) {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            enableEdgeToEdge()
        } catch (_: Throwable) {}

        setContent {
            MyApplicationTheme(darkTheme = true) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = StudioDarkBg
                ) {
                    val state by viewModel.uiState.collectAsState()
                    val destination = when {
                        !state.hasAcceptedPrivacyPolicy -> RootDestination.PRIVACY_POLICY
                        state.showBootSplashScreen -> RootDestination.BOOT_SPLASH
                        else -> RootDestination.STUDIO
                    }

                    AnimatedContent(
                        targetState = destination,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(250))
                        },
                        label = "root_destination_transition"
                    ) { target ->
                        when (target) {
                            RootDestination.PRIVACY_POLICY -> {
                                PrivacyPolicyScreen(
                                    onAccept = { viewModel.acceptPrivacyPolicy() },
                                    onReject = { closeAppOnPrivacyRejection() }
                                )
                            }
                            RootDestination.BOOT_SPLASH -> {
                                CodeBootSplashScreen(
                                    onFinishBoot = { viewModel.setBootSplashScreenOpen(false) },
                                    onOpenSavedProjects = {
                                        viewModel.setBootSplashScreenOpen(false)
                                        viewModel.setSavedProjectsDialogOpen(true)
                                    },
                                    onOpenNewProject = {
                                        viewModel.setBootSplashScreenOpen(false)
                                        viewModel.setNewProjectWizardOpen(true)
                                    }
                                )
                            }
                            RootDestination.STUDIO -> {
                                StudioScreen(viewModel = viewModel)
                            }
                        }
                    }
                }
            }
        }
    }
}
