package com.edubuddy.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.edubuddy.app.data.prefs.Settings
import com.edubuddy.app.data.prefs.ThemeMode
import com.edubuddy.app.ui.feature.lock.LockScreen
import com.edubuddy.app.ui.navigation.AppRoot
import com.edubuddy.app.ui.theme.EduBuddyTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

class MainActivity : FragmentActivity() {

    private val pendingRoute = MutableStateFlow<String?>(null)
    private val appLock get() = (application as EduBuddyApp).container.appLock

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        val container = (application as EduBuddyApp).container

        val settings = container.settings.settings
            .stateIn(lifecycleScope, SharingStarted.Eagerly, null)
        splash.setKeepOnScreenCondition { settings.value == null }

        // A recreated activity (rotation, theme change) still holds the intent that first opened it;
        // following it again would throw the user back to that screen.
        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            val s: Settings? by settings.collectAsStateWithLifecycle()
            val current = s ?: return@setContent
            val isLocked by appLock.locked.collectAsStateWithLifecycle()
            val dark = when (current.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
                )
                onDispose {}
            }
            LaunchedEffect(current.appLock) { hideFromRecents(current.appLock) }
            EduBuddyTheme(themeMode = current.themeMode, dynamicColor = current.dynamicColor) {
                if (isLocked && current.appLock) {
                    LockScreen(onUnlock = ::authenticate)
                } else {
                    key(current.onboarded) {
                        AppRoot(
                            onboarded = current.onboarded,
                            pendingRoute = pendingRoute,
                            consumeRoute = { pendingRoute.value = null },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        // Reopening from Recents replays the original intent; the user is resuming, not following a link.
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        intent.getStringExtra(EXTRA_ROUTE)?.let { pendingRoute.value = it }
    }

    override fun onStop() {
        super.onStop()
        appLock.onBackground()
    }

    override fun onStart() {
        super.onStart()
        appLock.onForeground()
    }

    /** With app lock on, keeps the app's contents out of the Recents thumbnail. */
    private fun hideFromRecents(hide: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setRecentsScreenshotEnabled(!hide)
        } else if (hide) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun authenticate() {
        val bm = BiometricManager.from(this)
        val authenticators = BIOMETRIC_WEAK or DEVICE_CREDENTIAL
        if (bm.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            // No screen lock set up on the device: nothing to verify against, so don't trap the user.
            appLock.unlock()
            return
        }
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                appLock.unlock()
            }
        })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock EduBuddy")
                .setSubtitle("Confirm it's you")
                .setAllowedAuthenticators(authenticators)
                .build()
        )
    }

    companion object {
        const val EXTRA_ROUTE = "route"
    }
}
