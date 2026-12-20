package com.example

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.StudioSettingsManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityPrivacyFlowTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Test
    fun accepting_privacy_policy_opens_app_in_same_activity_without_restarting() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        StudioSettingsManager.getInstance(app).hasAcceptedPrivacyPolicy = false

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeRule.waitForIdle()

            // Scroll to bottom and accept on the first-open privacy policy gate
            val acceptNode = composeRule.onNodeWithTag("privacy_accept_button")
            acceptNode.assertIsDisplayed()
            acceptNode.assertIsNotEnabled()

            composeRule.onNodeWithTag("privacy_policy_end_marker").performScrollTo()
            composeRule.waitForIdle()

            acceptNode.assertIsEnabled()
            acceptNode.performClick()
            composeRule.waitForIdle()

            assertTrue(StudioSettingsManager.getInstance(app).hasAcceptedPrivacyPolicy)
            composeRule.onNodeWithTag("privacy_accept_button").assertDoesNotExist()
            composeRule.onNodeWithTag("launch_editor_boot_button").assertDoesNotExist()
            scenario.onActivity { activity ->
                assertFalse("MainActivity should not finish after accepting", activity.isFinishing)
                assertFalse("MainActivity should not be destroyed after accepting", activity.isDestroyed)
            }
        }
    }
}
