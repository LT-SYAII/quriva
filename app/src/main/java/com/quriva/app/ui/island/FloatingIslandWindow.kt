package com.quriva.app.ui.island

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import com.quriva.app.R
import com.quriva.app.data.QariCatalogStore
import com.quriva.app.ui.AppText
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.LocalReduceMotion
import com.quriva.app.ui.components.LocalReduceTransparency
import com.quriva.app.ui.components.QariPortrait
import com.quriva.app.ui.theme.QurivaTheme
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Visual configuration for the overlay. Snapshot taken when the window is
 * shown, so a theme or language change applies the next time it appears.
 */
internal data class FloatingIslandAppearance(
    val english: Boolean,
    val reduceMotion: Boolean,
    val darkTheme: Boolean,
    val highContrast: Boolean,
    val largeText: Boolean
)

/** Callbacks from the floating UI back into [FloatingIslandController]. */
internal interface FloatingIslandActions {
    fun onEmptyTap()
    fun onCollapse()
    fun onPlayPause()
    fun onPrevious()
    fun onNext()
    fun onOpenApp()
    fun onOpenDownloads()
    fun onCancelDownload()
    fun onPositionChanged(xDp: Float, yDp: Float)
}

/**
 * Owns the WindowManager window that renders the floating island above other
 * apps. Positions are kept in pixels while visible and persisted as dp.
 */
internal class FloatingIslandWindow(
    private val context: Context,
    private val actions: FloatingIslandActions
) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val density = context.resources.displayMetrics.density
    private var composeView: ComposeView? = null
    private var params: WindowManager.LayoutParams? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null

    private var downRawX = 0f
    private var downRawY = 0f
    private var startX = 0
    private var startY = 0
    private var dragging = false

    val isShowing: Boolean get() = composeView != null

    fun show(
        state: StateFlow<FloatingIslandState>,
        appearance: FloatingIslandAppearance,
        initialX: Float?,
        initialY: Float?
    ) {
        if (composeView != null) return
        if (!OverlayPermission.canDraw(context)) return

        val owner = OverlayLifecycleOwner()
        owner.create()
        val view = ComposeView(context).apply {
            setViewTreeLifecycleOwner(owner)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val islandState by state.collectAsState()
                val appText = remember(appearance.english) { AppText(appearance.english) }
                QurivaTheme(
                    darkTheme = appearance.darkTheme,
                    highContrast = appearance.highContrast,
                    largeText = appearance.largeText
                ) {
                    CompositionLocalProvider(
                        LocalAppText provides appText,
                        LocalReduceMotion provides appearance.reduceMotion,
                        LocalReduceTransparency provides appearance.highContrast
                    ) {
                        FloatingIslandContent(state = islandState, actions = actions)
                    }
                }
            }
        }
        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            OverlayPermission.windowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }

        try {
            windowManager.addView(view, layoutParams)
        } catch (_: Throwable) {
            owner.destroy()
            return
        }
        composeView = view
        params = layoutParams
        lifecycleOwner = owner
        owner.start()
        owner.resume()

        attachTouchHandler(view)
        view.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> clampToScreen() }
        view.post {
            val x = initialX?.let { (it * density).roundToInt() }
            val y = initialY?.let { (it * density).roundToInt() }
            if (x != null && y != null) {
                layoutParams.x = x
                layoutParams.y = y
            } else {
                layoutParams.x = ((screenWidth() - view.width) / 2).coerceAtLeast(0)
                layoutParams.y = (8 * density).roundToInt()
            }
            clampToScreen()
        }
    }

    fun hide() {
        val view = composeView ?: return
        composeView = null
        params = null
        try {
            windowManager.removeViewImmediate(view)
        } catch (_: Throwable) {
            // Already detached or the permission was revoked.
        }
        lifecycleOwner?.destroy()
        lifecycleOwner = null
    }

    fun onConfigurationChanged() {
        if (composeView == null) return
        composeView?.post { clampToScreen() }
    }

    private fun attachTouchHandler(view: ComposeView) {
        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        view.setOnClickListener { actions.onEmptyTap() }
        view.setOnTouchListener { _, event ->
            val layout = params ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = layout.x
                    startY = layout.y
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) dragging = true
                    if (dragging) {
                        layout.x = (startX + dx).roundToInt().coerceIn(0, maxX())
                        layout.y = (startY + dy).roundToInt().coerceIn(0, maxY())
                        safeUpdate(layout)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (dragging) {
                        snapToReasonablePosition(layout)
                        actions.onPositionChanged(layout.x / density, layout.y / density)
                    } else {
                        view.performClick()
                    }
                    dragging = false
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    if (dragging) actions.onPositionChanged(layout.x / density, layout.y / density)
                    dragging = false
                    true
                }
                else -> false
            }
        }
    }

    private fun clampToScreen() {
        val layout = params ?: return
        if (composeView == null) return
        val x = layout.x.coerceIn(0, maxX())
        val y = layout.y.coerceIn(0, maxY())
        if (x != layout.x || y != layout.y) {
            layout.x = x
            layout.y = y
            safeUpdate(layout)
        }
    }

    private fun safeUpdate(layout: WindowManager.LayoutParams) {
        val view = composeView ?: return
        try {
            windowManager.updateViewLayout(view, layout)
        } catch (_: Throwable) {
            // The window may already be gone (permission revoked, display removed).
        }
    }

    /** Gently snap back to the horizontal center or the top edge when close. */
    private fun snapToReasonablePosition(layout: WindowManager.LayoutParams) {
        val view = composeView ?: return
        val centerX = ((screenWidth() - view.width) / 2).coerceAtLeast(0)
        if (abs(layout.x - centerX) <= (16 * density).toInt()) layout.x = centerX
        if (layout.y <= (12 * density).toInt()) layout.y = 0
        safeUpdate(layout)
    }

    private fun maxX(): Int = (screenWidth() - (composeView?.width ?: 0)).coerceAtLeast(0)

    private fun maxY(): Int = (screenHeight() - (composeView?.height ?: 0)).coerceAtLeast(0)

    private fun screenWidth(): Int = screenSize().x

    private fun screenHeight(): Int = screenSize().y

    private fun screenSize(): android.graphics.Point =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            android.graphics.Point(bounds.width(), bounds.height())
        } else {
            @Suppress("DEPRECATION")
            android.graphics.Point().also { windowManager.defaultDisplay.getSize(it) }
        }
}

