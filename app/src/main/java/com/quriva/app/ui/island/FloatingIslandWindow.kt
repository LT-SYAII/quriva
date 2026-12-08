package com.quriva.app.ui.island

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.animation.doOnEnd
import androidx.core.content.res.ResourcesCompat
import coil.load
import com.quriva.app.R
import com.quriva.app.data.QariCatalogStore
import com.quriva.app.data.formatDuration
import com.quriva.app.data.isUsableQariPhoto
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Visual configuration for the overlay. Snapshotted when the window is shown;
 * a language or accessibility change applies the next time it appears.
 *
 * The island is deliberately always black, like a system live activity. It
 * does not follow the app theme, so it stays legible above any other app.
 */
internal data class FloatingIslandAppearance(
    val english: Boolean,
    val reduceMotion: Boolean,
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
    fun onSeekTo(fraction: Float)
    fun onOpenApp()
    fun onOpenDownloads()
    fun onCancelDownload()
}

/**
 * System overlay that mirrors the current Quriva audio session in a compact,
 * Dynamic-Island-style capsule above other apps.
 *
 * The content is built from plain Android views on purpose: an overlay window
 * lives outside any Activity, so it must not depend on an Activity-managed
 * Compose lifecycle. It never owns a player; it only renders state and sends
 * commands to the single playback service.
 */
