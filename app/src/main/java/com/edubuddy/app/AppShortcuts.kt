package com.edubuddy.app

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.edubuddy.app.ui.navigation.DeepLink

/** Launcher shortcuts, shown when the app icon is long-pressed. */
object AppShortcuts {
    /** Safe to call on every start: publishing the same ids replaces them. */
    fun publish(context: Context) {
        val shortcuts = listOf(
            shortcut(context, DeepLink.NEW_TASK, "New task", R.drawable.ic_shortcut_task),
            shortcut(context, DeepLink.NEW_EXPENSE, "Add expense", R.drawable.ic_shortcut_expense),
            shortcut(context, DeepLink.FOCUS, "Start focus", R.drawable.ic_shortcut_focus),
        )
        // Some launchers reject shortcuts or rate-limit them; the app works the same without.
        runCatching { ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts) }
    }

    private fun shortcut(context: Context, route: String, label: String, icon: Int): ShortcutInfoCompat =
        ShortcutInfoCompat.Builder(context, route)
            .setShortLabel(label)
            .setIcon(IconCompat.createWithResource(context, icon))
            .setIntent(
                Intent(context, MainActivity::class.java)
                    .setAction(Intent.ACTION_VIEW)
                    .putExtra(MainActivity.EXTRA_ROUTE, route)
            )
            .build()
}
