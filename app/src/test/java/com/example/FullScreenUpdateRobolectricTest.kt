package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.example.data.model.AppUpdateInfo
import com.example.ui.settings.FullScreenUpdateScreen
import com.example.ui.theme.SprintCircleTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FullScreenUpdateRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun optionalUpdate_showsFullScreenAndDismissButton() {
        val info = AppUpdateInfo(
            latestVersionCode = 99,
            latestVersionName = "2.0.0",
            apkUrl = "https://github.com/vijaytn-in008/sprintCircle-accountability_app/releases/latest",
            releaseNotes = "Offline login fix & circle chat",
            forceUpdate = false
        )
        composeRule.setContent {
            SprintCircleTheme {
                FullScreenUpdateScreen(updateInfo = info, onDownloadUpdate = {}, onDismiss = {})
            }
        }
        composeRule.onNodeWithTag("full_screen_update_screen").assertIsDisplayed()
        composeRule.onNodeWithText("New version available").assertIsDisplayed()
        composeRule.onNodeWithText("Offline login fix & circle chat").assertIsDisplayed()
        composeRule.onNodeWithTag("app_update_download_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("app_update_later_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun forcedUpdate_hidesDismissButton() {
        val info = AppUpdateInfo(
            latestVersionCode = 99,
            latestVersionName = "2.0.0",
            apkUrl = "https://github.com/vijaytn-in008/sprintCircle-accountability_app/releases/latest",
            releaseNotes = "Critical security update",
            forceUpdate = true
        )
        composeRule.setContent {
            SprintCircleTheme {
                FullScreenUpdateScreen(updateInfo = info, onDownloadUpdate = {}, onDismiss = {})
            }
        }
        composeRule.onNodeWithText("Update required").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("app_update_download_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("app_update_later_button").assertDoesNotExist()
    }
}
