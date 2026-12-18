package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.util.CrashLogStore
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30, 31, 33])
class MainActivityLaunchTest {

    @Before
    fun clearCrashLog() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        CrashLogStore.clear(context)
    }

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivity_launchesWithoutCrash() {
        composeRule.waitForIdle()
        composeRule.onNodeWithText("CredPix", substring = true).assertExists()
    }

    @Test
    fun crashLogStore_persistsAndClearsReport() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        CrashLogStore.save(context, "main", IllegalStateException("Synthetic A32 test error"))
        val saved = CrashLogStore.read(context)
        assert(saved != null && saved.contains("Synthetic A32 test error"))
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        assert(controller.get() != null)
        CrashLogStore.clear(context)
        assert(CrashLogStore.read(context) == null)
    }
}
