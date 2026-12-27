package com.dynamicnotch.app.overlay

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.dynamicnotch.app.data.IslandConfig
import com.dynamicnotch.app.data.IslandEventBus
import com.dynamicnotch.app.data.IslandMode
import com.dynamicnotch.app.data.MediaCommand
import com.dynamicnotch.app.data.MediaInfo
import com.dynamicnotch.app.data.NotificationInfo
import com.dynamicnotch.app.data.QuickControlId
import com.dynamicnotch.app.util.QuickControlActions
import kotlin.math.sin

@SuppressLint("ViewConstructor")
class DynamicIslandOverlayView(
    context: Context,
    private val onRequestLayoutUpdate: (widthPx: Int, heightPx: Int, expanded: Boolean) -> Unit
) : FrameLayout(context) {

    private val handler = Handler(Looper.getMainLooper())
    private val pillBackground = GradientDrawable()
    private var currentConfig = IslandConfig()
    private var currentMedia = MediaInfo()
    private var currentNotification: NotificationInfo? = null
    private var currentMode = IslandMode.IDLE
    private var torchOn = false

    private var widthAnimator: ValueAnimator? = null
    private var heightAnimator: ValueAnimator? = null
    private var currentW = dp(128)
    private var currentH = dp(34)

    // Sub-containers
    private val contentHost = FrameLayout(context)
    private val idleView = LinearLayout(context)
    private val compactMusicView = LinearLayout(context)
    private val compactNotifView = LinearLayout(context)
    private val expandedRoot = LinearLayout(context)
    private val expandedBody = FrameLayout(context)
    private val expandedTabBar = LinearLayout(context)

    // Dynamic widgets
    private val compactArt = ImageView(context)
    private val compactWave = EqualizerWaveView(context)
    private val compactNotifIcon = ImageView(context)
    private val compactNotifTitle = TextView(context)
    private val compactNotifText = TextView(context)

    // Expanded music refs
    private val musicArt = ImageView(context)
    private val musicTitle = TextView(context)
    private val musicArtist = TextView(context)
    private val musicSeekBar = SeekBar(context)
    private val musicElapsed = TextView(context)
    private val musicDuration = TextView(context)
    private val musicPlayBtn = TextView(context)
    private val musicWave = EqualizerWaveView(context)
    private var userSeeking = false

    // Expanded controls ref
    private val controlsGrid = GridLayout(context)
    private val controlTileLabels = mutableMapOf<QuickControlId, Pair<LinearLayout, TextView>>()

    // Expanded apps ref
    private val appsGrid = GridLayout(context)
    private var appsLoadedKey: String = ""

    // Expanded notif refs
    private val notifIconExp = ImageView(context)
    private val notifAppExp = TextView(context)
    private val notifTitleExp = TextView(context)
    private val notifTextExp = TextView(context)

    // Auto collapse
    private val autoCollapseRunnable = Runnable {
        if (currentMode == IslandMode.NOTIFICATION) {
            collapseToDefault()
        }
    }

    init {
        clipChildren = true
        clipToPadding = true

        pillBackground.shape = GradientDrawable.RECTANGLE
        pillBackground.setColor(Color.BLACK)
        pillBackground.cornerRadius = dp(24).toFloat()
        pillBackground.setStroke(dp(1), Color.parseColor("#2E2E38"))
        background = pillBackground
        elevation = dp(10).toFloat()

        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, pillBackground.cornerRadius)
            }
        }
        clipToOutline = true

        addView(contentHost, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        buildIdleView()
        buildCompactMusicView()
        buildCompactNotifView()
        buildExpandedRoot()

        applyMode(IslandMode.IDLE, animate = false)

        setOnClickListener {
            performHaptic()
            when (currentMode) {
                IslandMode.IDLE -> {
                    if (currentConfig.musicEnabled && currentMedia.hasTrack) {
                        applyMode(IslandMode.EXPANDED_MUSIC, animate = true)
                    } else if (currentConfig.quickControlsEnabled) {
                        applyMode(IslandMode.EXPANDED_CONTROLS, animate = true)
                    } else if (currentConfig.quickAppsEnabled) {
                        applyMode(IslandMode.EXPANDED_APPS, animate = true)
                    }
                }
                IslandMode.COMPACT_MUSIC -> applyMode(IslandMode.EXPANDED_MUSIC, animate = true)
                IslandMode.NOTIFICATION -> applyMode(IslandMode.EXPANDED_NOTIFICATION, animate = true)
                else -> Unit
            }
        }

        setOnLongClickListener {
            performHaptic()
            if (isExpandedMode(currentMode)) {
                collapseToDefault()
            } else if (currentConfig.quickControlsEnabled) {
                applyMode(IslandMode.EXPANDED_CONTROLS, animate = true)
            }
            true
        }
    }

    fun updateConfig(config: IslandConfig) {
        currentConfig = config
        if (config.borderGlowEnabled) {
            pillBackground.setStroke(dp(1), config.borderGlowColor)
        } else {
            pillBackground.setStroke(0, Color.TRANSPARENT)
        }
        if (!config.musicEnabled && (currentMode == IslandMode.COMPACT_MUSIC || currentMode == IslandMode.EXPANDED_MUSIC)) {
            applyMode(IslandMode.IDLE, animate = true)
        } else if (currentMode == IslandMode.IDLE) {
            applyMode(IslandMode.IDLE, animate = false)
        }
        refreshTabBar()
    }

    fun updateMedia(media: MediaInfo) {
        currentMedia = media
        bindMusicViews()

        if (!currentConfig.musicEnabled) return

        when (currentMode) {
            IslandMode.IDLE -> {
                if (media.isPlaying && media.hasTrack) {
                    applyMode(IslandMode.COMPACT_MUSIC, animate = true)
                }
            }
            IslandMode.COMPACT_MUSIC -> {
                if (!media.hasTrack) {
                    applyMode(IslandMode.IDLE, animate = true)
                }
            }
            else -> Unit
        }
    }

    fun showNotification(notif: NotificationInfo) {
        if (!currentConfig.notificationsEnabled) return
        currentNotification = notif
        bindNotificationViews(notif)
        handler.removeCallbacks(autoCollapseRunnable)

        if (!isExpandedMode(currentMode)) {
            applyMode(IslandMode.NOTIFICATION, animate = true)
            val delayMs = (currentConfig.autoCollapseSeconds.coerceIn(3, 15)) * 1000L
            handler.postDelayed(autoCollapseRunnable, delayMs)
        }
    }

    fun updateTorchState(enabled: Boolean) {
        torchOn = enabled
        updateControlTileStates()
    }

    fun collapseToDefault() {
        handler.removeCallbacks(autoCollapseRunnable)
        val next = if (currentConfig.musicEnabled && currentMedia.hasTrack && currentMedia.isPlaying) {
            IslandMode.COMPACT_MUSIC
        } else {
            IslandMode.IDLE
        }
        applyMode(next, animate = true)
    }

    fun isExpanded(): Boolean = isExpandedMode(currentMode)

    private fun isExpandedMode(mode: IslandMode): Boolean {
        return mode == IslandMode.EXPANDED_MUSIC ||
            mode == IslandMode.EXPANDED_CONTROLS ||
            mode == IslandMode.EXPANDED_APPS ||
            mode == IslandMode.EXPANDED_NOTIFICATION
    }

    private fun applyMode(mode: IslandMode, animate: Boolean) {
        currentMode = mode
        contentHost.removeAllViews()

        val targetW: Int
        val targetH: Int
        val targetRadius: Float

        when (mode) {
            IslandMode.IDLE -> {
                targetW = dp(currentConfig.widthDp)
                targetH = dp(currentConfig.heightDp)
                targetRadius = dp(currentConfig.cornerRadiusDp).toFloat()
                contentHost.addView(idleView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            }
            IslandMode.COMPACT_MUSIC -> {
                targetW = dp((currentConfig.widthDp + 64).coerceAtLeast(188))
                targetH = dp(currentConfig.heightDp.coerceAtLeast(36))
                targetRadius = targetH / 2f
                contentHost.addView(compactMusicView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
                compactWave.setAnimating(currentMedia.isPlaying && currentConfig.showMediaWave)
            }
            IslandMode.NOTIFICATION -> {
                targetW = dp(310)
                targetH = dp(60)
                targetRadius = dp(28).toFloat()
                contentHost.addView(compactNotifView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            }
            IslandMode.EXPANDED_MUSIC -> {
                targetW = dp(336)
                targetH = dp(188)
                targetRadius = dp(32).toFloat()
                showExpandedChild(musicExpandedView)
                contentHost.addView(expandedRoot, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
                bindMusicViews()
                refreshTabBar()
            }
            IslandMode.EXPANDED_CONTROLS -> {
                targetW = dp(336)
                targetH = dp(210)
                targetRadius = dp(32).toFloat()
                updateControlTileStates()
                showExpandedChild(controlsGrid)
                contentHost.addView(expandedRoot, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
                refreshTabBar()
            }
            IslandMode.EXPANDED_APPS -> {
                targetW = dp(336)
                targetH = dp(210)
                targetRadius = dp(32).toFloat()
                populateAppsGrid()
                showExpandedChild(appsGrid)
                contentHost.addView(expandedRoot, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
                refreshTabBar()
            }
            IslandMode.EXPANDED_NOTIFICATION -> {
                targetW = dp(336)
                targetH = dp(164)
                targetRadius = dp(30).toFloat()
                showExpandedChild(notifExpandedView)
                contentHost.addView(expandedRoot, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
                refreshTabBar()
            }
        }

        if (mode != IslandMode.COMPACT_MUSIC) {
            compactWave.setAnimating(false)
        }
        musicWave.setAnimating(mode == IslandMode.EXPANDED_MUSIC && currentMedia.isPlaying && currentConfig.showMediaWave)

        animateToSize(targetW, targetH, targetRadius, animate)
    }

    private fun animateToSize(targetW: Int, targetH: Int, targetRadius: Float, animate: Boolean) {
        widthAnimator?.cancel()
        heightAnimator?.cancel()

        val expanded = isExpandedMode(currentMode)

        if (!animate) {
            currentW = targetW
            currentH = targetH
            pillBackground.cornerRadius = targetRadius
            invalidateOutline()
            onRequestLayoutUpdate(targetW, targetH, expanded)
            return
        }

        // Pre-expand window bounds so spring overshoot never clips
        val windowW = maxOf(currentW, targetW) + dp(12)
        val windowH = maxOf(currentH, targetH) + dp(12)
        onRequestLayoutUpdate(windowW, windowH, expanded)

        val startW = currentW
        val startH = currentH
        val startR = pillBackground.cornerRadius

        widthAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 320L
            interpolator = OvershootInterpolator(0.95f)
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                currentW = (startW + (targetW - startW) * f).toInt().coerceAtLeast(dp(60))
                currentH = (startH + (targetH - startH) * f).toInt().coerceAtLeast(dp(28))
                val r = startR + (targetRadius - startR) * f.coerceIn(0f, 1f)
                pillBackground.cornerRadius = r
                val lp = layoutParams
                if (lp != null) {
                    lp.width = currentW
                    lp.height = currentH
                    layoutParams = lp
                }
                invalidateOutline()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    currentW = targetW
                    currentH = targetH
                    pillBackground.cornerRadius = targetRadius
                    invalidateOutline()
                    onRequestLayoutUpdate(targetW, targetH, expanded)
                }
            })
            start()
        }
    }

    // ---------- View Builders ----------

    private fun buildIdleView() {
        idleView.orientation = LinearLayout.HORIZONTAL
        idleView.gravity = Gravity.CENTER_VERTICAL
        idleView.setPadding(dp(12), 0, dp(12), 0)

        // Subtle left lens indicator dot
        val dot = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1D263B"))
                setStroke(dp(1), Color.parseColor("#354873"))
            }
        }
        idleView.addView(dot, LinearLayout.LayoutParams(dp(9), dp(9)))

        val spacer = View(context)
        idleView.addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))

        // Tiny subtle status accent on right
        val accent = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2A2A35"))
            }
        }
        idleView.addView(accent, LinearLayout.LayoutParams(dp(6), dp(6)))
    }

    private fun buildCompactMusicView() {
        compactMusicView.orientation = LinearLayout.HORIZONTAL
        compactMusicView.gravity = Gravity.CENTER_VERTICAL
        compactMusicView.setPadding(dp(8), dp(4), dp(12), dp(4))

        compactArt.scaleType = ImageView.ScaleType.CENTER_CROP
        compactArt.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(9).toFloat()
            setColor(Color.parseColor("#202438"))
        }
        compactArt.clipToOutline = true
        compactMusicView.addView(compactArt, LinearLayout.LayoutParams(dp(22), dp(22)))

        val spacer = View(context)
        compactMusicView.addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))

        compactMusicView.addView(compactWave, LinearLayout.LayoutParams(dp(24), dp(16)))
    }

    private fun buildCompactNotifView() {
        compactNotifView.orientation = LinearLayout.HORIZONTAL
        compactNotifView.gravity = Gravity.CENTER_VERTICAL
        compactNotifView.setPadding(dp(12), dp(8), dp(14), dp(8))

        compactNotifIcon.scaleType = ImageView.ScaleType.FIT_CENTER
        compactNotifView.addView(compactNotifIcon, LinearLayout.LayoutParams(dp(34), dp(34)).apply {
            marginEnd = dp(10)
        })

        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        compactNotifTitle.setTextColor(Color.WHITE)
        compactNotifTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        compactNotifTitle.setTypeface(null, Typeface.BOLD)
        compactNotifTitle.maxLines = 1
        compactNotifTitle.ellipsize = TextUtils.TruncateAt.END

        compactNotifText.setTextColor(Color.parseColor("#B9BAC8"))
        compactNotifText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        compactNotifText.maxLines = 1
        compactNotifText.ellipsize = TextUtils.TruncateAt.END

        col.addView(compactNotifTitle)
        col.addView(compactNotifText)
        compactNotifView.addView(col, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
    }

    private val musicExpandedView by lazy { buildExpandedMusicView() }
    private val notifExpandedView by lazy { buildExpandedNotifView() }

    private fun buildExpandedRoot() {
        expandedRoot.orientation = LinearLayout.VERTICAL
        expandedRoot.setPadding(dp(16), dp(14), dp(16), dp(10))

        buildControlsGrid()
        buildAppsGrid()

        expandedRoot.addView(
            expandedBody,
            LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f)
        )

        expandedTabBar.orientation = LinearLayout.HORIZONTAL
        expandedTabBar.gravity = Gravity.CENTER
        expandedTabBar.setPadding(0, dp(8), 0, 0)
        expandedRoot.addView(
            expandedTabBar,
            LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        )
    }

    private fun showExpandedChild(child: View) {
        expandedBody.removeAllViews()
        (child.parent as? ViewGroup)?.removeView(child)
        expandedBody.addView(child, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    private fun buildExpandedMusicView(): LinearLayout {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        // Top row: album art + metadata + wave
        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener {
                performHaptic()
                IslandEventBus.sendMediaCommand(MediaCommand.OpenPlayer)
                collapseToDefault()
            }
        }

        musicArt.scaleType = ImageView.ScaleType.CENTER_CROP
        musicArt.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(12).toFloat()
            setColor(Color.parseColor("#1D2233"))
        }
        musicArt.clipToOutline = true
        topRow.addView(musicArt, LinearLayout.LayoutParams(dp(48), dp(48)).apply {
            marginEnd = dp(12)
        })

        val metaCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        musicTitle.setTextColor(Color.WHITE)
        musicTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
        musicTitle.setTypeface(null, Typeface.BOLD)
        musicTitle.maxLines = 1
        musicTitle.ellipsize = TextUtils.TruncateAt.END

        musicArtist.setTextColor(Color.parseColor("#A5A7B8"))
        musicArtist.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        musicArtist.maxLines = 1
        musicArtist.ellipsize = TextUtils.TruncateAt.END

        metaCol.addView(musicTitle)
        metaCol.addView(musicArtist)
        topRow.addView(metaCol, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        topRow.addView(musicWave, LinearLayout.LayoutParams(dp(26), dp(20)))
        root.addView(topRow, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        // SeekBar + timestamps
        val progressRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(2))
        }
        musicElapsed.setTextColor(Color.parseColor("#8D90A3"))
        musicElapsed.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
        musicDuration.setTextColor(Color.parseColor("#8D90A3"))
        musicDuration.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)

        musicSeekBar.max = 1000
        musicSeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser && currentMedia.durationMs > 0) {
                    val target = (currentMedia.durationMs * progress) / 1000L
                    musicElapsed.text = formatTime(target)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                userSeeking = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                userSeeking = false
                if (currentMedia.durationMs > 0 && seekBar != null) {
                    val target = (currentMedia.durationMs * seekBar.progress) / 1000L
                    IslandEventBus.sendMediaCommand(MediaCommand.SeekTo(target))
                }
            }
        })

        progressRow.addView(musicElapsed)
        progressRow.addView(musicSeekBar, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = dp(6)
            marginEnd = dp(6)
        })
        progressRow.addView(musicDuration)
        root.addView(progressRow, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        // Transport controls
        val controlsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        }

        val prevBtn = makeCircleIconButton("⏮", 18f, false) {
            performHaptic()
            IslandEventBus.sendMediaCommand(MediaCommand.Previous)
        }
        musicPlayBtn.text = "▶"
        musicPlayBtn.setTextColor(Color.BLACK)
        musicPlayBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        musicPlayBtn.gravity = Gravity.CENTER
        musicPlayBtn.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.WHITE)
        }
        musicPlayBtn.setOnClickListener {
            performHaptic()
            IslandEventBus.sendMediaCommand(MediaCommand.PlayPause)
        }
        val nextBtn = makeCircleIconButton("⏭", 18f, false) {
            performHaptic()
            IslandEventBus.sendMediaCommand(MediaCommand.Next)
        }

        controlsRow.addView(prevBtn, LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(18) })
        controlsRow.addView(musicPlayBtn, LinearLayout.LayoutParams(dp(46), dp(46)))
        controlsRow.addView(nextBtn, LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginStart = dp(18) })
        root.addView(controlsRow, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        return root
    }

    private fun buildControlsGrid() {
        controlsGrid.columnCount = 3
        controlsGrid.rowCount = 2
        controlsGrid.removeAllViews()
        controlTileLabels.clear()

        val items = currentConfig.quickControls.take(6)
        items.forEachIndexed { index, id ->
            val tile = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(6), dp(10), dp(6), dp(10))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(16).toFloat()
                    setColor(Color.parseColor("#181A22"))
                }
                setOnClickListener {
                    performHaptic()
                    QuickControlActions.execute(context, id)
                    updateControlTileStates()
                    if (id != QuickControlId.FLASHLIGHT && id != QuickControlId.RINGER) {
                        collapseToDefault()
                    }
                }
            }

            val iconTv = TextView(context).apply {
                text = controlEmoji(id)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                gravity = Gravity.CENTER
            }
            val labelTv = TextView(context).apply {
                text = id.label
                setTextColor(Color.parseColor("#E5E7F0"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                gravity = Gravity.CENTER
                setPadding(0, dp(4), 0, 0)
                maxLines = 1
            }

            tile.addView(iconTv)
            tile.addView(labelTv)

            val lp = GridLayout.LayoutParams(
                GridLayout.spec(index / 3, 1f),
                GridLayout.spec(index % 3, 1f)
            ).apply {
                width = 0
                height = dp(66)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            controlsGrid.addView(tile, lp)
            controlTileLabels[id] = tile to labelTv
        }
    }

    private fun updateControlTileStates() {
        val torchTile = controlTileLabels[QuickControlId.FLASHLIGHT]
        if (torchTile != null) {
            val bg = torchTile.first.background as? GradientDrawable
            bg?.setColor(if (torchOn) Color.parseColor("#F59E0B") else Color.parseColor("#181A22"))
            torchTile.second.setTextColor(if (torchOn) Color.BLACK else Color.parseColor("#E5E7F0"))
            torchTile.second.text = if (torchOn) "Torch On" else "Torch"
        }

        val ringerTile = controlTileLabels[QuickControlId.RINGER]
        if (ringerTile != null) {
            ringerTile.second.text = QuickControlActions.getRingerLabel(context)
        }
    }

    private fun buildAppsGrid() {
        appsGrid.columnCount = 3
        appsGrid.rowCount = 2
    }

    private fun populateAppsGrid() {
        val pkgs = currentConfig.quickAppPackages.take(6)
        val key = pkgs.joinToString(",")
        if (key == appsLoadedKey && appsGrid.childCount > 0) return
        appsLoadedKey = key
        appsGrid.removeAllViews()

        if (pkgs.isEmpty()) {
            val emptyTv = TextView(context).apply {
                text = "Add Quick Apps in the\nFeatures tab of Dynamic Island"
                setTextColor(Color.parseColor("#9DA1B3"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                gravity = Gravity.CENTER
            }
            val lp = GridLayout.LayoutParams(
                GridLayout.spec(0, 2, 1f),
                GridLayout.spec(0, 3, 1f)
            ).apply {
                width = 0
                height = dp(132)
            }
            appsGrid.addView(emptyTv, lp)
            return
        }

        val pm = context.packageManager
        pkgs.forEachIndexed { index, pkg ->
            val label = try {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            } catch (_: Exception) {
                pkg.substringAfterLast(".")
            }
            val icon = try {
                pm.getApplicationIcon(pkg)
            } catch (_: Exception) {
                null
            }

            val cell = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(8), dp(4), dp(8))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(16).toFloat()
                    setColor(Color.parseColor("#161820"))
                }
                setOnClickListener {
                    performHaptic()
                    QuickControlActions.launchApp(context, pkg)
                    collapseToDefault()
                }
            }

            val iv = ImageView(context).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                if (icon != null) setImageDrawable(icon)
            }
            val tv = TextView(context).apply {
                text = label
                setTextColor(Color.parseColor("#E5E7F0"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
                setPadding(0, dp(4), 0, 0)
            }

            cell.addView(iv, LinearLayout.LayoutParams(dp(34), dp(34)))
            cell.addView(tv, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

            val lp = GridLayout.LayoutParams(
                GridLayout.spec(index / 3, 1f),
                GridLayout.spec(index % 3, 1f)
            ).apply {
                width = 0
                height = dp(66)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            appsGrid.addView(cell, lp)
        }
    }

    private fun buildExpandedNotifView(): LinearLayout {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(2), 0, 0)
        }

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        notifIconExp.scaleType = ImageView.ScaleType.FIT_CENTER
        header.addView(notifIconExp, LinearLayout.LayoutParams(dp(36), dp(36)).apply {
            marginEnd = dp(10)
        })
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        notifAppExp.setTextColor(Color.parseColor("#8CA8FF"))
        notifAppExp.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        notifAppExp.setTypeface(null, Typeface.BOLD)
        notifTitleExp.setTextColor(Color.WHITE)
        notifTitleExp.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        notifTitleExp.setTypeface(null, Typeface.BOLD)
        notifTitleExp.maxLines = 1
        notifTitleExp.ellipsize = TextUtils.TruncateAt.END
        col.addView(notifAppExp)
        col.addView(notifTitleExp)
        header.addView(col, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        root.addView(header)

        notifTextExp.setTextColor(Color.parseColor("#CFD2E0"))
        notifTextExp.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        notifTextExp.maxLines = 2
        notifTextExp.ellipsize = TextUtils.TruncateAt.END
        notifTextExp.setPadding(0, dp(8), 0, dp(10))
        root.addView(notifTextExp)

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        val dismissBtn = makePillActionButton("Dismiss", "#1E202B", "#D1D4E0") {
            performHaptic()
            IslandEventBus.clearNotification()
            collapseToDefault()
        }
        val openBtn = makePillActionButton("Open", "#4F8CFF", "#FFFFFF") {
            performHaptic()
            val notif = currentNotification
            try {
                if (notif?.contentIntent != null) {
                    notif.contentIntent.send()
                } else if (!notif?.packageName.isNullOrBlank()) {
                    QuickControlActions.launchApp(context, notif!!.packageName)
                }
            } catch (_: Exception) {
            }
            collapseToDefault()
        }
        btnRow.addView(dismissBtn, LinearLayout.LayoutParams(0, dp(34), 1f).apply { marginEnd = dp(8) })
        btnRow.addView(openBtn, LinearLayout.LayoutParams(0, dp(34), 1f))
        root.addView(btnRow)

        return root
    }

    private fun refreshTabBar() {
        expandedTabBar.removeAllViews()
        if (currentConfig.musicEnabled) {
            expandedTabBar.addView(makeTabChip("Music", currentMode == IslandMode.EXPANDED_MUSIC) {
                performHaptic()
                applyMode(IslandMode.EXPANDED_MUSIC, animate = true)
            })
        }
        if (currentConfig.quickControlsEnabled) {
            expandedTabBar.addView(makeTabChip("Controls", currentMode == IslandMode.EXPANDED_CONTROLS) {
                performHaptic()
                applyMode(IslandMode.EXPANDED_CONTROLS, animate = true)
            })
        }
        if (currentConfig.quickAppsEnabled) {
            expandedTabBar.addView(makeTabChip("Apps", currentMode == IslandMode.EXPANDED_APPS) {
                performHaptic()
                applyMode(IslandMode.EXPANDED_APPS, animate = true)
            })
        }
        val closeChip = makeTabChip("✕", false) {
            performHaptic()
            collapseToDefault()
        }
        expandedTabBar.addView(closeChip)
    }

    private fun bindMusicViews() {
        if (currentMedia.hasTrack) {
            musicTitle.text = currentMedia.title.ifBlank { "Now Playing" }
            musicArtist.text = currentMedia.artist.ifBlank { "Active Media" }
        } else {
            musicTitle.text = "Nothing playing"
            musicArtist.text = "Play Spotify, YouTube Music, or any player"
        }

        val art: Bitmap? = currentMedia.albumArt
        if (art != null) {
            compactArt.setImageBitmap(art)
            musicArt.setImageBitmap(art)
        } else {
            compactArt.setImageDrawable(null)
            musicArt.setImageDrawable(null)
        }

        musicPlayBtn.text = if (currentMedia.isPlaying) "❚❚" else "▶"
        compactWave.setAnimating(currentMode == IslandMode.COMPACT_MUSIC && currentMedia.isPlaying && currentConfig.showMediaWave)
        musicWave.setAnimating(currentMode == IslandMode.EXPANDED_MUSIC && currentMedia.isPlaying && currentConfig.showMediaWave)

        if (!userSeeking) {
            if (currentMedia.durationMs > 0) {
                val p = ((currentMedia.positionMs * 1000L) / currentMedia.durationMs).toInt().coerceIn(0, 1000)
                musicSeekBar.progress = p
                musicElapsed.text = formatTime(currentMedia.positionMs)
                musicDuration.text = formatTime(currentMedia.durationMs)
            } else {
                musicSeekBar.progress = 0
                musicElapsed.text = "0:00"
                musicDuration.text = "0:00"
            }
        }
    }

    private fun bindNotificationViews(notif: NotificationInfo) {
        compactNotifTitle.text = notif.title
        compactNotifText.text = notif.text.ifBlank { notif.appName }
        notifAppExp.text = notif.appName.uppercase()
        notifTitleExp.text = notif.title
        notifTextExp.text = notif.text.ifBlank { "Tap Open to view this notification." }
        if (notif.appIcon != null) {
            compactNotifIcon.setImageDrawable(notif.appIcon)
            notifIconExp.setImageDrawable(notif.appIcon)
        } else {
            compactNotifIcon.setImageDrawable(null)
            notifIconExp.setImageDrawable(null)
        }
    }

    private fun makeCircleIconButton(text: String, sp: Float, filled: Boolean, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            this.text = text
            setTextColor(if (filled) Color.BLACK else Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (filled) Color.WHITE else Color.parseColor("#1B1D26"))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun makePillActionButton(text: String, bgHex: String, fgHex: String, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            this.text = text
            setTextColor(Color.parseColor(fgHex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(17).toFloat()
                setColor(Color.parseColor(bgHex))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun makeTabChip(label: String, selected: Boolean, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(if (selected) Color.BLACK else Color.parseColor("#B5B8C8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(5), dp(14), dp(5))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(if (selected) Color.WHITE else Color.parseColor("#191B24"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(4)
                marginEnd = dp(4)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun controlEmoji(id: QuickControlId): String = when (id) {
        QuickControlId.FLASHLIGHT -> "🔦"
        QuickControlId.RINGER -> "🔔"
        QuickControlId.INTERNET -> "📶"
        QuickControlId.BLUETOOTH -> "ᛒ"
        QuickControlId.VOLUME -> "🔊"
        QuickControlId.CAMERA -> "📷"
        QuickControlId.DND -> "🌙"
        QuickControlId.SETTINGS -> "⚙️"
    }

    private fun formatTime(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val min = totalSec / 60L
        val sec = totalSec % 60L
        return "%d:%02d".format(min, sec)
    }

    private fun performHaptic() {
        if (!currentConfig.hapticFeedback) return
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(18L)
            }
        } catch (_: Exception) {
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}

/** Tiny, battery-friendly animated audio equalizer bars */
class EqualizerWaveView(context: Context) : View(context) {
    private val barColors = intArrayOf(
        Color.parseColor("#A78BFA"),
        Color.parseColor("#4F8CFF"),
        Color.parseColor("#34D399"),
        Color.parseColor("#F472B6")
    )
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private var animating = false
    private var phase = 0f

    private val ticker = object : Runnable {
        override fun run() {
            if (!animating) return
            phase += 0.25f
            invalidate()
            postDelayed(this, 60L)
        }
    }

    fun setAnimating(active: Boolean) {
        if (animating == active) return
        animating = active
        removeCallbacks(ticker)
        if (active) {
            post(ticker)
        } else {
            invalidate()
        }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(ticker)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val count = barColors.size
        val barWidth = width / (count * 2f - 1f)
        val centerY = height / 2f
        val maxHalf = height * 0.45f

        for (i in 0 until count) {
            paint.color = barColors[i]
            val factor = if (animating) {
                (0.32f + 0.68f * ((sin(phase + i * 1.15f) + 1f) / 2f))
            } else {
                0.22f + (i % 2) * 0.14f
            }
            val half = maxHalf * factor
            val left = i * barWidth * 2f
            canvas.drawRoundRect(
                left,
                centerY - half,
                left + barWidth,
                centerY + half,
                barWidth / 2f,
                barWidth / 2f,
                paint
            )
        }
    }
}
