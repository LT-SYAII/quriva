package com.quriva.app.ui

import android.app.Application
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.core.graphics.drawable.toBitmap
import com.quriva.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "mdpi")
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@ConscryptMode(ConscryptMode.Mode.OFF)
class LauncherIconTest {
    @Test fun adaptiveIconsKeepTheOriginalFraming() {
        val app: Application = RuntimeEnvironment.getApplication()
        for (id in listOf(app.applicationInfo.icon, R.mipmap.ic_launcher_round)) {
            val icon = app.getDrawable(id) as AdaptiveIconDrawable
            assertEquals(72, icon.intrinsicWidth)
            assertEquals(72, icon.intrinsicHeight)
            assertLogoFraming(icon)
        }
    }

    private fun assertLogoFraming(icon: AdaptiveIconDrawable) {
        val foreground = icon.foreground.toBitmap()
        val themed = requireNotNull(icon.monochrome).toBitmap()
        for (image in listOf(foreground, themed)) {
            assertEquals(108, image.width)
            assertEquals(108, image.height)
        }
        val center = (foreground.width - 1) / 2.0
        val solidColumns = mutableSetOf<Int>()
        for (y in 0 until foreground.height) {
            for (x in 0 until foreground.width) {
                val alpha = Color.alpha(foreground.getPixel(x, y))
                assertEquals(alpha, Color.alpha(themed.getPixel(x, y)))
                if (alpha > 0) assertTrue("Outside the 66 dp safe circle: $x,$y", hypot(x - center, y - center) < 33)
                if (alpha >= 128) solidColumns.add(x)
            }
        }
        // The source logo spans 60% of the visible 72 dp; its detached dot is in the upper right.
        assertEquals(0.60, solidColumns.size / 72.0, 0.02)
        assertTrue("Missing dot above the logo", Color.alpha(foreground.getPixel(64, 34)) >= 128)
    }
}
