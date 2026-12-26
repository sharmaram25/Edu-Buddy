package com.edubuddy.app.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether the app is unlocked, held for the life of the process.
 *
 * It must not live in the activity: an activity is recreated on rotation and restored from Recents
 * after the process is killed, and either would forget that the app was still locked. A new process
 * always starts locked. Whether the lock applies at all is the user's `appLock` setting.
 */
class AppLock(private val elapsedRealtime: () -> Long, private val graceMs: Long = GRACE_MS) {
    private val _locked = MutableStateFlow(true)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    private var leftAt: Long? = null

    fun unlock() { _locked.value = false }

    fun onBackground() { leftAt = elapsedRealtime() }

    /** Re-locks after [graceMs] away, so picking a backup file or taking a call doesn't. */
    fun onForeground() {
        val left = leftAt ?: return
        leftAt = null
        if (elapsedRealtime() - left > graceMs) _locked.value = true
    }

    companion object { const val GRACE_MS = 60_000L }
}
