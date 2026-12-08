package com.quriva.app.ui.island

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.quriva.app.R
import com.quriva.app.data.formatDuration
import kotlin.math.abs
import kotlin.math.min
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
 *
 * The content is built from plain Android views on purpose: an overlay window
 * lives outside any Activity, so it must not depend on an Activity-managed
 * Compose lifecycle. Plain views keep the window cheap to inflate, update, and
 * tear down, and they cannot crash on a missing saved-state owner.
 */
internal class FloatingIslandWindow(
    private val context: Context,
    private val actions: FloatingIslandActions
) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val density = context.resources.displayMetrics.density

    private var root: FrameLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private var appearance = FloatingIslandAppearance(false, false, true, false, false)
    private var expandedRendered = false

    private var pill: LinearLayout? = null
    private var compactView: LinearLayout? = null
    private var expandedView: LinearLayout? = null
    private var statusIcon: ImageView? = null
    private var compactTitle: TextView? = null
    private var compactMeta: TextView? = null
    private var thumbProgress: ProgressBar? = null

    private var monogram: TextView? = null
    private var reciterName: TextView? = null
    private var expandedTitle: TextView? = null
    private var stateLabel: TextView? = null
    private var ayahLabel: TextView? = null
    private var mainProgress: ProgressBar? = null
    private var positionLabel: TextView? = null
    private var durationLabel: TextView? = null
    private var previousButton: ImageView? = null
    private var playPauseButton: ImageView? = null
    private var nextButton: ImageView? = null
    private var openButton: ImageView? = null
    private var downloadRow: LinearLayout? = null

    private var downRawX = 0f
    private var downRawY = 0f
    private var startX = 0
    private var startY = 0
    private var dragging = false

    val isShowing: Boolean get() = root != null

    fun show(
        appearance: FloatingIslandAppearance,
        initialX: Float?,
        initialY: Float?
    ): Boolean {
        if (root != null) return true
        if (!OverlayPermission.canDraw(context)) return false
        this.appearance = appearance
        this.expandedRendered = false

        val rootView = FrameLayout(context).apply {
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        buildPill(rootView)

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

        return try {
            windowManager.addView(rootView, layoutParams)
            root = rootView
            params = layoutParams
            attachTouchHandler(rootView)
            rootView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> clampToScreen() }
            rootView.post {
                val x = initialX?.let { (it * density).roundToInt() }
                val y = initialY?.let { (it * density).roundToInt() }
                if (x != null && y != null) {
                    layoutParams.x = x
                    layoutParams.y = y
                } else {
                    layoutParams.x = ((screenWidth() - rootView.width) / 2).coerceAtLeast(0)
                    layoutParams.y = dp(6)
                }
                clampToScreen()
            }
            true
        } catch (_: Throwable) {
            runCatching { windowManager.removeViewImmediate(rootView) }
            root = null
            params = null
            false
        }
    }

    fun render(state: FloatingIslandState) {
        val activity = state.activity ?: return
        val pill = pill ?: return

        if (state.expanded != expandedRendered) {
            expandedRendered = state.expanded
            val incoming = if (state.expanded) expandedView else compactView
            val outgoing = if (state.expanded) compactView else expandedView
            if (incoming != null && outgoing != null) {
                incoming.visibility = View.VISIBLE
                if (appearance.reduceMotion) {
                    incoming.alpha = 1f
                    outgoing.visibility = View.GONE
                } else {
                    incoming.alpha = 0f
                    incoming.animate().alpha(1f).setDuration(180).start()
                    outgoing.animate().alpha(0f).setDuration(90)
                        .withEndAction { outgoing.visibility = View.GONE }
                        .start()
                }
            }
            thumbProgress?.visibility = if (state.expanded) View.GONE else View.VISIBLE
            applyRadius(pill)
        }

        when (activity) {
            is IslandActivity.NowPlaying -> bindNowPlaying(activity)
            is IslandActivity.Downloading -> bindDownload(activity)
        }
        val content = contentColor
        statusIcon?.setColorFilter(content)
        playPauseButton?.setColorFilter(pillColor)
    }

    private fun bindNowPlaying(activity: IslandActivity.NowPlaying) {
        compactTitle?.text = activity.surahName
        compactMeta?.text = if (activity.buffering) "…" else formatDuration(activity.positionMs)
        statusIcon?.setImageResource(if (activity.playing) R.drawable.ic_pause else R.drawable.ic_play)
        thumbProgress?.progress = (activity.progress * 100).roundToInt()

        monogram?.text = monogramOf(activity.reciterName)
        reciterName?.text = activity.reciterName
        expandedTitle?.text = activity.surahName
        stateLabel?.text = when {
            activity.playing -> if (appearance.english) "Playing" else "Diputar"
            else -> if (appearance.english) "Paused" else "Dijeda"
        }
        ayahLabel?.text = if (activity.ayahNumber > 0) {
            if (appearance.english) {
                "Verse ${activity.ayahNumber} of ${activity.ayahCount}"
            } else {
                "Ayat ${activity.ayahNumber} dari ${activity.ayahCount}"
            }
        } else {
            if (appearance.english) "Surah recitation" else "Murottal surah"
        }
        mainProgress?.progress = (activity.progress * 100).roundToInt()
        positionLabel?.text = formatDuration(activity.positionMs)
        durationLabel?.text = formatDuration(activity.durationMs)
        playPauseButton?.setImageResource(if (activity.playing) R.drawable.ic_pause else R.drawable.ic_play)

        val canPrevious = activity.ayahNumber > 1
        previousButton?.isEnabled = canPrevious
        previousButton?.alpha = if (canPrevious) 1f else 0.35f
        val canNext = activity.ayahCount > 1 && activity.ayahNumber in 1 until activity.ayahCount
        nextButton?.isEnabled = canNext
        nextButton?.alpha = if (canNext) 1f else 0.35f

        previousButton?.visibility = View.VISIBLE
        playPauseButton?.visibility = View.VISIBLE
        nextButton?.visibility = View.VISIBLE
        openButton?.visibility = View.VISIBLE
        positionLabel?.visibility = View.VISIBLE
        durationLabel?.visibility = View.VISIBLE
        downloadRow?.visibility = View.GONE
    }

    private fun bindDownload(activity: IslandActivity.Downloading) {
        compactTitle?.text = activity.surahName
        compactMeta?.text = "${activity.progress}%"
        statusIcon?.setImageResource(R.drawable.ic_headphones)
        thumbProgress?.progress = activity.progress

        monogram?.text = monogramOf(activity.surahName)
        reciterName?.text = if (appearance.english) "Downloading audio" else "Mengunduh audio"
        expandedTitle?.text = activity.surahName
        stateLabel?.text = ""
        ayahLabel?.text = if (appearance.english) "Saving for offline" else "Menyimpan untuk offline"
        mainProgress?.progress = activity.progress

        previousButton?.visibility = View.GONE
        playPauseButton?.visibility = View.GONE
        nextButton?.visibility = View.GONE
        openButton?.visibility = View.GONE
        positionLabel?.visibility = View.GONE
        durationLabel?.visibility = View.GONE
        downloadRow?.visibility = View.VISIBLE
    }

    private fun buildPill(rootView: FrameLayout) {
        val dark = appearance.darkTheme
        val pillFill = if (dark) 0xFF17171A.toInt() else 0xFFF7F5EE.toInt()
        val content = if (dark) 0xFFF4F1EA.toInt() else 0xFF17171A.toInt()
        val compactWidth = min(dp(240), screenWidth() - dp(32))
        val expandedWidth = min(dp(340), screenWidth() - dp(32))

        val pillView = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = pillBackground(pillFill, content, 22f)
            elevation = dp(6).toFloat()
        }

        val compact = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(13), dp(9), dp(13), dp(9))
        }
        val status = icon(R.drawable.ic_play, content, 14)
        compact.addView(status)
        val title = label("", content, 13f, Typeface.create("sans-serif-medium", Typeface.NORMAL)).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(8), 0, 0, 0)
        }
        compact.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val meta = label("", content, 11f, Typeface.DEFAULT).apply {
            maxLines = 1
            setPadding(dp(8), 0, 0, 0)
        }
        compact.addView(meta)

        val expanded = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(13), dp(13), dp(6))
            visibility = View.GONE
            alpha = 0f
        }
        val header = row()
        val mono = label("", content, 15f, Typeface.create("sans-serif-medium", Typeface.BOLD)).apply {
            gravity = Gravity.CENTER
            setTextColor(pillFill)
            background = roundBackground(withAlpha(content, 0.14f), 12f)
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
        }
        header.addView(mono)
        val names = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(11), 0, 0, 0)
        }
        header.addView(names, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val reciter = label("", content, 13f, Typeface.create("sans-serif-medium", Typeface.NORMAL)).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val surahTitle = label("", content, 11f, Typeface.DEFAULT).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            alpha = 0.7f
        }
        names.addView(reciter)
        names.addView(surahTitle)
        val collapse = icon(R.drawable.ic_chevron_down, content, 16).apply {
            setOnClickListener { actions.onCollapse() }
        }
        header.addView(collapse)
        expanded.addView(header)

        val infoRow = row().apply { setPadding(0, dp(12), 0, 0) }
        val ayah = label("", content, 11f, Typeface.DEFAULT).apply { alpha = 0.7f }
        infoRow.addView(ayah, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val state = label("", content, 11f, Typeface.create("sans-serif-medium", Typeface.NORMAL))
        infoRow.addView(state)
        expanded.addView(infoRow)

        val progress = progressBar(content).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(3)
            ).apply { topMargin = dp(7) }
        }
        expanded.addView(progress)

        val timeRow = row().apply { setPadding(0, dp(3), 0, 0) }
        val position = label("", content, 10f, Typeface.DEFAULT).apply { alpha = 0.65f }
        val duration = label("", content, 10f, Typeface.DEFAULT).apply { alpha = 0.65f }
        timeRow.addView(position, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        timeRow.addView(duration)
        expanded.addView(timeRow)

        val controls = row().apply { setPadding(0, dp(4), 0, 0) }
        val prev = icon(R.drawable.ic_skip_previous, content, 22).apply {
            setPadding(dp(6), dp(6), dp(6), dp(6))
            setOnClickListener { actions.onPrevious() }
        }
        controls.addView(prev)
        val play = icon(R.drawable.ic_play, pillFill, 16).apply {
            background = circleBackground(content)
            setPadding(dp(9), dp(9), dp(9), dp(9))
            setOnClickListener { actions.onPlayPause() }
        }
        controls.addView(
            play,
            LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                marginStart = dp(6)
                marginEnd = dp(6)
            }
        )
        val next = icon(R.drawable.ic_skip_next, content, 22).apply {
            setPadding(dp(6), dp(6), dp(6), dp(6))
            setOnClickListener { actions.onNext() }
        }
        controls.addView(next)
        controls.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        val open = icon(R.drawable.ic_arrow_forward, content, 18).apply {
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setOnClickListener { actions.onOpenApp() }
        }
        controls.addView(open)
        expanded.addView(controls)

        val downloadControls = row().apply {
            setPadding(0, dp(4), 0, 0)
            visibility = View.GONE
        }
        val cancel = label(
            if (appearance.english) "Cancel" else "Batalkan",
            content, 11f, Typeface.create("sans-serif-medium", Typeface.NORMAL)
        ).apply {
            setPadding(0, dp(10), dp(10), dp(10))
            setOnClickListener { actions.onCancelDownload() }
        }
        downloadControls.addView(cancel)
        downloadControls.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        val openDownloads = label(
            if (appearance.english) "View downloads" else "Lihat unduhan",
            content, 11f, Typeface.create("sans-serif-medium", Typeface.NORMAL)
        ).apply {
            setPadding(dp(10), dp(10), 0, dp(10))
            setOnClickListener { actions.onOpenDownloads() }
        }
        downloadControls.addView(openDownloads)
        expanded.addView(downloadControls)

        val thumb = progressBar(content).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(2)
            )
        }

        pillView.addView(
            compact,
            LinearLayout.LayoutParams(compactWidth, LinearLayout.LayoutParams.WRAP_CONTENT)
        )
        pillView.addView(
            expanded,
            LinearLayout.LayoutParams(expandedWidth, LinearLayout.LayoutParams.WRAP_CONTENT)
        )
        pillView.addView(
            thumb,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(2))
        )
        rootView.addView(
            pillView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )

        pill = pillView
        compactView = compact
        expandedView = expanded
        statusIcon = status
        compactTitle = title
        compactMeta = meta
        thumbProgress = thumb
        monogram = mono
        reciterName = reciter
        expandedTitle = surahTitle
        stateLabel = state
        ayahLabel = ayah
        mainProgress = progress
        positionLabel = position
        durationLabel = duration
        previousButton = prev
        playPauseButton = play
        nextButton = next
        openButton = open
        downloadRow = downloadControls
    }

    private fun applyRadius(pill: LinearLayout) {
        val dark = appearance.darkTheme
        val pillFill = if (dark) 0xFF17171A.toInt() else 0xFFF7F5EE.toInt()
        val content = if (dark) 0xFFF4F1EA.toInt() else 0xFF17171A.toInt()
        pill.background = pillBackground(pillFill, content, if (expandedRendered) 26f else 22f)
    }

    private fun attachTouchHandler(view: View) {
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
        if (root == null) return
        val x = layout.x.coerceIn(0, maxX())
        val y = layout.y.coerceIn(0, maxY())
        if (x != layout.x || y != layout.y) {
            layout.x = x
            layout.y = y
            safeUpdate(layout)
        }
    }

    private fun safeUpdate(layout: WindowManager.LayoutParams) {
        val view = root ?: return
        try {
            windowManager.updateViewLayout(view, layout)
        } catch (_: Throwable) {
            // The window may already be gone (permission revoked, display removed).
        }
    }

    /** Gently snap back to the horizontal center or the top edge when close. */
    private fun snapToReasonablePosition(layout: WindowManager.LayoutParams) {
        val view = root ?: return
        val centerX = ((screenWidth() - view.width) / 2).coerceAtLeast(0)
        if (abs(layout.x - centerX) <= (16 * density).toInt()) layout.x = centerX
        if (layout.y <= (12 * density).toInt()) layout.y = 0
        safeUpdate(layout)
    }

    fun hide() {
        val view = root ?: return
        root = null
        params = null
        pill = null
        compactView = null
        expandedView = null
        try {
            windowManager.removeViewImmediate(view)
        } catch (_: Throwable) {
            // Already detached or the permission was revoked.
        }
    }

    fun onConfigurationChanged() {
        root?.post { clampToScreen() }
    }

    private fun maxX(): Int = (screenWidth() - (root?.width ?: 0)).coerceAtLeast(0)

    private fun maxY(): Int = (screenHeight() - (root?.height ?: 0)).coerceAtLeast(0)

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

    private val contentColor: Int
        get() = if (appearance.darkTheme) 0xFFF4F1EA.toInt() else 0xFF17171A.toInt()

    private val pillColor: Int
        get() = if (appearance.darkTheme) 0xFF17171A.toInt() else 0xFFF7F5EE.toInt()

    private fun dp(value: Int): Int = (value * density).roundToInt()

    private fun row() = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun label(text: String, color: Int, sizeSp: Float, typeface: Typeface): TextView =
        TextView(context).apply {
            this.text = text
            setTextColor(color)
            textSize = sizeSp
            this.typeface = typeface
            includeFontPadding = false
        }

    private fun icon(res: Int, color: Int, sizeDp: Int): ImageView =
        ImageView(context).apply {
            setImageResource(res)
            setColorFilter(color)
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
            scaleType = ImageView.ScaleType.FIT_CENTER
        }

    private fun progressBar(color: Int): ProgressBar =
        ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressTintList = ColorStateList.valueOf(color)
            progressBackgroundTintList = ColorStateList.valueOf(withAlpha(color, 0.2f))
        }

    private fun pillBackground(fill: Int, content: Int, radiusDp: Float): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp.toInt()).toFloat()
            setColor(fill)
            setStroke(dp(1).coerceAtLeast(1), withAlpha(content, 0.12f))
        }

    private fun roundBackground(fill: Int, radiusDp: Float): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp.toInt()).toFloat()
            setColor(fill)
        }

    private fun circleBackground(fill: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(fill)
        }

    private fun withAlpha(color: Int, alpha: Float): Int =
        Color.argb(
            (alpha.coerceIn(0f, 1f) * 255).roundToInt(),
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )

    private fun monogramOf(name: String): String {
        val words = name.trim().split(' ', '-', '_').filter { it.isNotBlank() }
        if (words.isEmpty()) return "Q"
        if (words.size == 1) return words.first().take(2).uppercase()
        return (words[0].take(1) + words[1].take(1)).uppercase()
    }
}