internal class FloatingIslandWindow(
    private val context: Context,
    private val actions: FloatingIslandActions
) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val density = context.resources.displayMetrics.density

    private var root: FrameLayout? = null
    private var card: FrameLayout? = null
    private var appearance = FloatingIslandAppearance(false, false, false, false)
    private var expandedRendered = false
    private var morphAnimator: ValueAnimator? = null
    private var morphToken = 0
    private var loadedPortraitUrl: String? = null
    private var downloadShowing = false

    private var compactLayer: FrameLayout? = null
    private var compactPhoto: ImageView? = null
    private var compactMonogram: TextView? = null
    private var compactBolt: ImageView? = null
    private var compactTitle: TextView? = null
    private var compactMeta: TextView? = null
    private var compactEqualizer: EqualizerView? = null
    private var compactPlayIcon: ImageView? = null
    private var compactLevel: TextView? = null
    private var compactProgress: ProgressLineView? = null

    private var expandedLayer: LinearLayout? = null
    private var expandedPhoto: ImageView? = null
    private var expandedMonogram: TextView? = null
    private var expandedBolt: ImageView? = null
    private var expandedOpenBadge: ImageView? = null
    private var eyebrow: TextView? = null
    private var expandedTitle: TextView? = null
    private var expandedMeta: TextView? = null
    private var watermark: TextView? = null
    private var playbackControls: LinearLayout? = null
    private var previousButton: ImageView? = null
    private var playPauseButton: ImageView? = null
    private var nextButton: ImageView? = null
    private var downloadBody: LinearLayout? = null
    private var downloadPercent: TextView? = null
    private var batteryView: BatteryView? = null
    private var expandedProgress: ProgressLineView? = null
    private var timeRow: LinearLayout? = null
    private var positionLabel: TextView? = null
    private var durationLabel: TextView? = null
    private var downloadControls: LinearLayout? = null

    val isShowing: Boolean get() = root != null

    fun show(appearance: FloatingIslandAppearance): Boolean {
        if (root != null) return true
        if (!OverlayPermission.canDraw(context)) return false
        this.appearance = appearance
        this.expandedRendered = false
        this.loadedPortraitUrl = null
        this.downloadShowing = false

        val rootView = FrameLayout(context).apply {
            setPadding(dp(6), dp(6), dp(6), dp(6))
            clipChildren = false
            clipToPadding = false
        }
        buildCard(rootView)

        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            OverlayPermission.windowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            // The window follows the capsule as it morphs, so the pill stays
            // exactly in the middle of the screen from start to finish.
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = dp(6)
        }

        return try {
            windowManager.addView(rootView, layoutParams)
            root = rootView
            playAppearAnimation()
            true
        } catch (_: Throwable) {
            runCatching { windowManager.removeViewImmediate(rootView) }
            root = null
            card = null
            false
        }
    }

    fun render(state: FloatingIslandState) {
        val activity = state.activity ?: return
        if (card == null) return

        when (activity) {
            is IslandActivity.NowPlaying -> bindNowPlaying(activity)
            is IslandActivity.Downloading -> bindDownload(activity)
        }

        if (state.expanded != expandedRendered) {
            expandedRendered = state.expanded
            // Bind first so the morph measures the content it is about to show.
            transitionTo(state.expanded)
        } else if (expandedRendered && morphAnimator == null) {
            // The two states have different natural heights. If the activity
            // changes while the card is already open (e.g. a download turns
            // into playback), re-fit the card without waiting for a collapse.
            refreshExpandedHeight()
        }
    }

    // ------------------------------------------------------------------ bind

    private fun bindNowPlaying(activity: IslandActivity.NowPlaying) {
        downloadShowing = false
        bindPortrait(showPortrait = true)
        applyPortrait(activity)

        compactTitle?.text = activity.surahName
        compactMeta?.text = when {
            activity.buffering -> text("Memuat…", "Loading…")
            activity.ayahNumber > 0 -> {
                val verse = text("Ayat ", "Verse ") + activity.ayahNumber
                verse + " · " + formatDuration(activity.positionMs)
            }
            else -> activity.reciterName + " · " + formatDuration(activity.positionMs)
        }

        compactEqualizer?.reduceMotion = appearance.reduceMotion
        compactEqualizer?.playing = activity.playing && !activity.buffering
        compactEqualizer?.visibility = if (activity.playing && !activity.buffering) {
            View.VISIBLE
        } else {
            View.GONE
        }
        compactPlayIcon?.visibility = if (!activity.playing || activity.buffering) {
            View.VISIBLE
        } else {
            View.GONE
        }
        compactLevel?.visibility = View.GONE
        compactProgress?.setFraction(activity.progress, animate = !appearance.reduceMotion)

        eyebrow?.text = when {
            activity.buffering -> text("MEMUAT", "BUFFERING")
            activity.playing -> text("SEDANG DIPUTAR", "NOW PLAYING")
            else -> text("DIJEDA", "PAUSED")
        }
        expandedTitle?.text = activity.surahName
        expandedMeta?.text = buildString {
            append(activity.reciterName)
            append(" · ")
            if (activity.ayahNumber > 0) {
                append(text("Ayat ", "Verse "))
                append(activity.ayahNumber)
                if (activity.ayahCount > 1) {
                    append(text(" dari ", " of "))
                    append(activity.ayahCount)
                }
            } else {
                append(text("Murottal surah", "Full recitation"))
            }
        }
        watermark?.text = activity.surahArabicName
        watermark?.visibility = if (activity.surahArabicName.isNotBlank() && expandedRendered) {
            View.VISIBLE
        } else {
            View.GONE
        }

        playPauseButton?.setImageResource(
            if (activity.playing) R.drawable.ic_pause else R.drawable.ic_play
        )
        setControlEnabled(previousButton, activity.canPrevious)
        setControlEnabled(nextButton, activity.canNext)

        positionLabel?.text = formatDuration(activity.positionMs)
        durationLabel?.text = formatDuration(activity.durationMs)
        expandedProgress?.interactive = true
        expandedProgress?.setFraction(activity.progress, animate = !appearance.reduceMotion)

        playbackControls?.visibility = View.VISIBLE
        downloadBody?.visibility = View.GONE
        timeRow?.visibility = View.VISIBLE
        downloadControls?.visibility = View.GONE
    }

    private fun bindDownload(activity: IslandActivity.Downloading) {
        downloadShowing = true
        bindPortrait(showPortrait = false)

        val fraction = (activity.progress / 100f).coerceIn(0f, 1f)
        compactTitle?.text = activity.surahName
        compactMeta?.text = text("Mengunduh audio", "Downloading audio")
        compactEqualizer?.playing = false
        compactEqualizer?.visibility = View.GONE
        compactPlayIcon?.visibility = View.GONE
        compactLevel?.text = "${activity.progress}%"
        compactLevel?.visibility = View.VISIBLE
        compactProgress?.setFraction(fraction, animate = !appearance.reduceMotion)

        eyebrow?.text = text("MENGUNDUH AUDIO", "DOWNLOADING AUDIO")
        expandedTitle?.text = activity.surahName
        expandedMeta?.text = text("Menyimpan untuk offline", "Saving for offline")
        watermark?.visibility = View.GONE

        downloadPercent?.text = "${activity.progress}%"
        batteryView?.level = fraction
        expandedProgress?.interactive = false
        expandedProgress?.setFraction(fraction, animate = !appearance.reduceMotion)

        playbackControls?.visibility = View.GONE
        downloadBody?.visibility = View.VISIBLE
        timeRow?.visibility = View.GONE
        downloadControls?.visibility = View.VISIBLE
    }

    /** Switches the leading artwork between a qari portrait and the download bolt. */
    private fun bindPortrait(showPortrait: Boolean) {
        if (showPortrait) {
            compactPhoto?.visibility = View.VISIBLE
            compactMonogram?.visibility = View.VISIBLE
            compactBolt?.visibility = View.GONE
            expandedPhoto?.visibility = View.VISIBLE
            expandedMonogram?.visibility = View.VISIBLE
            expandedBolt?.visibility = View.GONE
            expandedOpenBadge?.visibility = View.VISIBLE
        } else {
            loadedPortraitUrl = null
            compactPhoto?.setImageDrawable(null)
            expandedPhoto?.setImageDrawable(null)
            compactPhoto?.visibility = View.GONE
            compactMonogram?.visibility = View.GONE
            compactBolt?.visibility = View.VISIBLE
            expandedPhoto?.visibility = View.GONE
            expandedMonogram?.visibility = View.GONE
            expandedBolt?.visibility = View.VISIBLE
            expandedOpenBadge?.visibility = View.GONE
        }
    }

    private fun setControlEnabled(view: ImageView?, enabled: Boolean) {
        view?.isEnabled = enabled
        view?.alpha = if (enabled) 1f else 0.3f
    }

    private fun applyPortrait(activity: IslandActivity.NowPlaying) {
        val url = (
            QariCatalogStore.findByPlaybackId(activity.reciterId)?.qari?.portraitUrl
                ?: QariCatalogStore.current()
                    ?.findByLegacyReciterId(activity.reciterId)
                    ?.qari
                    ?.portraitUrl
            )?.takeIf { isUsableQariPhoto(it) }

        compactMonogram?.text = monogramOf(activity.reciterName)
        expandedMonogram?.text = monogramOf(activity.reciterName)

        if (url == loadedPortraitUrl) return
        loadedPortraitUrl = url
        if (url.isNullOrBlank()) {
            compactPhoto?.setImageDrawable(null)
            expandedPhoto?.setImageDrawable(null)
        } else {
            compactPhoto?.load(url)
            expandedPhoto?.load(url)
        }
    }

    // ------------------------------------------------------------- animation

    /**
     * Morphs the capsule between compact and expanded. The bounds ease out
     * while the incoming layer overshoots slightly, which gives the transition
     * the same springy character as the system live activities on iOS.
     */
    private fun transitionTo(expand: Boolean) {
        val cardView = card ?: return
        val compact = compactLayer ?: return
        val expanded = expandedLayer ?: return

        morphToken++
        morphAnimator?.cancel()
        morphAnimator = null
        compact.animate().cancel()
        expanded.animate().cancel()
        if (!expand) {
            watermark?.visibility = View.GONE
        } else if (!downloadShowing && !watermark?.text.isNullOrBlank()) {
            watermark?.visibility = View.VISIBLE
        }

        val compactW = compactWidth()
        val compactH = compactHeight()
        val expandedW = expandedWidth()

        expanded.measure(
            View.MeasureSpec.makeMeasureSpec(expandedW, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val expandedH = expanded.measuredHeight.coerceAtLeast(dp(176))

        // Lock the expanded layer to its natural size. The card clips it while
        // morphing, so the content never reflows as the window grows.
        (expanded.layoutParams as? FrameLayout.LayoutParams)?.let { params ->
            if (params.width != expandedW || params.height != expandedH) {
                params.width = expandedW
                params.height = expandedH
                expanded.layoutParams = params
            }
        }

        val startW = cardView.width.takeIf { it > 0 } ?: compactW
        val startH = cardView.height.takeIf { it > 0 } ?: compactH
        val endW = if (expand) expandedW else compactW
        val endH = if (expand) expandedH else compactH

        compact.visibility = View.VISIBLE
        expanded.visibility = View.VISIBLE
        compact.alpha = 1f
        compact.scaleX = 1f
        compact.scaleY = 1f
        compact.translationY = 0f
        expanded.alpha = 1f
        expanded.scaleX = 1f
        expanded.scaleY = 1f
        expanded.translationY = 0f

        val incoming = if (expand) expanded else compact
        val outgoing = if (expand) compact else expanded
        outgoing.visibility = View.VISIBLE
        outgoing.alpha = 1f
        incoming.alpha = 0f
        incoming.scaleX = 0.93f
        incoming.scaleY = 0.90f
        incoming.translationY = dp(7).toFloat()

        if (appearance.reduceMotion || cardView.width <= 0) {
            applyCardBounds(cardView, endW, endH)
            applyRadius(if (expand) EXPANDED_RADIUS else COMPACT_RADIUS)
            incoming.alpha = 1f
            incoming.scaleX = 1f
            incoming.scaleY = 1f
            incoming.translationY = 0f
            outgoing.visibility = View.GONE
            outgoing.alpha = 1f
            outgoing.scaleX = 1f
            outgoing.scaleY = 1f
            return
        }

        applyCardBounds(cardView, startW, startH)
        applyRadius(if (expand) COMPACT_RADIUS else EXPANDED_RADIUS)

        val easeOut = DecelerateInterpolator(1.9f)
        val spring = OvershootInterpolator(1.5f)
        val token = ++morphToken
        morphAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 330L
            addUpdateListener { animator ->
                val raw = animator.animatedFraction
                val bounds = easeOut.getInterpolation(raw)
                val bounce = spring.getInterpolation(raw)

                val currentW = (startW + (endW - startW) * bounds).roundToInt()
                val currentH = (startH + (endH - startH) * bounds).roundToInt()
                applyCardBounds(cardView, currentW, currentH)
                applyRadius(
                    if (expand) {
                        COMPACT_RADIUS + (EXPANDED_RADIUS - COMPACT_RADIUS) * bounds
                    } else {
                        EXPANDED_RADIUS + (COMPACT_RADIUS - EXPANDED_RADIUS) * bounds
                    }
                )

                incoming.alpha = (raw * 1.6f).coerceIn(0f, 1f)
                incoming.scaleX = 0.93f + 0.07f * bounce
                incoming.scaleY = 0.90f + 0.10f * bounce
                incoming.translationY = dp(7) * (1f - bounce)
                outgoing.alpha = 1f - raw
                outgoing.scaleX = 1f - 0.03f * raw
                outgoing.scaleY = 1f - 0.03f * raw
            }
            doOnEnd {
                if (token != morphToken) return@doOnEnd
                morphAnimator = null
                applyCardBounds(cardView, endW, endH)
                applyRadius(if (expand) EXPANDED_RADIUS else COMPACT_RADIUS)
                incoming.alpha = 1f
                incoming.scaleX = 1f
                incoming.scaleY = 1f
                incoming.translationY = 0f
                outgoing.visibility = View.GONE
                outgoing.alpha = 1f
                outgoing.scaleX = 1f
                outgoing.scaleY = 1f
            }
            start()
        }
    }

    private fun playAppearAnimation() {
        val cardView = card ?: return
        if (appearance.reduceMotion) return
        cardView.alpha = 0f
        cardView.scaleX = 0.72f
        cardView.scaleY = 0.72f
        cardView.translationY = -dp(5).toFloat()
        cardView.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .translationY(0f)
            .setInterpolator(OvershootInterpolator(2.1f))
            .setDuration(360L)
            .start()
    }

    /** Re-measures the expanded layer and resizes the open card to fit it. */
    private fun refreshExpandedHeight() {
        val cardView = card ?: return
        val expanded = expandedLayer ?: return
        val width = expandedWidth()
        expanded.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val height = expanded.measuredHeight.coerceAtLeast(dp(176))
        (expanded.layoutParams as? FrameLayout.LayoutParams)?.let { params ->
            if (params.width != width || params.height != height) {
                params.width = width
                params.height = height
                expanded.layoutParams = params
            }
        }
        applyCardBounds(cardView, width, height)
        applyRadius(EXPANDED_RADIUS)
    }

    private fun applyCardBounds(cardView: FrameLayout, width: Int, height: Int) {
        val params = cardView.layoutParams as? FrameLayout.LayoutParams ?: return
        if (params.width == width && params.height == height) return
        params.width = width
        params.height = height
        cardView.layoutParams = params
    }

    private fun applyRadius(radiusDp: Float) {
        val layers = card?.background as? LayerDrawable ?: return
        val radiusPx = dpf(radiusDp)
        for (index in 0 until layers.numberOfLayers) {
            (layers.getDrawable(index) as? GradientDrawable)?.cornerRadius = radiusPx
        }
        card?.invalidate()
    }

    // ---------------------------------------------------------------- build

    private fun buildCard(rootView: FrameLayout) {
        val compactW = compactWidth()
        val compactH = compactHeight()
        val expandedW = expandedWidth()

        val cardView = FrameLayout(context).apply {
            background = islandBackground(dpf(COMPACT_RADIUS))
            clipChildren = true
            clipToPadding = true
            elevation = dp(10).toFloat()
            isClickable = true
            setOnClickListener {
                if (expandedRendered) actions.onCollapse() else actions.onEmptyTap()
            }
        }

        val arabicWatermark = TextView(context).apply {
            typeface = ResourcesCompat.getFont(context, R.font.amiri) ?: Typeface.SERIF
            setTextColor(withAlpha(GOLD, if (appearance.highContrast) 0.17f else 0.10f))
            textSize = sp(58f)
            includeFontPadding = false
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.END
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.END or Gravity.BOTTOM
            ).apply {
                rightMargin = dp(8)
                bottomMargin = -dp(10)
            }
        }
        cardView.addView(arabicWatermark)
        watermark = arabicWatermark

        buildCompactLayer(cardView)
        buildExpandedLayer(cardView, expandedW)

        rootView.addView(
            cardView,
            FrameLayout.LayoutParams(compactW, compactH).apply {
                gravity = Gravity.CENTER_HORIZONTAL or Gravity.TOP
            }
        )
        card = cardView
    }

    private fun buildCompactLayer(cardView: FrameLayout) {
        val layer = FrameLayout(context)
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(9), 0, dp(10), dp(5))
        }

        val portrait = buildPortrait(boxDp = 30, radiusDp = 10f, withBadge = false)
        row.addView(portrait.box, LinearLayout.LayoutParams(dp(30), dp(30)))

        val names = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(9), 0, dp(8), 0)
        }
        val title = label(sp(13.5f), TEXT_PRIMARY, medium = true)
        val meta = label(sp(10.5f), TEXT_SECONDARY)
        names.addView(title)
        names.addView(meta, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(1) })
        row.addView(names, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val trailing = FrameLayout(context)
        val equalizer = EqualizerView(context).apply {
            layoutParams = FrameLayout.LayoutParams(dp(22), dp(16), Gravity.CENTER)
            visibility = View.GONE
        }
        trailing.addView(equalizer)
        val playIcon = ImageView(context).apply {
            layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
            setImageResource(R.drawable.ic_play)
            setColorFilter(TEXT_PRIMARY)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        trailing.addView(playIcon)
        val level = label(sp(11.5f), GOLD_SOFT, medium = true).apply {
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            visibility = View.GONE
        }
        trailing.addView(level)
        row.addView(trailing, LinearLayout.LayoutParams(dp(34), dp(30)))

        layer.addView(
            row,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val progress = ProgressLineView(context, compact = true).apply {
            accent = GOLD
            trackColor = withAlpha(Color.WHITE, if (appearance.highContrast) 0.34f else 0.18f)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dp(10),
                Gravity.BOTTOM
            ).apply {
                leftMargin = dp(13)
                rightMargin = dp(13)
                bottomMargin = dp(1)
            }
        }
        layer.addView(progress)

        cardView.addView(
            layer,
            FrameLayout.LayoutParams(
                compactWidth(),
                compactHeight(),
                Gravity.TOP or Gravity.CENTER_HORIZONTAL
            )
        )

        compactLayer = layer
        compactPhoto = portrait.photo
        compactMonogram = portrait.monogram
        compactBolt = portrait.bolt
        compactTitle = title
        compactMeta = meta
        compactEqualizer = equalizer
        compactPlayIcon = playIcon
        compactLevel = level
        compactProgress = progress
    }

    private fun buildExpandedLayer(cardView: FrameLayout, expandedW: Int) {
        val layer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(15), dp(14))
            visibility = View.GONE
            alpha = 0f
        }

        val header = FrameLayout(context).apply {
            isClickable = true
            setOnClickListener {
                if (downloadShowing) actions.onOpenDownloads() else actions.onOpenApp()
            }
        }

        val portrait = buildPortrait(boxDp = 54, radiusDp = 17f, withBadge = true)
        header.addView(
            portrait.box,
            FrameLayout.LayoutParams(dp(54), dp(54), Gravity.START or Gravity.CENTER_VERTICAL)
        )

        val names = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(62), 0, dp(62), 0)
        }
        val eyebrowView = label(sp(9f), GOLD, medium = true).apply {
            letterSpacing = 0.16f
            maxLines = 1
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val title = label(sp(17f), TEXT_PRIMARY, medium = true).apply {
            maxLines = 1
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val meta = label(sp(11f), TEXT_SECONDARY).apply {
            maxLines = 1
            gravity = Gravity.CENTER_HORIZONTAL
        }
        names.addView(eyebrowView)
        names.addView(title, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(1) })
        names.addView(meta, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(1) })
        header.addView(
            names,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )

        val collapse = ImageView(context).apply {
            setImageResource(R.drawable.ic_chevron_down)
            setColorFilter(TEXT_SECONDARY)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(7), dp(7), dp(7), dp(7))
            background = circleBackground(withAlpha(Color.WHITE, 0.08f))
            contentDescription = text("Tutup island", "Collapse island")
            setOnClickListener { actions.onCollapse() }
        }
        header.addView(
            collapse,
            FrameLayout.LayoutParams(dp(30), dp(30), Gravity.END or Gravity.CENTER_VERTICAL)
        )
        layer.addView(header, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(54)
        ))

        val controls = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(13), 0, 0)
        }
        val previous = controlIcon(R.drawable.ic_skip_previous, 40, 8)
        previous.contentDescription = text("Sebelumnya", "Previous")
        previous.setOnClickListener { actions.onPrevious() }
        controls.addView(previous, LinearLayout.LayoutParams(dp(40), dp(40)))

        val play = ImageView(context).apply {
            setImageResource(R.drawable.ic_play)
            setColorFilter(Color.BLACK)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = circleBackground(Color.WHITE)
            contentDescription = text("Putar", "Play")
            setOnClickListener { actions.onPlayPause() }
        }
        controls.addView(
            play,
            LinearLayout.LayoutParams(dp(56), dp(56)).apply {
                marginStart = dp(24)
                marginEnd = dp(24)
            }
        )

        val next = controlIcon(R.drawable.ic_skip_next, 40, 8)
        next.contentDescription = text("Berikutnya", "Next")
        next.setOnClickListener { actions.onNext() }
        controls.addView(next, LinearLayout.LayoutParams(dp(40), dp(40)))
        layer.addView(controls)

        val body = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, 0)
            visibility = View.GONE
        }
        val percent = label(sp(30f), GOLD_SOFT, medium = true).apply {
            text = "0%"
        }
        body.addView(percent)
        body.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        val battery = BatteryView(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(16))
        }
        body.addView(battery)
        layer.addView(body)

        val progress = ProgressLineView(context, compact = false).apply {
            accent = GOLD
            brightAccent = GOLD_SOFT
            trackColor = withAlpha(Color.WHITE, if (appearance.highContrast) 0.34f else 0.18f)
            showThumb = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(22)
            ).apply { topMargin = dp(12) }
            onSeek = { fraction -> actions.onSeekTo(fraction) }
        }
        layer.addView(progress)

        val times = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val position = label(sp(10f), TEXT_TERTIARY)
        val duration = label(sp(10f), TEXT_TERTIARY)
        times.addView(position, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        times.addView(duration)
        layer.addView(times)

        val downloadActions = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, 0)
            visibility = View.GONE
        }
        val cancel = pillLabel(
            text = text("Batalkan", "Cancel"),
            color = TEXT_PRIMARY,
            fill = withAlpha(Color.WHITE, 0.08f)
        ).apply {
            setOnClickListener { actions.onCancelDownload() }
        }
        downloadActions.addView(cancel)
        downloadActions.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        val openDownloads = pillLabel(
            text = text("Lihat unduhan", "View downloads"),
            color = GOLD_SOFT,
            fill = withAlpha(GOLD, 0.16f)
        ).apply {
            setOnClickListener { actions.onOpenDownloads() }
        }
        downloadActions.addView(openDownloads)
        layer.addView(downloadActions)

        cardView.addView(
            layer,
            FrameLayout.LayoutParams(
                expandedW,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL
            )
        )

        expandedLayer = layer
        expandedPhoto = portrait.photo
        expandedMonogram = portrait.monogram
        expandedBolt = portrait.bolt
        expandedOpenBadge = portrait.badge
        eyebrow = eyebrowView
        expandedTitle = title
        expandedMeta = meta
        playbackControls = controls
        previousButton = previous
        playPauseButton = play
        nextButton = next
        downloadBody = body
        downloadPercent = percent
        batteryView = battery
        expandedProgress = progress
        timeRow = times
        positionLabel = position
        durationLabel = duration
        downloadControls = downloadActions
    }

    private fun buildPortrait(boxDp: Int, radiusDp: Float, withBadge: Boolean): Portrait {
        val box = FrameLayout(context)
        val photo = ImageView(context).apply {
            layoutParams = FrameLayout.LayoutParams(dp(boxDp), dp(boxDp))
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            outlineProvider = roundOutline(dpf(radiusDp))
        }
        val monogram = TextView(context).apply {
            layoutParams = FrameLayout.LayoutParams(dp(boxDp), dp(boxDp))
            gravity = Gravity.CENTER
            textSize = sp(if (boxDp > 40) 18f else 10f)
            setTextColor(GOLD)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            background = roundBackground(withAlpha(GOLD, 0.13f), radiusDp)
        }
        val bolt = ImageView(context).apply {
            layoutParams = FrameLayout.LayoutParams(dp(boxDp), dp(boxDp))
            setImageResource(R.drawable.ic_bolt)
            setColorFilter(GOLD)
            scaleType = ImageView.ScaleType.FIT_CENTER
            val pad = if (boxDp > 40) dp(14) else dp(7)
            setPadding(pad, pad, pad, pad)
            background = roundBackground(withAlpha(GOLD, 0.14f), radiusDp)
            visibility = View.GONE
        }
        box.addView(monogram)
        box.addView(photo)
        box.addView(bolt)

        val badge = if (withBadge) {
            ImageView(context).apply {
                layoutParams = FrameLayout.LayoutParams(dp(18), dp(18)).apply {
                    gravity = Gravity.END or Gravity.BOTTOM
                }
                setImageResource(R.drawable.ic_arrow_forward)
                setColorFilter(Color.BLACK)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(dp(4), dp(4), dp(4), dp(4))
                rotation = -45f
                background = circleBackground(GOLD)
                contentDescription = text("Buka pemutar", "Open player")
            }.also { box.addView(it) }
        } else {
            null
        }

        return Portrait(box, photo, monogram, bolt, badge)
    }

    // ---------------------------------------------------------------- helpers

    private fun compactWidth(): Int =
        min(
            dp(if (appearance.largeText) 268 else 250),
            (screenWidth() - dp(32)).coerceAtLeast(dp(180))
        )

    private fun expandedWidth(): Int =
        min(
            dp(if (appearance.largeText) 360 else 344),
            (screenWidth() - dp(24)).coerceAtLeast(compactWidth())
        )

    private fun compactHeight(): Int = if (appearance.largeText) dp(58) else dp(54)

    private fun label(sizeSp: Float, color: Int, medium: Boolean = false): TextView =
        TextView(context).apply {
            textSize = sizeSp
            setTextColor(color)
            includeFontPadding = false
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            typeface = if (medium) {
                Typeface.create("sans-serif-medium", Typeface.NORMAL)
            } else {
                Typeface.create("sans-serif", Typeface.NORMAL)
            }
        }

    private fun pillLabel(text: String, color: Int, fill: Int): TextView =
        label(sp(11f), color, medium = true).apply {
            this.text = text
            gravity = Gravity.CENTER
            setPadding(dp(13), dp(8), dp(13), dp(8))
            background = roundBackground(fill, 14f)
            isClickable = true
        }

    private fun controlIcon(res: Int, sizeDp: Int, paddingDp: Int): ImageView =
        ImageView(context).apply {
            setImageResource(res)
            setColorFilter(TEXT_PRIMARY)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(paddingDp), dp(paddingDp), dp(paddingDp), dp(paddingDp))
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        }

    private fun roundOutline(radiusPx: Float) = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setRoundRect(0, 0, view.width, view.height, radiusPx)
        }
    }

    private fun roundBackground(fill: Int, radiusDp: Float): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpf(radiusDp)
            setColor(fill)
        }

    private fun circleBackground(fill: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(fill)
        }

    private fun islandBackground(radiusPx: Float): LayerDrawable {
        val base = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(BACKGROUND_TOP, BACKGROUND_BOTTOM)
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setStroke(
                dp(1).coerceAtLeast(1),
                if (appearance.highContrast) 0x4DFFFFFF else 0x26FFFFFF
            )
        }
        val glow = GradientDrawable(
            GradientDrawable.Orientation.BOTTOM_TOP,
            intArrayOf(0x00DEBE80, if (appearance.highContrast) 0x24DEBE80 else 0x14DEBE80)
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
        }
        return LayerDrawable(arrayOf<Drawable>(base, glow))
    }

    private fun text(indonesian: String, english: String): String =
        if (appearance.english) english else indonesian

    private fun sp(value: Float): Float = if (appearance.largeText) value * 1.08f else value

    private fun dp(value: Int): Int = (value * density).roundToInt()

    private fun dpf(value: Float): Float = value * density

    private fun screenWidth(): Int = screenSize().x

    private fun screenSize(): android.graphics.Point =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            android.graphics.Point(bounds.width(), bounds.height())
        } else {
            @Suppress("DEPRECATION")
            android.graphics.Point().also { windowManager.defaultDisplay.getSize(it) }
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

    fun hide() {
        morphToken++
        morphAnimator?.cancel()
        morphAnimator = null
        compactEqualizer?.stop()
        compactEqualizer = null
        val view = root ?: return
        root = null
        card = null
        compactLayer = null
        expandedLayer = null
        loadedPortraitUrl = null
        try {
            windowManager.removeViewImmediate(view)
        } catch (_: Throwable) {
            // Already detached or the permission was revoked.
        }
    }

    private class Portrait(
        val box: FrameLayout,
        val photo: ImageView,
        val monogram: TextView,
        val bolt: ImageView,
        val badge: ImageView?
    )

    // ------------------------------------------------------------- custom views

    /**
     * A slim progress track with a soft gold thumb. It accepts horizontal
     * scrubbing only while playback is expanded.
     */
    private class ProgressLineView(
        context: Context,
        private val compact: Boolean
    ) : View(context) {
        var accent: Int = 0
        var brightAccent: Int = 0
        var trackColor: Int = 0
        var showThumb: Boolean = false
        var interactive: Boolean = false
        var onSeek: ((Float) -> Unit)? = null

        private val density = resources.displayMetrics.density
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val trackRect = RectF()

        private var targetFraction = 0f
        private var displayedFraction = 0f
        private var previewFraction: Float? = null
        private var animator: ValueAnimator? = null

        fun setFraction(value: Float, animate: Boolean) {
            val fraction = value.coerceIn(0f, 1f)
            if (abs(fraction - targetFraction) < 0.002f && animator == null) return
            targetFraction = fraction
            animator?.cancel()
            animator = null
            if (!animate || !isLaidOut || width == 0) {
                displayedFraction = fraction
                invalidate()
                return
            }
            animator = ValueAnimator.ofFloat(displayedFraction, fraction).apply {
                duration = if (compact) 420L else 550L
                interpolator = DecelerateInterpolator(1.4f)
                addUpdateListener {
                    displayedFraction = it.animatedValue as Float
                    invalidate()
                }
                doOnEnd {
                    displayedFraction = fraction
                    animator = null
                    invalidate()
                }
                start()
            }
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            super.onMeasure(
                widthMeasureSpec,
                MeasureSpec.makeMeasureSpec(dp(if (compact) 10 else 22), MeasureSpec.EXACTLY)
            )
        }

        override fun onDraw(canvas: Canvas) {
            trackPaint.color = trackColor
            fillPaint.color = accent
            thumbPaint.color = if (brightAccent != 0) brightAccent else accent
            haloPaint.color = withAlpha(accent, 0.20f)

            val lineHeight = dpf(if (compact) 2.5f else 3f)
            val half = lineHeight / 2f
            val cy = height / 2f
            trackRect.set(0f, cy - half, width.toFloat(), cy + half)
            canvas.drawRoundRect(trackRect, half, half, trackPaint)

            val fraction = (previewFraction ?: displayedFraction).coerceIn(0f, 1f)
            val endX = width * fraction
            if (endX > 0f) {
                trackRect.set(0f, cy - half, endX.coerceAtLeast(lineHeight), cy + half)
                canvas.drawRoundRect(trackRect, half, half, fillPaint)
            }

            if (showThumb) {
                val radius = dpf(3.4f)
                val x = (width * fraction).coerceIn(radius, width - radius)
                canvas.drawCircle(x, cy, dpf(6.5f), haloPaint)
                canvas.drawCircle(x, cy, radius, thumbPaint)
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (!interactive || onSeek == null) return false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    previewFraction = fractionAt(event.x)
                    parent?.requestDisallowInterceptTouchEvent(true)
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    previewFraction = fractionAt(event.x)
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    val fraction = fractionAt(event.x)
                    previewFraction = null
                    displayedFraction = fraction
                    targetFraction = fraction
                    invalidate()
                    onSeek?.invoke(fraction)
                    return true
                }
                MotionEvent.ACTION_CANCEL -> {
                    previewFraction = null
                    invalidate()
                    return true
                }
            }
            return false
        }

        private fun fractionAt(x: Float): Float =
            if (width <= 0) 0f else (x / width).coerceIn(0f, 1f)

        override fun onDetachedFromWindow() {
            animator?.cancel()
            animator = null
            super.onDetachedFromWindow()
        }

        private fun dp(value: Int): Int = (value * density).roundToInt()

        private fun dpf(value: Float): Float = value * density

        private fun withAlpha(color: Int, alpha: Float): Int =
            Color.argb(
                (alpha.coerceIn(0f, 1f) * 255).roundToInt(),
                Color.red(color),
                Color.green(color),
                Color.blue(color)
            )
    }

    /** Three tiny bars that dance while audio is playing. */
    private class EqualizerView(context: Context) : View(context) {
        var playing: Boolean = false
            set(value) {
                if (field == value) return
                field = value
                if (value) startAnimator() else stopAnimator()
                invalidate()
            }

        var reduceMotion: Boolean = false
            set(value) {
                if (field == value) return
                field = value
                if (value) stopAnimator() else if (playing) startAnimator()
                invalidate()
            }

        private val density = resources.displayMetrics.density
        private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFDEBE80.toInt()
            strokeCap = Paint.Cap.ROUND
            style = Paint.Style.STROKE
            strokeWidth = dpf(2.4f)
        }
        private val staticLevels = floatArrayOf(0.45f, 0.9f, 0.62f)
        private var phase = 0f
        private var animator: ValueAnimator? = null

        override fun onDraw(canvas: Canvas) {
            val visible = playing && !reduceMotion
            barPaint.alpha = if (playing) 255 else 140
            val barWidth = dpf(2.4f)
            val gap = dpf(3.2f)
            val total = barWidth * 3f + gap * 2f
            val startX = (width - total) / 2f + barWidth / 2f
            val baseHeight = height.toFloat() * 0.92f
            for (index in 0 until 3) {
                val level = if (visible) {
                    0.24f + 0.76f * abs(sin(phase + index * 1.15f))
                } else {
                    staticLevels[index]
                }
                val barHeight = (baseHeight * level).coerceAtLeast(barWidth)
                val x = startX + index * (barWidth + gap)
                val centerY = height / 2f
                canvas.drawLine(
                    x,
                    centerY - barHeight / 2f,
                    x,
                    centerY + barHeight / 2f,
                    barPaint
                )
            }
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (playing && !reduceMotion) startAnimator()
        }

        override fun onDetachedFromWindow() {
            stopAnimator()
            super.onDetachedFromWindow()
        }

        fun stop() {
            playing = false
            stopAnimator()
        }

        private fun startAnimator() {
            if (!isAttachedToWindow || reduceMotion || animator != null) return
            animator = ValueAnimator.ofFloat(0f, (PI * 2.0).toFloat()).apply {
                duration = 1_150L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener {
                    phase = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

        private fun stopAnimator() {
            animator?.cancel()
            animator = null
        }

        private fun dpf(value: Float): Float = value * density
    }

    /** A tiny battery glyph used by the download (charging) state. */
    private class BatteryView(context: Context) : View(context) {
        var level: Float = 0f
            set(value) {
                field = value.coerceIn(0f, 1f)
                invalidate()
            }

        private val density = resources.displayMetrics.density
        private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFDEBE80.toInt()
            style = Paint.Style.STROKE
            strokeWidth = dpf(1.2f)
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFDEBE80.toInt()
            style = Paint.Style.FILL
        }

        override fun onDraw(canvas: Canvas) {
            val inset = dpf(1f)
            val tipWidth = dpf(2.4f)
            val bodyRight = width - tipWidth - inset
            val rect = RectF(inset, inset, bodyRight, height - inset)
            val radius = dpf(3f)
            canvas.drawRoundRect(rect, radius, radius, outlinePaint)

            val innerLeft = rect.left + dpf(2f)
            val innerRight = innerLeft + (rect.width() - dpf(4f)) * level
            if (innerRight > innerLeft) {
                val fill = RectF(
                    innerLeft,
                    rect.top + dpf(2f),
                    innerRight,
                    rect.bottom - dpf(2f)
                )
                canvas.drawRoundRect(fill, dpf(1.4f), dpf(1.4f), fillPaint)
            }
            val tip = RectF(
                bodyRight + dpf(0.8f),
                height * 0.34f,
                width - inset + dpf(0.6f),
                height * 0.66f
            )
            canvas.drawRoundRect(tip, dpf(1f), dpf(1f), fillPaint)
        }

        private fun dpf(value: Float): Float = value * density
    }

    private companion object {
        private val BACKGROUND_TOP = 0xFF17171B.toInt()
        private val BACKGROUND_BOTTOM = 0xFF050506.toInt()
        private val GOLD = 0xFFDEBE80.toInt()
        private val GOLD_SOFT = 0xFFF2D9A4.toInt()
        private val TEXT_PRIMARY = 0xFFF6F6F9.toInt()
        private val TEXT_SECONDARY = 0xFF9D9DA6.toInt()
        private val TEXT_TERTIARY = 0xFF6F6F78.toInt()
        private const val COMPACT_RADIUS = 26f
        private const val EXPANDED_RADIUS = 30f
    }
}
