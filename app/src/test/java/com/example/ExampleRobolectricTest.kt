package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected Spotycraft app_name", appName == "Spotycraft")
  }

  @Test
  fun `main activity launches directly to home screen without login`() {
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.onNodeWithTag("home_profile_avatar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_publish_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tab_home").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tab_explore").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tab_library").assertIsDisplayed()
  }

  @Test
  fun `playback service initializes and binds cleanly`() {
    val controller = org.robolectric.Robolectric.buildService(com.example.player.SonoraPlaybackService::class.java)
      .create()
    val service = controller.get()
    val binder = service.onBind(null)
    assertTrue("Expected LocalBinder from SonoraPlaybackService", binder is com.example.player.SonoraPlaybackService.LocalBinder)
    controller.destroy()
  }
}
