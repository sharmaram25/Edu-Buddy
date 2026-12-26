package com.edubuddy.app

import android.hardware.biometrics.BiometricManager
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowBiometricManager
import org.robolectric.annotation.Config

/** Rotating the phone on the lock screen used to open the app without a fingerprint. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class AppLockFlowTest {
    @get:Rule val rule = createEmptyComposeRule()

    private fun shows(text: String) = rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    @Test fun recreatingTheActivityKeepsItLocked() {
        val app = ApplicationProvider.getApplicationContext<EduBuddyApp>()
        // A secure device, so the lock screen really asks instead of letting the user straight in.
        Shadow.extract<ShadowBiometricManager>(app.getSystemService(BiometricManager::class.java)).setCanAuthenticate(true)
        runBlocking { app.container.settings.update { it.copy(onboarded = true, appLock = true) } }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            rule.waitUntil(15_000) { shows("EduBuddy is locked") }
            scenario.recreate()
            rule.waitUntil(15_000) { shows("EduBuddy is locked") }
            assertTrue(app.container.appLock.locked.value)

            app.container.appLock.unlock()
            rule.waitUntil(15_000) { shows("Due soon") }
        }
    }
}