/**
 * Minimal lifecycle so a ComposeView works inside a service window.
 */
private class OverlayLifecycleOwner : LifecycleOwner {
    private val registry = LifecycleRegistry(this)

    override val lifecycle: Lifecycle get() = registry

    fun create() = registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

    fun start() = registry.handleLifecycleEvent(Lifecycle.Event.ON_START)

    fun resume() = registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

    fun destroy() {
        if (registry.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        }
        if (registry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }
}

@Composable
private fun FloatingIslandContent(
    state: FloatingIslandState,
    actions: FloatingIslandActions
) {
    val activity = state.activity ?: return
    val text = LocalAppText.current
    val colors = MaterialTheme.colorScheme
    val reduceMotion = LocalReduceMotion.current
    val radius by animateDpAsState(
        targetValue = if (state.expanded) 26.dp else 22.dp,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.75f, stiffness = 500f),
        label = "floatingRadius"
    )
    Surface(
        shape = RoundedCornerShape(radius),
        color = colors.onBackground,
        contentColor = colors.background,
        border = BorderStroke(1.dp, colors.background.copy(alpha = 0.14f)),
        modifier = Modifier
            .padding(2.dp)
            .animateContentSize(
                animationSpec = if (reduceMotion) snap()
                else spring(dampingRatio = 0.75f, stiffness = 500f)
            )
    ) {
        if (state.expanded) {
            ExpandedFloatingContent(activity = activity, actions = actions)
        } else {
            CompactFloatingContent(activity = activity)
        }
    }
}

@Composable
private fun CompactFloatingContent(activity: IslandActivity) {
    val text = LocalAppText.current
    val colors = MaterialTheme.colorScheme
    when (activity) {
        is IslandActivity.NowPlaying -> Column {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_headphones),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = activity.surahName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 150.dp)
                )
                if (activity.ayahNumber > 0) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${activity.ayahNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.background.copy(alpha = 0.6f)
                    )
                }
                Spacer(Modifier.width(10.dp))
                if (activity.buffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.5.dp,
                        color = colors.background
                    )
                } else {
                    Icon(
                        painter = painterResource(
                            if (activity.playing) R.drawable.ic_pause else R.drawable.ic_play
                        ),
                        contentDescription = text.s("Sedang diputar", "Now playing"),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            FloatingProgress(activity.progress)
        }
        is IslandActivity.Downloading -> Column {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_headphones),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = activity.surahName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 150.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text("${activity.progress}%", style = MaterialTheme.typography.labelSmall)
            }
            FloatingProgress(activity.progress / 100f)
        }
    }
}

