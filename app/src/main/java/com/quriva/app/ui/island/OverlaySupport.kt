package com.quriva.app.ui.island

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Helpers around the `SYSTEM_ALERT_WINDOW` special permission. It is not a
 * runtime permission: it can only be granted from Android settings.
 */
object OverlayPermission {
    fun canDraw(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun requestIntent(context: Context): Intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        "package:${context.packageName}".toUri()
    )

    /** Window type that works on every supported API level. */
    fun windowType(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    } else {
        @Suppress("DEPRECATION")
        WindowManager.LayoutParams.TYPE_PHONE
    }
}

/**
 * Tracks whether a Quriva activity is in the foreground, so the floating island
 * can step aside while the in-app island is already visible.
 */
object AppPresence {
    @Volatile
    var isForeground: Boolean = false
        private set

    private val listeners = CopyOnWriteArrayList<(Boolean) -> Unit>()

    fun addListener(listener: (Boolean) -> Unit) { listeners += listener }

    fun removeListener(listener: (Boolean) -> Unit) { listeners -= listener }

    fun update(foreground: Boolean) {
        if (isForeground == foreground) return
        isForeground = foreground
        listeners.forEach { it(foreground) }
    }
}
