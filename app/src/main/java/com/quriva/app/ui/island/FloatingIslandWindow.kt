package com.quriva.app.ui.island

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.animation.doOnEnd
import coil.load
import com.quriva.app.R
import com.quriva.app.data.QariCatalogStore
import com.quriva.app.data.formatDuration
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
}

/**
 * Owns the WindowManager window that renders the floating island above other
 * apps, pinned to the top center of the screen.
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
    private var appearance = FloatingIslandAppearance(false, false, true, false, false)
    private var expandedRendered = false
    private var morphAnimator: ValueAnimator? = null

    private var pill: LinearLayout? = null
    private var compactView: LinearLayout? = null
    private var expandedView: LinearLayout? = null
    private var statusIcon: ImageView? = null
    private var compactTitle: TextView? = null
    private var compactMeta: TextView? = null
    private var thumbProgress: ProgressBar? = null

    private var portrait: ImageView? = null
    private var loadedPortraitUrl: String? = null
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

    val isShowing: Boolean get() = root != null

    fun show(appearance: FloatingIslandAppearance): Boolean {
        if (root != null) return true
        if (!OverlayPermission.canDraw(context)) return false
        this.appearance = appearance
        this.expandedRendered = false
        this.loadedPortraitUrl = null

        val rootView = FrameLayout(context).apply {
            setPadding(dp(4), dp(4), dp(4), dp(4))
            clipChildren = true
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
            // Pinned to the top center: as the pill morphs, the window stays
            // symmetrical around the middle of the screen.
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = dp(6)
        }

        return try {
            windowManager.addView(rootView, layoutParams)
            root = rootView
            rootView.setOnClickListener { actions.onEmptyTap() }
            playAppearAnimation()
            true
        } catch (_: Throwable) {
            runCatching { windowManager.removeViewImmediate(rootView) }
            root = null
            false
        }
    }

    fun render(state: FloatingIslandState) {
        val activity = state.activity ?: return
        if (pill == null) return

        if (state.expanded != expandedRendered) {
            expandedRendered = state.expanded
            transitionTo(state.expanded)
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
        thumbProgress?.setProgress((activity.progress * 100).roundToInt(), true)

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
        mainProgress?.setProgress((activity.progress * 100).roundToInt(), true)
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

        val portraitUrl = QariCatalogStore.findByPlaybackId(activity.reciterId)?.qari?.portraitUrl
            ?: QariCatalogStore.current()?.findByLegacyReciterId(activity.reciterId)?.qari?.portraitUrl
        if (portraitUrl != loadedPortraitUrl) {
            loadedPortraitUrl = portraitUrl
            val view = portrait
            if (view != null) {
                if (portraitUrl.isNullOrBlank()) view.setImageDrawable(null) else view.load(portraitUrl)
            }
        }
    }

    private fun bindDownload(activity: IslandActivity.Downloading) {
        compactTitle?.text = activity.surahName
        compactMeta?.text = "${activity.progress}%"
        statusIcon?.setImageResource(R.drawable.ic_headphones)
        thumbProgress?.setProgress(activity.progress, true)

        if (loadedPortraitUrl != null) {
            loadedPortraitUrl = null
            portrait?.setImageDrawable(null)
        }
        monogram?.text = monogramOf(activity.surahName)
        reciterName?.text = if (appearance.english) "Downloading audio" else "Mengunduh audio"
        expandedTitle?.text = activity.surahName
        stateLabel?.text = ""
        ayahLabel?.text = if (appearance.english) "Saving for offline" else "Menyimpan untuk offline"
        mainProgress?.setProgress(activity.progress, true)

        previousButton?.visibility = View.GONE
        playPauseButton?.visibility = View.GONE
        nextButton?.visibility = View.GONE
        openButton?.visibility = View.GONE
        positionLabel?.visibility = View.GONE
        durationLabel?.visibility = View.GONE
        downloadRow?.visibility = View.VISIBLE
    }

    /**
     * Morphs the pill between compact and expanded: the bounds and corner
     * radius animate while the incoming content pops in with a light spring.
     */
    private fun transitionTo(expand: Boolean) {
        val pill = pill ?: return
        val incoming = (if (expand) expandedView else compactView) ?: return
        val outgoing = (if (expand) compactView else expandedView) ?: return

        morphAnimator?.cancel()
        thumbProgress?.visibility = if (expand) View.GONE else View.VISIBLE

        incoming.visibility = View.VISIBLE
        incoming.alpha = 0f

        val animate = !appearance.reduceMotion && pill.width > 0
        if (!animate) {
            outgoing.visibility = View.GONE
            incoming.alpha = 1f
            applyRadius(expand)
            return
        }

        val startWidth = pill.width
        val startHeight = pill.height
        outgoing.visibility = View.GONE
        pill.measure(
            View.MeasureSpec.makeMeasureSpec(screenWidth() - dp(8), View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(screenHeight(), View.MeasureSpec.AT_MOST)
        )
        val endWidth = pill.measuredWidth
        val endHeight = pill.measuredHeight
        outgoing.visibility = View.VISIBLE

        val layout = pill.layoutParams
        layout.width = startWidth
        layout.height = startHeight
        pill.layoutParams = layout

        incoming.scaleX = 0.86f
        incoming.scaleY = 0.86f
        incoming.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setInterpolator(OvershootInterpolator(1.8f))
            .setDuration(380)
            .start()

        val startRadius = if (expand) 22f else 26f
        val endRadius = if (expand) 26f else 22f
        morphAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 320
            interpolator = DecelerateInterpolator(1.8f)
            addUpdateListener { animator ->
                val fraction = animator.animatedFraction
                val current = pill.layoutParams
                current.width = (startWidth + (endWidth - startWidth) * fraction).roundToInt()
                current.height = (startHeight + (endHeight - startHeight) * fraction).roundToInt()
                pill.layoutParams = current
                incoming.alpha = fraction
                outgoing.alpha = 1f - fraction
                (pill.background as? GradientDrawable)?.cornerRadius =
                    dp((startRadius + (endRadius - startRadius) * fraction).roundToInt()).toFloat()
            }
            doOnEnd {
                outgoing.visibility = View.GONE
                outgoing.alpha = 1f
                incoming.alpha = 1f
                val finalLayout = pill.layoutParams
                finalLayout.width = LinearLayout.LayoutParams.WRAP_CONTENT
                finalLayout.height = LinearLayout.LayoutParams.WRAP_CONTENT
                pill.layoutParams = finalLayout
                applyRadius(expand)
            }
            start()
        }
    }

    private fun playAppearAnimation() {
        val pill = pill ?: return
        if (appearance.reduceMotion) return
        pill.scaleX = 0.72f
        pill.scaleY = 0.72f
        pill.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setInterpolator(OvershootInterpolator(2.2f))
            .setDuration(340)
            .start()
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
            clipChildren = true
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
        val portraitBox = FrameLayout(context)
        val mono = label("", content, 15f, Typeface.create("sans-serif-medium", Typeface.BOLD)).apply {
            gravity = Gravity.CENTER
            setTextColor(pillFill)
            background = roundBackground(withAlpha(content, 0.14f), 12f)
            layoutParams = FrameLayout.LayoutParams(dp(38), dp(38))
        }
        portraitBox.addView(mono)
        val photo = ImageView(context).apply {
            layoutParams = FrameLayout.LayoutParams(dp(38), dp(38))
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(12).toFloat())
                }
            }
        }
        portraitBox.addView(photo)
        header.addView(portraitBox, LinearLayout.LayoutParams(dp(38), dp(38)))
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
        portrait = photo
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

    private fun applyRadius(expanded: Boolean) {
        val dark = appearance.darkTheme
        val pillFill = if (dark) 0xFF17171A.toInt() else 0xFFF7F5EE.toInt()
        val content = if (dark) 0xFFF4F1EA.toInt() else 0xFF17171A.toInt()
        pill?.background = pillBackground(pillFill, content, if (expanded) 26f else 22f)
    }

    fun hide() {
        morphAnimator?.cancel()
        morphAnimator = null
        val view = root ?: return
        root = null
        pill = null
        compactView = null
        expandedView = null
        portrait = null
        try {
            windowManager.removeViewImmediate(view)
        } catch (_: Throwable) {
            // Already detached or the permission was revoked.
        }
    }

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