@Composable
private fun FloatingProgress(progress: Float) {
    val colors = MaterialTheme.colorScheme
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(2.dp),
        color = colors.background,
        trackColor = colors.background.copy(alpha = 0.2f)
    )
}

@Composable
private fun ExpandedFloatingContent(activity: IslandActivity, actions: FloatingIslandActions) {
    val text = LocalAppText.current
    val colors = MaterialTheme.colorScheme
    when (activity) {
        is IslandActivity.NowPlaying -> Column(
            Modifier.widthIn(min = 300.dp, max = 340.dp).padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val catalog by QariCatalogStore.state.collectAsState()
                val portrait = catalog?.findByPlaybackId(activity.reciterId)?.qari?.portraitUrl
                    ?: catalog?.findByLegacyReciterId(activity.reciterId)?.qari?.portraitUrl
                QariPortrait(
                    name = activity.reciterName,
                    portraitUrl = portrait,
                    size = 42.dp,
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = activity.reciterName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activity.surahName,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.background.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = actions::onCollapse, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_down),
                        contentDescription = text.s("Kecilkan", "Collapse"),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (activity.ayahNumber > 0) {
                        text.s(
                            "Ayat ${activity.ayahNumber} dari ${activity.ayahCount}",
                            "Verse ${activity.ayahNumber} of ${activity.ayahCount}"
                        )
                    } else {
                        text.s("Murottal surah", "Surah recitation")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.background.copy(alpha = 0.7f)
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (activity.playing) text.s("Diputar", "Playing") else text.s("Dijeda", "Paused"),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { activity.progress },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = colors.background,
                trackColor = colors.background.copy(alpha = 0.2f)
            )
            Row(Modifier.fillMaxWidth()) {
                Text(
                    text = com.quriva.app.data.formatDuration(activity.positionMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.background.copy(alpha = 0.65f)
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = com.quriva.app.data.formatDuration(activity.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.background.copy(alpha = 0.65f)
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = actions::onPrevious, enabled = activity.ayahNumber > 1) {
                    Icon(
                        painter = painterResource(R.drawable.ic_skip_previous),
                        contentDescription = text.s("Sebelumnya", "Previous"),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Surface(
                    onClick = actions::onPlayPause,
                    shape = CircleShape,
                    color = colors.background,
                    contentColor = colors.onBackground,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(
                                if (activity.playing) R.drawable.ic_pause else R.drawable.ic_play
                            ),
                            contentDescription = if (activity.playing) {
                                text.s("Jeda", "Pause")
                            } else {
                                text.s("Putar", "Play")
                            },
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                IconButton(
                    onClick = actions::onNext,
                    enabled = activity.ayahCount > 1 && activity.ayahNumber in 1 until activity.ayahCount
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_skip_next),
                        contentDescription = text.s("Berikutnya", "Next"),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = actions::onOpenApp,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.background)
                ) {
                    Text(text.s("Buka", "Open"))
                }
            }
        }
        is IslandActivity.Downloading -> Column(
            Modifier.widthIn(min = 300.dp, max = 340.dp).padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(38.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_headphones),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = activity.surahName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = text.s("Mengunduh audio…", "Downloading audio…"),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.background.copy(alpha = 0.7f)
                    )
                }
                Text(
                    text = "${activity.progress}%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = actions::onCollapse, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_down),
                        contentDescription = text.s("Kecilkan", "Collapse"),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { activity.progress / 100f },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = colors.background,
                trackColor = colors.background.copy(alpha = 0.2f)
            )
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = actions::onCancelDownload,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.background.copy(alpha = 0.7f))
                ) {
                    Text(text.s("Batalkan", "Cancel"))
                }
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = actions::onOpenDownloads,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.background)
                ) {
                    Text(text.s("Lihat unduhan", "View downloads"))
                }
            }
        }
    }
}
