package com.dynamicnotch.app.overlay

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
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
import android.view.KeyEvent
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
import com.dynamicnotch.app.data.BatteryInfo
import com.dynamicnotch.app.data.IslandAlert
import com.dynamicnotch.app.data.IslandConfig
import com.dynamicnotch.app.data.IslandEventBus
import com.dynamicnotch.app.data.IslandMode
import com.dynamicnotch.app.data.QuickControlId
import com.dynamicnotch.app.data.TimerCommand
import com.dynamicnotch.app.data.TimerInfo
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
    private var currentMode = IslandMode.IDLE
    private var isMusicPlaying = false
    private var torchOn = false
    private var currentBattery = BatteryInfo()
    private var currentTimer = TimerInfo()

    private var widthAnimator: ValueAnimator? = null
    private var currentW = dp(128)
    private var currentH = dp(34)

    // Sub-containers
    private val contentHost = FrameLayout(context)
    private val idleView = LinearLayout(context)
    private val compactMusicView = LinearLayout(context)
    private val compactTimerView = LinearLayout(context)
    private val alertBannerView = LinearLayout(context)
    private val expandedRoot = LinearLayout(context)
    private val expandedBody = FrameLayout(context)
    private val expandedTabBar = LinearLayout(context)

    // Dynamic widgets
    private val compactWave = EqualizerWaveView(context)
    private val compactTimerText = TextView(context)
    private val alertBadge = TextView(context)
    private val alertTitle = TextView(context)
    private val alertSubtitle = TextView(context)

    // Expanded music widgets
    private val musicWave = EqualizerWaveView(context)
    private val musicStatusTitle = TextView(context)
    private val musicStatusSubtitle = TextView(context)
    private val musicVolumeBar = SeekBar(context)
    private val musicVolumeLabel = TextView(context)
    private val musicPlayBtn = TextView(context)
    private var userSeekingVolume = false

    // Expanded controls
    private val controlsGrid = GridLayout(context)
    private val controlTileLabels = mutableMapOf<QuickControlId, Pair<LinearLayout, TextView>>()

    // Expanded timer
    private val timerBigText = TextView(context)
    private val timerToggleBtn = TextView(context)

    // Expanded apps
    private val appsGrid = GridLayout(context)
    private var appsLoadedKey = ""

    private val autoCollapseRunnable = Runnable {
        if (currentMode == IslandMode.ALERT_BANNER) {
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
        buildCompactTimerView()
        buildAlertBannerView()
        buildExpandedRoot()

        applyMode(IslandMode.IDLE, animate = false)

        setOnClickListener {
            performHaptic()
            when (currentMode) {
                IslandMode.IDLE -> {
                    when {
                        currentConfig.timerEnabled && currentTimer.isActive -> applyMode(IslandMode.EXPANDED_TIMER, true)
                        currentConfig.musicEnabled && isMusicPlaying -> applyMode(IslandMode.EXPANDED_MUSIC, true)
                        currentConfig.quickControlsEnabled -> applyMode(IslandMode.EXPANDED_CONTROLS, true)
                        currentConfig.musicEnabled -> applyMode(IslandMode.EXPANDED_MUSIC, true)
                        currentConfig.quickAppsEnabled -> applyMode(IslandMode.EXPANDED_APPS, true)
                    }
                }
                IslandMode.COMPACT_MUSIC -> applyMode(IslandMode.EXPANDED_MUSIC, true)
                IslandMode.COMPACT_TIMER -> applyMode(IslandMode.EXPANDED_TIMER, true)
                IslandMode.ALERT_BANNER -> collapseToDefault()
                else -> Unit
            }
        }

        setOnLongClickListener {
            performHaptic()
            if (isExpandedMode(currentMode)) {
                collapseToDefault()
            } else if (currentConfig.quickControlsEnabled) {
                applyMode(IslandMode.EXPANDED_CONTROLS, true)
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
        if (currentMode == IslandMode.IDLE) {
            applyMode(IslandMode.IDLE, animate = false)
        }
        refreshTabBar()
    }

    fun updateMusicActive(playing: Boolean) {
        if (isMusicPlaying == playing) return
        isMusicPlaying = playing
        bindMusicViews()
        if (!currentConfig.musicEnabled) return

        when (currentMode) {
            IslandMode.IDLE -> if (playing) applyMode(IslandMode.COMPACT_MUSIC, true)
            IslandMode.COMPACT_MUSIC -> if (!playing) collapseToDefault()
            else -> Unit
        }
    }

    fun updateBattery(info: BatteryInfo) {
        currentBattery = info
        if (currentMode == IslandMode.EXPANDED_MUSIC) bindMusicViews()
    }

    fun updateTimer(info: TimerInfo) {
        currentTimer = info
        compactTimerText.text = info.formatted()
        timerBigText.text = info.formatted()
        timerToggleBtn.text = if (info.isRunning) "Pause" else "Start"

        if (!currentConfig.timerEnabled) return

        when (currentMode) {
            IslandMode.IDLE, IslandMode.COMPACT_MUSIC -> {
                if (info.isActive && info.isRunning) {
                    applyMode(IslandMode.COMPACT_TIMER, true)
                }
            }
            IslandMode.COMPACT_TIMER -> {
                if (!info.isActive) collapseToDefault()
            }
            else -> Unit
        }
    }

    fun showAlert(alert: IslandAlert) {
        alertBadge.text = alert.badgeText.ifBlank { "●" }
        alertBadge.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.argb(46, Color.red(alert.accentColor), Color.green(alert.accentColor), Color.blue(alert.accentColor)))
        }
        alertBadge.setTextColor(alert.accentColor)
        alertTitle.text = alert.title
        alertSubtitle.text = alert.subtitle

        handler.removeCallbacks(autoCollapseRunnable)
        if (!isExpandedMode(currentMode)) {
            applyMode(IslandMode.ALERT_BANNER, true)
            val delayMs = currentConfig.autoCollapseSeconds.coerceIn(3, 12) * 1000L
            handler.postDelayed(autoCollapseRunnable, delayMs)
        }
    }

    fun updateTorchState(enabled: Boolean) {
        torchOn = enabled
        updateControlTileStates()
    }

    fun collapseToDefault() {
        handler.removeCallbacks(autoCollapseRunnable)
        val next = when {
            currentConfig.timerEnabled && currentTimer.isActive && currentTimer.isRunning -> IslandMode.COMPACT_TIMER
            currentConfig.musicEnabled && isMusicPlaying -> IslandMode.COMPACT_MUSIC
            else -> IslandMode.IDLE
        }
        applyMode(next, true)
    }

    fun isExpanded(): Boolean = isExpandedMode(currentMode)

    private fun isExpandedMode(mode: IslandMode): Boolean {
        return mode == IslandMode.EXPANDED_MUSIC ||
            mode == IslandMode.EXPANDED_CONTROLS ||
            mode == IslandMode.EXPANDED_APPS ||
            mode == IslandMode.EXPANDED_TIMER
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
            }
            IslandMode.COMPACT_TIMER -> {
                targetW = dp((currentConfig.widthDp + 74).coerceAtLeast(198))
                targetH = dp(currentConfig.heightDp.coerceAtLeast(36))
                targetRadius = targetH / 2f
                compactTimerText.text = currentTimer.formatted()
                contentHost.addView(compactTimerView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            }
            IslandMode.ALERT_BANNER -> {
                targetW = dp(312)
                targetH = dp(58)
                targetRadius = dp(28).toFloat()
                contentHost.addView(alertBannerView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            }
            IslandMode.EXPANDED_MUSIC -> {
                targetW = dp(338)
                targetH = dp(196)
                targetRadius = dp(32).toFloat()
                showExpandedChild(musicExpandedView)
                contentHost.addView(expandedRoot, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
                bindMusicViews()
                refreshTabBar()
            }
            IslandMode.EXPANDED_CONTROLS -> {
                targetW = dp(338)
                targetH = dp(212)
                targetRadius = dp(32).toFloat()
                updateControlTileStates()
                showExpandedChild(controlsGrid)
                contentHost.addView(expandedRoot, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
                refreshTabBar()
            }
            IslandMode.EXPANDED_APPS -> {
                targetW = dp(338)
                targetH = dp(212)
                targetRadius = dp(32).toFloat()
                populateAppsGrid()
                showExpandedChild(appsGrid)
                contentHost.addView(expandedRoot, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
                refreshTabBar()
            }
            IslandMode.EXPANDED_TIMER -> {
                targetW = dp(338)
                targetH = dp(196)
                targetRadius = dp(32).toFloat()
                timerBigText.text = if (currentTimer.isActive) currentTimer.formatted() else "05:00"
                timerToggleBtn.text = if (currentTimer.isRunning) "Pause" else "Start"
                showExpandedChild(timerExpandedView)
                contentHost.addView(expandedRoot, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
                refreshTabBar()
            }
        }

        compactWave.setAnimating(mode == IslandMode.COMPACT_MUSIC && isMusicPlaying && currentConfig.showMediaWave)
        musicWave.setAnimating(mode == IslandMode.EXPANDED_MUSIC && isMusicPlaying && currentConfig.showMediaWave)

        animateToSize(targetW, targetH, targetRadius, animate)
    }

    private fun animateToSize(targetW: Int, targetH: Int, targetRadius: Float, animate: Boolean) {
        widthAnimator?.cancel()
        val expanded = isExpandedMode(currentMode)

        if (!animate) {
            currentW = targetW
            currentH = targetH
            pillBackground.cornerRadius = targetRadius
            invalidateOutline()
            onRequestLayoutUpdate(targetW, targetH, expanded)
            return
        }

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

        val dot = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1D263B"))
                setStroke(dp(1), Color.parseColor("#354873"))
            }
        }
        idleView.addView(dot, LinearLayout.LayoutParams(dp(9), dp(9)))
        idleView.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        val rightDot = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2A2A35"))
            }
        }
        idleView.addView(rightDot, LinearLayout.LayoutParams(dp(6), dp(6)))
    }

    private fun buildCompactMusicView() {
        compactMusicView.orientation = LinearLayout.HORIZONTAL
        compactMusicView.gravity = Gravity.CENTER_VERTICAL
        compactMusicView.setPadding(dp(10), dp(4), dp(12), dp(4))

        val icon = TextView(context).apply {
            text = "♪"
            setTextColor(Color.parseColor("#A78BFA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#231D3A"))
            }
        }
        compactMusicView.addView(icon, LinearLayout.LayoutParams(dp(22), dp(22)))
        compactMusicView.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        compactMusicView.addView(compactWave, LinearLayout.LayoutParams(dp(26), dp(16)))
    }

    private fun buildCompactTimerView() {
        compactTimerView.orientation = LinearLayout.HORIZONTAL
        compactTimerView.gravity = Gravity.CENTER_VERTICAL
        compactTimerView.setPadding(dp(12), dp(4), dp(12), dp(4))

        val icon = TextView(context).apply {
            text = "⏱"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        compactTimerText.setTextColor(Color.parseColor("#FBBF24"))
        compactTimerText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        compactTimerText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
        compactTimerView.addView(icon)
        compactTimerView.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        compactTimerView.addView(compactTimerText)
    }

    private fun buildAlertBannerView() {
        alertBannerView.orientation = LinearLayout.HORIZONTAL
        alertBannerView.gravity = Gravity.CENTER_VERTICAL
        alertBannerView.setPadding(dp(12), dp(8), dp(14), dp(8))

        alertBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
        alertBadge.gravity = Gravity.CENTER
        alertBannerView.addView(alertBadge, LinearLayout.LayoutParams(dp(36), dp(36)).apply {
            marginEnd = dp(10)
        })

        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        alertTitle.setTextColor(Color.WHITE)
        alertTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        alertTitle.setTypeface(null, Typeface.BOLD)
        alertTitle.maxLines = 1
        alertTitle.ellipsize = TextUtils.TruncateAt.END

        alertSubtitle.setTextColor(Color.parseColor("#B5B8C8"))
        alertSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        alertSubtitle.maxLines = 1
        alertSubtitle.ellipsize = TextUtils.TruncateAt.END

        col.addView(alertTitle)
        col.addView(alertSubtitle)
        alertBannerView.addView(col, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
    }

    private val musicExpandedView by lazy { buildExpandedMusicView() }
    private val timerExpandedView by lazy { buildExpandedTimerView() }

    private fun buildExpandedRoot() {
        expandedRoot.orientation = LinearLayout.VERTICAL
        expandedRoot.setPadding(dp(14), dp(12), dp(14), dp(10))
        buildControlsGrid()
        buildAppsGrid()

        expandedRoot.addView(expandedBody, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        expandedTabBar.orientation = LinearLayout.HORIZONTAL
        expandedTabBar.gravity = Gravity.CENTER
        expandedTabBar.setPadding(0, dp(8), 0, 0)
        expandedRoot.addView(expandedTabBar, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    private fun showExpandedChild(child: View) {
        expandedBody.removeAllViews()
        (child.parent as? ViewGroup)?.removeView(child)
        expandedBody.addView(child, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    private fun buildExpandedMusicView(): LinearLayout {
        val root = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener {
                performHaptic()
                QuickControlActions.openMusicPlayer(context, currentConfig.favoriteMusicPackage)
                collapseToDefault()
            }
        }

        val artBox = TextView(context).apply {
            text = "♫"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#A78BFA"), Color.parseColor("#4F8CFF"))
            ).apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(12).toFloat()
            }
        }
        topRow.addView(artBox, LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginEnd = dp(12) })

        val metaCol = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        musicStatusTitle.setTextColor(Color.WHITE)
        musicStatusTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
        musicStatusTitle.setTypeface(null, Typeface.BOLD)
        musicStatusSubtitle.setTextColor(Color.parseColor("#A5A7B8"))
        musicStatusSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        metaCol.addView(musicStatusTitle)
        metaCol.addView(musicStatusSubtitle)
        topRow.addView(metaCol, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        topRow.addView(musicWave, LinearLayout.LayoutParams(dp(26), dp(20)))
        root.addView(topRow)

        // Volume slider row
        val volRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(4))
        }
        val volIcon = TextView(context).apply {
            text = "🔊"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        musicVolumeLabel.setTextColor(Color.parseColor("#9EA2B5"))
        musicVolumeLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        musicVolumeBar.max = 100
        musicVolumeBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    musicVolumeLabel.text = "$progress%"
                    QuickControlActions.setMusicVolumePercent(context, progress)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) { userSeekingVolume = true }
            override fun onStopTrackingTouch(seekBar: SeekBar?) { userSeekingVolume = false }
        })
        volRow.addView(volIcon)
        volRow.addView(musicVolumeBar, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = dp(6)
            marginEnd = dp(6)
        })
        volRow.addView(musicVolumeLabel)
        root.addView(volRow)

        // Media transport buttons
        val controlsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, 0)
        }
        val prevBtn = makeCircleBtn("⏮", false) {
            performHaptic()
            QuickControlActions.sendMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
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
            QuickControlActions.sendMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
        val nextBtn = makeCircleBtn("⏭", false) {
            performHaptic()
            QuickControlActions.sendMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)
        }
        controlsRow.addView(prevBtn, LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(18) })
        controlsRow.addView(musicPlayBtn, LinearLayout.LayoutParams(dp(46), dp(46)))
        controlsRow.addView(nextBtn, LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginStart = dp(18) })
        root.addView(controlsRow)

        return root
    }

    private fun buildExpandedTimerView(): LinearLayout {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        timerBigText.text = "05:00"
        timerBigText.setTextColor(Color.parseColor("#FBBF24"))
        timerBigText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 36f)
        timerBigText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
        timerBigText.gravity = Gravity.CENTER
        root.addView(timerBigText)

        // Preset pills
        val presetsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(10))
        }
        listOf(1 to "1m", 5 to "5m", 15 to "15m", 25 to "25m").forEach { (mins, label) ->
            val chip = makeSmallPill(label, "#1A1C26", "#D6D8E5") {
                performHaptic()
                IslandEventBus.sendTimerCommand(TimerCommand.Start(mins * 60, "$mins min Timer"))
            }
            presetsRow.addView(chip, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, dp(28)).apply {
                marginStart = dp(4)
                marginEnd = dp(4)
            })
        }
        root.addView(presetsRow)

        // Action row
        val actionsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val resetBtn = makeSmallPill("Reset", "#1E202B", "#CFD2E0") {
            performHaptic()
            IslandEventBus.sendTimerCommand(TimerCommand.Reset)
            timerBigText.text = "05:00"
        }
        timerToggleBtn.text = "Start"
        timerToggleBtn.setTextColor(Color.BLACK)
        timerToggleBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        timerToggleBtn.setTypeface(null, Typeface.BOLD)
        timerToggleBtn.gravity = Gravity.CENTER
        timerToggleBtn.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(17).toFloat()
            setColor(Color.parseColor("#FBBF24"))
        }
        timerToggleBtn.setOnClickListener {
            performHaptic()
            if (currentTimer.isActive) {
                IslandEventBus.sendTimerCommand(TimerCommand.TogglePause)
            } else {
                IslandEventBus.sendTimerCommand(TimerCommand.Start(5 * 60, "5 min Timer"))
            }
        }
        val plusBtn = makeSmallPill("+1m", "#1E202B", "#CFD2E0") {
            performHaptic()
            IslandEventBus.sendTimerCommand(TimerCommand.AddSeconds(60))
        }

        actionsRow.addView(resetBtn, LinearLayout.LayoutParams(0, dp(34), 1f).apply { marginEnd = dp(6) })
        actionsRow.addView(timerToggleBtn, LinearLayout.LayoutParams(0, dp(34), 1.3f).apply { marginEnd = dp(6) })
        actionsRow.addView(plusBtn, LinearLayout.LayoutParams(0, dp(34), 1f))
        root.addView(actionsRow, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        return root
    }

    private fun buildControlsGrid() {
        controlsGrid.columnCount = 3
        controlsGrid.rowCount = 2
        controlsGrid.removeAllViews()
        controlTileLabels.clear()

        currentConfig.quickControls.take(6).forEachIndexed { index, id ->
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
        controlTileLabels[QuickControlId.RINGER]?.second?.text = QuickControlActions.getRingerLabel(context)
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
                text = "Pin up to 6 apps in the\nFeatures tab of Dynamic Island"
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
            val icon = try { pm.getApplicationIcon(pkg) } catch (_: Exception) { null }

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

    private fun refreshTabBar() {
        expandedTabBar.removeAllViews()
        if (currentConfig.musicEnabled) {
            expandedTabBar.addView(makeTabChip("Music", currentMode == IslandMode.EXPANDED_MUSIC) {
                performHaptic()
                applyMode(IslandMode.EXPANDED_MUSIC, true)
            })
        }
        if (currentConfig.quickControlsEnabled) {
            expandedTabBar.addView(makeTabChip("Controls", currentMode == IslandMode.EXPANDED_CONTROLS) {
                performHaptic()
                applyMode(IslandMode.EXPANDED_CONTROLS, true)
            })
        }
        if (currentConfig.timerEnabled) {
            expandedTabBar.addView(makeTabChip("Timer", currentMode == IslandMode.EXPANDED_TIMER) {
                performHaptic()
                applyMode(IslandMode.EXPANDED_TIMER, true)
            })
        }
        if (currentConfig.quickAppsEnabled) {
            expandedTabBar.addView(makeTabChip("Apps", currentMode == IslandMode.EXPANDED_APPS) {
                performHaptic()
                applyMode(IslandMode.EXPANDED_APPS, true)
            })
        }
        expandedTabBar.addView(makeTabChip("✕", false) {
            performHaptic()
            collapseToDefault()
        })
    }

    private fun bindMusicViews() {
        musicStatusTitle.text = if (isMusicPlaying) "Now Playing" else "Music Control"
        val batSuffix = " · ${currentBattery.percent}%"
        musicStatusSubtitle.text = (if (isMusicPlaying) "Tap here to open player" else "Tap Play or open player") + batSuffix
        musicPlayBtn.text = if (isMusicPlaying) "❚❚" else "▶"

        if (!userSeekingVolume) {
            val vol = QuickControlActions.getMusicVolumePercent(context)
            musicVolumeBar.progress = vol
            musicVolumeLabel.text = "$vol%"
        }
        compactWave.setAnimating(currentMode == IslandMode.COMPACT_MUSIC && isMusicPlaying && currentConfig.showMediaWave)
        musicWave.setAnimating(currentMode == IslandMode.EXPANDED_MUSIC && isMusicPlaying && currentConfig.showMediaWave)
    }

    private fun makeCircleBtn(text: String, filled: Boolean, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            this.text = text
            setTextColor(if (filled) Color.BLACK else Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (filled) Color.WHITE else Color.parseColor("#1B1D26"))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun makeSmallPill(text: String, bgHex: String, fgHex: String, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            this.text = text
            setTextColor(Color.parseColor(fgHex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(12), 0, dp(12), 0)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor(bgHex))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun makeTabChip(label: String, selected: Boolean, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(if (selected) Color.BLACK else Color.parseColor("#B5B8C8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(if (selected) Color.WHITE else Color.parseColor("#191B24"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(3)
                marginEnd = dp(3)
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

class EqualizerWaveView(context: Context) : View(context) {
    private val barColors = intArrayOf(
        Color.parseColor("#A78BFA"),
        Color.parseColor("#4F8CFF"),
        Color.parseColor("#34D399"),
        Color.parseColor("#F472B6")
    )
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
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
        if (active) post(ticker) else invalidate()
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
            val factor = if (animating) (0.32f + 0.68f * ((sin(phase + i * 1.15f) + 1f) / 2f)) else (0.22f + (i % 2) * 0.14f)
            val half = maxHalf * factor
            val left = i * barWidth * 2f
            canvas.drawRoundRect(left, centerY - half, left + barWidth, centerY + half, barWidth / 2f, barWidth / 2f, paint)
        }
    }
}
