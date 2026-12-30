package com.ef50.ko.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.ef50.ko.R
import com.ef50.ko.SaveSlotManager
import com.ef50.ko.ui.ConsoleTheme.dp
import com.ef50.ko.ui.ConsoleTheme.styleBody
import com.ef50.ko.ui.ConsoleTheme.styleLabel
import com.ef50.ko.ui.ConsoleTheme.styleTitle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Translucent Minimal Flat Dark overlay shown over a paused retro game.
 * Gives instant access to Resume, Restart, Multi-Slot Save States (1-4 with thumbnails),
 * live Brightness & Audio Mute, Key Detector & Mapper, and Save & Exit to Home.
 */
internal class InGameMenuOverlay(
    context: Context,
    private val gameTitle: String,
    private val platform: String?,
    private val sleepTimerLabel: String = "",
    initialBrightness: Float = -1f,
    initialMuted: Boolean = false,
    initialVideoMode: Int = 0,
    private val shaderOptions: List<String> = emptyList(),
    initialShaderIdx: Int = 0,
    private val defaultShaderIdx: Int = -1,
    private val bezelOptions: List<String> = emptyList(),
    initialBezelIdx: Int = 0,
    private val defaultBezelIdx: Int = -1,
    initialActiveCheatCount: Int = 0,
    private val onResume: () -> Unit,
    private val onRestartGame: (() -> Unit)? = null,
    private val onListSlots: (() -> List<SaveSlotManager.SlotInfo>)? = null,
    private val onSaveSlot: ((slotIndex: Int, onDone: (List<SaveSlotManager.SlotInfo>) -> Unit) -> Unit)? = null,
    private val onLoadSlot: ((slotIndex: Int) -> Unit)? = null,
    private val onDeleteSlot: ((slotIndex: Int, onDone: (List<SaveSlotManager.SlotInfo>) -> Unit) -> Unit)? = null,
    private val onLoadCheats: ((onDone: (List<CheatSource>) -> Unit) -> Unit)? = null,
    private val onRefreshCheats: ((onDone: (List<CheatSource>) -> Unit) -> Unit)? = null,
    private val onToggleCheat: ((desc: String, code: String) -> Boolean)? = null,
    private val onClearCheats: (() -> Unit)? = null,
    private val onVideoModeChanged: ((mode: Int) -> Unit)? = null,
    private val onShaderChanged: ((index: Int) -> Unit)? = null,
    private val onBezelChanged: ((index: Int) -> Unit)? = null,
    private val onBrightnessChanged: ((fraction: Float) -> Unit)? = null,
    private val onToggleMute: (() -> Boolean)? = null,
    private val onOpenKeyMapper: () -> Unit,
    private val onSaveAndExit: () -> Unit,
) : FrameLayout(context) {

    data class CheatEntry(val desc: String, val code: String, var enabled: Boolean)
    data class CheatSource(val label: String, val cheats: List<CheatEntry>)

    companion object {
        private val BRIGHTNESS_STEPS = floatArrayOf(-1f, 0.10f, 0.25f, 0.40f, 0.55f, 0.70f, 0.85f, 1.0f)
        private val BRIGHTNESS_LABELS = arrayOf("Auto", "10%", "25%", "40%", "55%", "70%", "85%", "100%")
        private val VIDEO_MODE_LABELS = arrayOf("INTEGER", "ORIGINAL", "STRETCH")

        internal fun formatOptionWithDefault(label: String, index: Int, defaultIndex: Int): String =
            if (defaultIndex >= 0 && index == defaultIndex) "$label (Default)" else label

        internal fun formatActiveCheatsBadge(count: Int): String? =
            if (count > 0) "$count ON" else null
    }

    private data class Item(
        val icon: Int,
        val label: String,
        val hint: String,
        val titleBadge: (() -> String?)? = null,
        val valueText: (() -> String)? = null,
        val onAdjust: ((dir: Int) -> Unit)? = null,
        val danger: Boolean = false,
        val run: () -> Unit,
    )

    private var activeCheatCount = initialActiveCheatCount.coerceAtLeast(0)

    private var brightnessIdx = findClosestBrightnessIndex(initialBrightness)
    private var videoModeIdx = initialVideoMode.coerceIn(0, VIDEO_MODE_LABELS.lastIndex)
    private var shaderIdx = if (shaderOptions.isEmpty()) 0 else initialShaderIdx.coerceIn(0, shaderOptions.lastIndex)
    private var bezelIdx = if (bezelOptions.isEmpty()) 0 else initialBezelIdx.coerceIn(0, bezelOptions.lastIndex)
    private var muted = initialMuted
    private var showingSlots = false
    private var showingCheats = false
    private var cheatsLoading = false
    private var cheatSources: List<CheatSource> = emptyList()
    private var cheatSourceIdx = 0
    private var cheatSelected = 0
    private var selected = 0
    private var slotSelected = 0
    private var slotActionIdx = 0 // 0=Save, 1=Load, 2=Delete
    private var slots: List<SaveSlotManager.SlotInfo> = emptyList()
    private val timeFmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())

    private val card = LinearLayout(context)
    private val headLabel = TextView(context)
    private val bodyScroll = object : android.widget.ScrollView(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val maxH = (resources.displayMetrics.heightPixels * 0.62f).toInt().coerceAtLeast(dp(context, 180))
            val specH = MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST)
            super.onMeasure(widthMeasureSpec, specH)
        }
    }
    private val bodyBox = LinearLayout(context)
    private val hintText = TextView(context)
    private val rowViews = ArrayList<LinearLayout>()
    private val titleBadgeViews = HashMap<Int, TextView>()
    private val valueViews = HashMap<Int, TextView>()
    private val slotRowViews = ArrayList<LinearLayout>()
    private val slotActionViews = ArrayList<List<TextView>>()
    private val cheatRowViews = ArrayList<LinearLayout>()
    private val cheatValueViews = HashMap<Int, TextView>()
    private val items = ArrayList<Item>()

    init {
        setBackgroundColor(ConsoleTheme.bgOverlay)
        isClickable = true
        isFocusable = true

        card.apply {
            orientation = LinearLayout.VERTICAL
            background = ConsoleTheme.flatBox(context, ConsoleTheme.surface, 16f, ConsoleTheme.borderStrong, 1f)
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            elevation = ConsoleTheme.dpF(context, 14f)
            setPadding(dp(context, 24), dp(context, 20), dp(context, 24), dp(context, 18))
        }
        addView(card, LayoutParams(dp(context, 470), -2, Gravity.CENTER))

        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val pKey = platform ?: ""
        head.addView(ConsoleTheme.iconView(context, ConsoleTheme.platformIcon(pKey), 24, ConsoleTheme.platformAccent(pKey)))
        val titles = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 12), 0, 0, 0)
        }
        headLabel.apply {
            val pausedTxt = AppStrings.t("pause_title")
            text = if (sleepTimerLabel.isNotEmpty()) "$pausedTxt  ·  $sleepTimerLabel" else pausedTxt
            styleLabel(10f, ConsoleTheme.accent)
        }
        titles.addView(headLabel)
        titles.addView(TextView(context).apply {
            text = gameTitle.ifBlank { "Running Game" }
            styleTitle(17f)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        })
        head.addView(titles, LinearLayout.LayoutParams(0, -2, 1f))
        if (!platform.isNullOrBlank()) {
            head.addView(TextView(context).apply {
                text = ConsoleTheme.platformShortName(platform)
                styleLabel(10.5f, ConsoleTheme.inkSecondary)
                background = ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.border, 1f)
                setPadding(dp(context, 10), dp(context, 4), dp(context, 10), dp(context, 4))
            })
        }
        card.addView(head, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 14) })

        bodyBox.orientation = LinearLayout.VERTICAL
        bodyScroll.apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(bodyBox, LayoutParams(-1, -2))
        }
        card.addView(bodyScroll, LinearLayout.LayoutParams(-1, -2))

        val hints = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(context, 10), 0, 0)
        }
        hints.addView(ConsoleTheme.iconView(context, ConsoleTheme.buttonIcon(context, ConsoleTheme.ButtonRole.CONFIRM), 16, ConsoleTheme.inkSecondary))
        hints.addView(TextView(context).apply {
            text = AppStrings.t("select")
            styleLabel(10.5f, ConsoleTheme.inkSecondary)
            setPadding(dp(context, 5), 0, dp(context, 12), 0)
        })
        hints.addView(ConsoleTheme.iconView(context, ConsoleTheme.buttonIcon(context, ConsoleTheme.ButtonRole.BACK), 16, ConsoleTheme.inkSecondary))
        hints.addView(TextView(context).apply {
            text = AppStrings.t("back")
            styleLabel(10.5f, ConsoleTheme.inkSecondary)
            setPadding(dp(context, 5), 0, dp(context, 12), 0)
        })
        hintText.apply {
            text = AppStrings.t("pause_home_hint")
            styleLabel(10f, ConsoleTheme.inkMuted)
        }
        hints.addView(hintText)
        card.addView(hints)

        buildMainItems()
        renderMain()

        ConsoleAnim.animateView(this, 140L, fromAlpha = 0f, toAlpha = 1f)
        ConsoleAnim.animateView(
            view = card,
            durationMs = 185L,
            interpolator = ConsoleTheme.easeOutBack,
            fromScale = 0.93f,
            toScale = 1f,
            fromTy = dp(context, 16).toFloat(),
            toTy = 0f,
        )
    }

    private fun findClosestBrightnessIndex(fraction: Float): Int {
        if (fraction < 0f) return 0
        var best = 1
        var bestDiff = Float.MAX_VALUE
        for (i in 1 until BRIGHTNESS_STEPS.size) {
            val d = kotlin.math.abs(BRIGHTNESS_STEPS[i] - fraction)
            if (d < bestDiff) {
                bestDiff = d
                best = i
            }
        }
        return best
    }

    private fun stepBrightness(dir: Int) {
        brightnessIdx = (brightnessIdx + dir + BRIGHTNESS_STEPS.size) % BRIGHTNESS_STEPS.size
        onBrightnessChanged?.invoke(BRIGHTNESS_STEPS[brightnessIdx])
        refreshValueLabels()
    }

    private fun stepVideoMode(dir: Int) {
        videoModeIdx = (videoModeIdx + dir + VIDEO_MODE_LABELS.size) % VIDEO_MODE_LABELS.size
        onVideoModeChanged?.invoke(videoModeIdx)
        refreshValueLabels()
    }

    private fun stepShader(dir: Int) {
        if (shaderOptions.isEmpty()) return
        shaderIdx = (shaderIdx + dir + shaderOptions.size) % shaderOptions.size
        onShaderChanged?.invoke(shaderIdx)
        refreshValueLabels()
    }

    private fun stepBezel(dir: Int) {
        if (bezelOptions.isEmpty()) return
        bezelIdx = (bezelIdx + dir + bezelOptions.size) % bezelOptions.size
        onBezelChanged?.invoke(bezelIdx)
        refreshValueLabels()
    }

    private fun buildMainItems() {
        items.clear()
        items.add(Item(R.drawable.ic_ui_play, AppStrings.t("pause_resume"), "Continue game") { onResume() })
        if (onRestartGame != null) {
            items.add(Item(R.drawable.ic_ui_refresh, AppStrings.t("pause_restart"), "Fresh boot (keeps your save)") { onRestartGame.invoke() })
        }
        if (onListSlots != null && onSaveSlot != null) {
            items.add(Item(R.drawable.ic_ui_layers, AppStrings.t("pause_slots"), "Manual Slots 1-4 with thumbnails") {
                slots = onListSlots.invoke()
                showingSlots = true
                showingCheats = false
                slotSelected = 0
                slotActionIdx = 0
                renderSlots()
            })
        }
        if (onLoadCheats != null) {
            items.add(Item(
                icon = R.drawable.ic_ui_star,
                label = AppStrings.t("pause_cheats"),
                hint = "Built-in codes & CustomCheats",
                titleBadge = { formatActiveCheatsBadge(activeCheatCount) },
            ) {
                showingCheats = true
                showingSlots = false
                cheatsLoading = true
                cheatSourceIdx = 0
                cheatSelected = 0
                cheatSources = emptyList()
                renderCheats()
                onLoadCheats.invoke { loaded ->
                    if (showingCheats) {
                        cheatsLoading = false
                        cheatSources = loaded
                        syncActiveCheatCountFromSources()
                        cheatSourceIdx = 0
                        cheatSelected = 0
                        renderCheats()
                    }
                }
            })
        }
        if (onVideoModeChanged != null) {
            items.add(Item(
                icon = R.drawable.ic_ui_sliders,
                label = AppStrings.t("pause_screen_size"),
                hint = "Integer, Original Ratio, or Stretch",
                valueText = { VIDEO_MODE_LABELS[videoModeIdx] },
                onAdjust = { dir -> stepVideoMode(dir) },
                run = { stepVideoMode(1) },
            ))
        }
        if (onShaderChanged != null && shaderOptions.isNotEmpty()) {
            val shaderHint = if (defaultShaderIdx in shaderOptions.indices) {
                "Default: ${shaderOptions[defaultShaderIdx]} · Left / Right to switch"
            } else {
                "CRT / LCD filter (Off for sharp pixels)"
            }
            items.add(Item(
                icon = R.drawable.ic_ui_sliders,
                label = AppStrings.t("pause_shader"),
                hint = shaderHint,
                valueText = { formatOptionWithDefault(shaderOptions[shaderIdx], shaderIdx, defaultShaderIdx) },
                onAdjust = { dir -> stepShader(dir) },
                run = { stepShader(1) },
            ))
        }
        if (onBezelChanged != null && bezelOptions.isNotEmpty()) {
            val bezelHint = if (defaultBezelIdx in bezelOptions.indices) {
                "Default: ${bezelOptions[defaultBezelIdx]} · Left / Right to switch"
            } else {
                "Console frame around game (Off to hide)"
            }
            items.add(Item(
                icon = R.drawable.ic_ui_layers,
                label = AppStrings.t("pause_bezel"),
                hint = bezelHint,
                valueText = { formatOptionWithDefault(bezelOptions[bezelIdx], bezelIdx, defaultBezelIdx) },
                onAdjust = { dir -> stepBezel(dir) },
                run = { stepBezel(1) },
            ))
        }
        if (onBrightnessChanged != null) {
            items.add(Item(
                icon = R.drawable.ic_ui_bolt,
                label = AppStrings.t("pause_brightness"),
                hint = "Left / Right or tap to adjust",
                valueText = { BRIGHTNESS_LABELS[brightnessIdx] },
                onAdjust = { dir -> stepBrightness(dir) },
                run = { stepBrightness(1) },
            ))
        }
        if (onToggleMute != null) {
            items.add(Item(
                icon = R.drawable.ic_ui_sliders,
                label = AppStrings.t("pause_audio"),
                hint = "Mute or unmute game sound",
                valueText = { if (muted) AppStrings.t("pause_muted").uppercase(Locale.ROOT) else AppStrings.t("on") },
                onAdjust = {
                    muted = onToggleMute.invoke()
                    refreshValueLabels()
                },
                run = {
                    muted = onToggleMute.invoke()
                    refreshValueLabels()
                },
            ))
        }
        items.add(Item(R.drawable.ic_ui_keyboard, AppStrings.t("pause_controls"), "Live button detection & remap") { onOpenKeyMapper() })
        items.add(Item(R.drawable.ic_ui_power, AppStrings.t("pause_exit"), "Return to lightweight UI", danger = true) { onSaveAndExit() })
    }

    private fun scrollToRow(row: View?, forceTop: Boolean = false) {
        bodyScroll.post {
            if (forceTop || row == null) {
                bodyScroll.scrollTo(0, 0)
                return@post
            }
            val viewH = bodyScroll.height
            if (viewH <= 0) return@post
            val pad = dp(context, 10)
            val top = row.top - pad
            val bottom = row.bottom + pad
            val curY = bodyScroll.scrollY
            if (top < curY) {
                bodyScroll.smoothScrollTo(0, top.coerceAtLeast(0))
            } else if (bottom > curY + viewH) {
                bodyScroll.smoothScrollTo(0, (bottom - viewH).coerceAtLeast(0))
            }
        }
    }

    private fun renderMain() {
        val pausedTxt = AppStrings.t("pause_title")
        headLabel.text = if (sleepTimerLabel.isNotEmpty()) "$pausedTxt  ·  $sleepTimerLabel" else pausedTxt
        bodyBox.removeAllViews()
        if (selected == 0) bodyScroll.scrollTo(0, 0)
        rowViews.clear()
        titleBadgeViews.clear()
        valueViews.clear()

        items.forEachIndexed { idx, item ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(context, 14), dp(context, 10), dp(context, 14), dp(context, 10))
                setOnClickListener {
                    selected = idx
                    updateFocus()
                    item.run()
                }
            }
            val color = if (item.danger) ConsoleTheme.danger else ConsoleTheme.ink
            row.addView(ConsoleTheme.iconView(context, item.icon, 19, color))
            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(context, 12), 0, dp(context, 8), 0)
            }
            if (item.titleBadge != null) {
                val titleRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                titleRow.addView(TextView(context).apply { text = item.label; styleBody(13.5f, color, bold = true) })
                val badgeTxt = item.titleBadge.invoke()
                val badge = TextView(context).apply {
                    text = badgeTxt.orEmpty()
                    styleLabel(9.5f, ConsoleTheme.success, tabular = true)
                    background = ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.success, 1f)
                    setPadding(dp(context, 7), dp(context, 2), dp(context, 7), dp(context, 2))
                    visibility = if (badgeTxt != null) View.VISIBLE else View.GONE
                }
                titleBadgeViews[idx] = badge
                titleRow.addView(badge, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(context, 8) })
                col.addView(titleRow)
            } else {
                col.addView(TextView(context).apply { text = item.label; styleBody(13.5f, color, bold = true) })
            }
            col.addView(TextView(context).apply { text = item.hint; styleLabel(10.5f, ConsoleTheme.inkMuted) })
            row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
            if (item.valueText != null) {
                val tv = TextView(context).apply {
                    text = item.valueText.invoke()
                    styleLabel(11f, ConsoleTheme.accent, tabular = true)
                    background = ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.border, 1f)
                    setPadding(dp(context, 10), dp(context, 4), dp(context, 10), dp(context, 4))
                }
                valueViews[idx] = tv
                row.addView(tv)
            } else {
                row.addView(ConsoleTheme.iconView(context, R.drawable.ic_ui_chevron_right, 16, ConsoleTheme.inkMuted))
            }
            rowViews.add(row)
            bodyBox.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 5) })
        }
        selected = selected.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        updateFocus()
    }

    private fun refreshValueLabels() {
        valueViews.forEach { (idx, tv) ->
            val txt = items.getOrNull(idx)?.valueText?.invoke() ?: return@forEach
            tv.text = txt
            tv.setTextColor(if (txt == AppStrings.t("pause_muted").uppercase(Locale.ROOT) || txt == "MUTED") ConsoleTheme.warning else ConsoleTheme.accent)
        }
    }

    private fun refreshTitleBadges() {
        titleBadgeViews.forEach { (idx, tv) ->
            val badge = items.getOrNull(idx)?.titleBadge?.invoke()
            tv.text = badge.orEmpty()
            tv.visibility = if (badge != null) View.VISIBLE else View.GONE
        }
    }

    fun setActiveCheatCount(count: Int) {
        activeCheatCount = count.coerceAtLeast(0)
        if (!showingSlots && !showingCheats) refreshTitleBadges()
    }

    private fun syncActiveCheatCountFromSources() {
        activeCheatCount = cheatSources.sumOf { s -> s.cheats.count { it.enabled } }
    }

    private fun renderSlots() {
        headLabel.text = "SAVE STATES  ·  SLOTS 1-4"
        hintText.text = "Left / Right: Save, Load, Del"
        bodyBox.removeAllViews()
        bodyScroll.scrollTo(0, 0)
        slotRowViews.clear()
        slotActionViews.clear()

        slots.forEachIndexed { idx, slot ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(context, 10), dp(context, 8), dp(context, 10), dp(context, 8))
                setOnClickListener {
                    slotSelected = idx
                    slotActionIdx = if (slot.exists) 1 else 0
                    updateSlotFocus()
                }
            }
            val thumb = ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = ConsoleTheme.flatBox(context, ConsoleTheme.surfaceElevated, 6f, ConsoleTheme.border, 1f)
                clipToOutline = true
                outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            }
            val bmp = slot.thumbFile?.let { f ->
                runCatching {
                    val opts = BitmapFactory.Options().apply { inPreferredConfig = android.graphics.Bitmap.Config.RGB_565 }
                    BitmapFactory.decodeFile(f.absolutePath, opts)
                }.getOrNull()
            }
            if (bmp != null) {
                thumb.setImageBitmap(bmp)
            } else {
                thumb.scaleType = ImageView.ScaleType.CENTER_INSIDE
                thumb.setImageResource(R.drawable.ic_ui_layers)
                thumb.imageTintList = android.content.res.ColorStateList.valueOf(
                    if (slot.exists) ConsoleTheme.accent else ConsoleTheme.inkMuted
                )
            }
            row.addView(thumb, LinearLayout.LayoutParams(dp(context, 56), dp(context, 42)))

            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(context, 10), 0, dp(context, 8), 0)
            }
            col.addView(TextView(context).apply {
                text = "Slot ${slot.index}"
                styleBody(13f, ConsoleTheme.ink, bold = true)
            })
            val sub = if (slot.exists) {
                val ts = timeFmt.format(Date(slot.savedAtMs))
                val kb = (slot.sizeBytes / 1024L).coerceAtLeast(1L)
                "$ts · ${kb} KB"
            } else "Empty slot"
            col.addView(TextView(context).apply {
                text = sub
                styleLabel(10f, if (slot.exists) ConsoleTheme.inkSecondary else ConsoleTheme.inkMuted)
            })
            row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))

            val btnRow = ArrayList<TextView>()
            fun makeBtn(label: String, actionId: Int, enabled: Boolean, danger: Boolean = false): TextView {
                return TextView(context).apply {
                    text = label
                    styleLabel(10f, if (!enabled) ConsoleTheme.inkMuted else if (danger) ConsoleTheme.danger else ConsoleTheme.ink)
                    alpha = if (enabled) 1f else 0.35f
                    setPadding(dp(context, 9), dp(context, 5), dp(context, 9), dp(context, 5))
                    setOnClickListener {
                        if (!enabled) return@setOnClickListener
                        slotSelected = idx
                        slotActionIdx = actionId
                        triggerSlotAction(slot, actionId)
                    }
                }
            }
            val saveBtn = makeBtn("SAVE", 0, enabled = true)
            val loadBtn = makeBtn("LOAD", 1, enabled = slot.exists)
            val delBtn = makeBtn("DEL", 2, enabled = slot.exists, danger = true)
            btnRow.add(saveBtn)
            btnRow.add(loadBtn)
            btnRow.add(delBtn)
            row.addView(saveBtn, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(context, 4) })
            row.addView(loadBtn, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(context, 4) })
            row.addView(delBtn)

            slotRowViews.add(row)
            slotActionViews.add(btnRow)
            bodyBox.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 6) })
        }

        if (onRefreshCheats != null) {
            val refreshRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(context, 12), dp(context, 9), dp(context, 12), dp(context, 9))
                tag = "refresh_cheats"
                setOnClickListener {
                    refreshCheatsList()
                }
            }
            refreshRow.addView(ConsoleTheme.iconView(context, R.drawable.ic_ui_refresh, 16, ConsoleTheme.accent))
            refreshRow.addView(TextView(context).apply {
                text = AppStrings.t("pause_refresh_cheats")
                styleBody(12.5f, ConsoleTheme.accent, bold = true)
                setPadding(dp(context, 8), 0, 0, 0)
            })
            cheatRowViews.add(refreshRow)
            bodyBox.addView(refreshRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(context, 4); bottomMargin = dp(context, 2) })
        }

        val backRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 12), dp(context, 9), dp(context, 12), dp(context, 9))
            setOnClickListener {
                showingSlots = false
                renderMain()
            }
        }
        backRow.addView(ConsoleTheme.iconView(context, R.drawable.ic_ui_close, 16, ConsoleTheme.inkSecondary))
        backRow.addView(TextView(context).apply {
            text = "Back to Pause Menu"
            styleBody(12.5f, ConsoleTheme.inkSecondary, bold = true)
            setPadding(dp(context, 8), 0, 0, 0)
        })
        slotRowViews.add(backRow)
        bodyBox.addView(backRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(context, 2) })
        updateSlotFocus()
    }

    private fun triggerSlotAction(slot: SaveSlotManager.SlotInfo, actionId: Int) {
        when (actionId) {
            0 -> {
                onSaveSlot?.invoke(slot.index) { updated ->
                    slots = updated
                    if (showingSlots) renderSlots()
                }
            }
            1 -> if (slot.exists) {
                onLoadSlot?.invoke(slot.index)
            }
            2 -> if (slot.exists) {
                onDeleteSlot?.invoke(slot.index) { updated ->
                    slots = updated
                    slotActionIdx = 0
                    if (showingSlots) renderSlots()
                }
            }
        }
    }

    private fun renderCheats() {
        val curSource = cheatSources.getOrNull(cheatSourceIdx)
        headLabel.text = if (curSource != null && cheatSources.size > 1) {
            "${AppStrings.t("pause_cheats").uppercase(Locale.ROOT)}  ·  ${curSource.label.uppercase(Locale.ROOT)} (${cheatSourceIdx + 1}/${cheatSources.size})"
        } else if (curSource != null) {
            "${AppStrings.t("pause_cheats").uppercase(Locale.ROOT)}  ·  ${curSource.label.uppercase(Locale.ROOT)}"
        } else {
            AppStrings.t("pause_cheats").uppercase(Locale.ROOT)
        }
        hintText.text = when {
            cheatsLoading -> "Loading cheats..."
            cheatSources.size > 1 -> "L1/R1: File  ·  X: Refresh  ·  Y: All Off"
            else -> "A: Toggle  ·  X: Refresh  ·  Y: All Off"
        }
        bodyBox.removeAllViews()
        bodyScroll.scrollTo(0, 0)
        cheatRowViews.clear()
        cheatValueViews.clear()

        if (cheatsLoading) {
            bodyBox.addView(TextView(context).apply {
                text = "Loading cheats..."
                styleBody(13f, ConsoleTheme.inkSecondary)
                setPadding(dp(context, 14), dp(context, 18), dp(context, 14), dp(context, 18))
            })
            return
        }

        if (cheatSources.size > 1) {
            val tabRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 0, 0, dp(context, 8))
            }
            cheatSources.forEachIndexed { idx, src ->
                val active = idx == cheatSourceIdx
                val pill = TextView(context).apply {
                    text = src.label
                    styleLabel(10f, if (active) ConsoleTheme.bg else ConsoleTheme.inkSecondary)
                    background = if (active) {
                        ConsoleTheme.pillBg(context, ConsoleTheme.accent)
                    } else {
                        ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.border, 1f)
                    }
                    setPadding(dp(context, 10), dp(context, 5), dp(context, 10), dp(context, 5))
                    setOnClickListener {
                        cheatSourceIdx = idx
                        cheatSelected = 0
                        renderCheats()
                    }
                }
                tabRow.addView(pill, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(context, 6) })
            }
            bodyBox.addView(tabRow, LinearLayout.LayoutParams(-1, -2))
        }

        val entries = curSource?.cheats.orEmpty()
        if (entries.isEmpty()) {
            val emptyCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12))
            }
            emptyCol.addView(TextView(context).apply {
                text = "No cheats available for this game"
                styleBody(13f, ConsoleTheme.ink, bold = true)
            })
            emptyCol.addView(TextView(context).apply {
                text = "Add RetroArch .cht files in CustomCheats/<system>/"
                styleLabel(10.5f, ConsoleTheme.inkMuted)
                setPadding(0, dp(context, 4), 0, 0)
            })
            bodyBox.addView(emptyCol, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 8) })
        } else {
            entries.forEachIndexed { idx, entry ->
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(context, 12), dp(context, 9), dp(context, 12), dp(context, 9))
                    setOnClickListener {
                        cheatSelected = idx
                        toggleCheatEntry(idx)
                    }
                }
                val descView = TextView(context).apply {
                    text = entry.desc
                    styleBody(12.5f, ConsoleTheme.ink)
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                }
                row.addView(descView, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(context, 8) })
                val pill = TextView(context).apply {
                    text = if (entry.enabled) AppStrings.t("on") else AppStrings.t("off")
                    styleLabel(10f, if (entry.enabled) ConsoleTheme.bg else ConsoleTheme.inkMuted)
                    background = if (entry.enabled) {
                        ConsoleTheme.pillBg(context, ConsoleTheme.success)
                    } else {
                        ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.border, 1f)
                    }
                    setPadding(dp(context, 9), dp(context, 4), dp(context, 9), dp(context, 4))
                }
                cheatValueViews[idx] = pill
                row.addView(pill)
                cheatRowViews.add(row)
                bodyBox.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(context, 4) })
            }
        }

        val anyOn = cheatSources.any { s -> s.cheats.any { it.enabled } }
        if (anyOn && onClearCheats != null) {
            val clearRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(context, 12), dp(context, 9), dp(context, 12), dp(context, 9))
                tag = "clear_all"
                setOnClickListener {
                    clearAllCheats()
                }
            }
            clearRow.addView(ConsoleTheme.iconView(context, R.drawable.ic_ui_close, 16, ConsoleTheme.warning))
            clearRow.addView(TextView(context).apply {
                text = "Disable All Cheats"
                styleBody(12.5f, ConsoleTheme.warning, bold = true)
                setPadding(dp(context, 8), 0, 0, 0)
            })
            cheatRowViews.add(clearRow)
            bodyBox.addView(clearRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(context, 4); bottomMargin = dp(context, 2) })
        }

        if (onRefreshCheats != null) {
            val refreshRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(context, 12), dp(context, 9), dp(context, 12), dp(context, 9))
                tag = "refresh_cheats"
                setOnClickListener {
                    refreshCheatsList()
                }
            }
            refreshRow.addView(ConsoleTheme.iconView(context, R.drawable.ic_ui_refresh, 16, ConsoleTheme.accent))
            refreshRow.addView(TextView(context).apply {
                text = AppStrings.t("pause_refresh_cheats")
                styleBody(12.5f, ConsoleTheme.accent, bold = true)
                setPadding(dp(context, 8), 0, 0, 0)
            })
            cheatRowViews.add(refreshRow)
            bodyBox.addView(refreshRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(context, 4); bottomMargin = dp(context, 2) })
        }

        val backRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 12), dp(context, 9), dp(context, 12), dp(context, 9))
            tag = "back"
            setOnClickListener {
                showingCheats = false
                renderMain()
            }
        }
        backRow.addView(ConsoleTheme.iconView(context, R.drawable.ic_ui_close, 16, ConsoleTheme.inkSecondary))
        backRow.addView(TextView(context).apply {
            text = "Back to Pause Menu"
            styleBody(12.5f, ConsoleTheme.inkSecondary, bold = true)
            setPadding(dp(context, 8), 0, 0, 0)
        })
        cheatRowViews.add(backRow)
        bodyBox.addView(backRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(context, 2) })
        cheatSelected = cheatSelected.coerceIn(0, (cheatRowViews.size - 1).coerceAtLeast(0))
        updateCheatFocus()
    }

    private fun toggleCheatEntry(idx: Int) {
        val entries = cheatSources.getOrNull(cheatSourceIdx)?.cheats ?: return
        val entry = entries.getOrNull(idx) ?: return
        val nowOn = onToggleCheat?.invoke(entry.desc, entry.code) ?: return
        if (nowOn && entry.code.startsWith("option:")) {
            val optKey = entry.code.substringAfter("option:").substringBefore('=')
            cheatSources.forEach { src ->
                src.cheats.forEach { c ->
                    if (c !== entry && c.code.startsWith("option:$optKey=")) {
                        c.enabled = false
                    }
                }
            }
        }
        entry.enabled = nowOn
        syncActiveCheatCountFromSources()
        renderCheats()
    }

    fun applyRefreshedCheats(loaded: List<CheatSource>) {
        if (!showingCheats) return
        cheatsLoading = false
        cheatSources = loaded
        syncActiveCheatCountFromSources()
        cheatSourceIdx = cheatSourceIdx.coerceIn(0, (loaded.size - 1).coerceAtLeast(0))
        cheatSelected = 0
        renderCheats()
    }

    private fun refreshCheatsList() {
        val loader = onRefreshCheats ?: onLoadCheats ?: return
        cheatsLoading = true
        renderCheats()
        loader.invoke { loaded ->
            if (showingCheats) {
                cheatsLoading = false
                cheatSources = loaded
                syncActiveCheatCountFromSources()
                cheatSourceIdx = cheatSourceIdx.coerceIn(0, (loaded.size - 1).coerceAtLeast(0))
                cheatSelected = 0
                renderCheats()
            }
        }
    }

    private fun clearAllCheats() {
        onClearCheats?.invoke()
        cheatSources.forEach { src -> src.cheats.forEach { it.enabled = false } }
        syncActiveCheatCountFromSources()
        cheatSelected = 0
        renderCheats()
    }

    private fun updateCheatFocus() {
        cheatRowViews.forEachIndexed { idx, row ->
            row.background = ConsoleTheme.rowBg(context, idx == cheatSelected)
        }
        scrollToRow(cheatRowViews.getOrNull(cheatSelected), forceTop = (cheatSelected == 0))
    }

    private fun updateFocus() {
        rowViews.forEachIndexed { idx, row ->
            row.background = ConsoleTheme.rowBg(context, idx == selected)
        }
        val activeItem = items.getOrNull(selected)
        hintText.text = if (activeItem?.onAdjust != null) {
            "Left / Right: Adjust"
        } else {
            "START + SELECT - Go Home"
        }
        scrollToRow(rowViews.getOrNull(selected), forceTop = (selected == 0))
    }

    private fun updateSlotFocus() {
        slotRowViews.forEachIndexed { idx, row ->
            row.background = ConsoleTheme.rowBg(context, idx == slotSelected)
        }
        slotActionViews.forEachIndexed { idx, btns ->
            val slot = slots.getOrNull(idx) ?: return@forEachIndexed
            val rowActive = idx == slotSelected
            if (rowActive && !slot.exists) slotActionIdx = 0
            btns.forEachIndexed { bIdx, tv ->
                val active = rowActive && bIdx == slotActionIdx
                val enabled = bIdx == 0 || slot.exists
                val color = when {
                    active -> ConsoleTheme.bg
                    !enabled -> ConsoleTheme.inkMuted
                    bIdx == 2 -> ConsoleTheme.danger
                    else -> ConsoleTheme.ink
                }
                tv.setTextColor(color)
                tv.background = if (active) {
                    ConsoleTheme.pillBg(context, if (bIdx == 2) ConsoleTheme.danger else ConsoleTheme.focusRing)
                } else {
                    ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.border, 1f)
                }
            }
        }
        scrollToRow(slotRowViews.getOrNull(slotSelected), forceTop = (slotSelected == 0))
    }

    fun handleKey(keyCode: Int): Boolean {
        if (showingCheats) {
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> {
                    if (cheatSelected > 0) {
                        cheatSelected--
                        ConsoleTheme.hapticTick(this)
                        updateCheatFocus()
                    }
                    return true
                }
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    if (cheatSelected < cheatRowViews.lastIndex) {
                        cheatSelected++
                        ConsoleTheme.hapticTick(this)
                        updateCheatFocus()
                    }
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_L2 -> {
                    if (cheatRowViews.isNotEmpty()) {
                        cheatSelected = (cheatSelected - 6).coerceAtLeast(0)
                        ConsoleTheme.hapticTick(this)
                        updateCheatFocus()
                    }
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_R2 -> {
                    if (cheatRowViews.isNotEmpty()) {
                        cheatSelected = (cheatSelected + 6).coerceAtMost(cheatRowViews.lastIndex)
                        ConsoleTheme.hapticTick(this)
                        updateCheatFocus()
                    }
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_L1 -> {
                    if (cheatSources.size > 1) {
                        cheatSourceIdx = (cheatSourceIdx + cheatSources.size - 1) % cheatSources.size
                        cheatSelected = 0
                        ConsoleTheme.hapticTick(this)
                        renderCheats()
                    }
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_R1 -> {
                    if (cheatSources.size > 1) {
                        cheatSourceIdx = (cheatSourceIdx + 1) % cheatSources.size
                        cheatSelected = 0
                        ConsoleTheme.hapticTick(this)
                        renderCheats()
                    }
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_X -> {
                    if (onRefreshCheats != null) {
                        ConsoleTheme.hapticTick(this)
                        refreshCheatsList()
                    }
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_Y -> {
                    if (onClearCheats != null && cheatSources.any { s -> s.cheats.any { it.enabled } }) {
                        ConsoleTheme.hapticTick(this)
                        clearAllCheats()
                    }
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> {
                    val row = cheatRowViews.getOrNull(cheatSelected) ?: return true
                    when (row.tag) {
                        "back" -> {
                            showingCheats = false
                            renderMain()
                        }
                        "clear_all" -> clearAllCheats()
                        "refresh_cheats" -> refreshCheatsList()
                        else -> toggleCheatEntry(cheatSelected)
                    }
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> {
                    showingCheats = false
                    renderMain()
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_MODE, KeyEvent.KEYCODE_BUTTON_START -> {
                    onResume()
                    return true
                }
            }
            return true
        }
        if (showingSlots) {
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> {
                    if (slotSelected > 0) {
                        slotSelected--
                        slotActionIdx = 0
                        ConsoleTheme.hapticTick(this)
                        updateSlotFocus()
                    }
                    return true
                }
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    if (slotSelected < slotRowViews.lastIndex) {
                        slotSelected++
                        slotActionIdx = 0
                        ConsoleTheme.hapticTick(this)
                        updateSlotFocus()
                    }
                    return true
                }
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    val slot = slots.getOrNull(slotSelected) ?: return true
                    val maxAct = if (slot.exists) 2 else 0
                    slotActionIdx = if (slotActionIdx <= 0) maxAct else slotActionIdx - 1
                    ConsoleTheme.hapticTick(this)
                    updateSlotFocus()
                    return true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    val slot = slots.getOrNull(slotSelected) ?: return true
                    val maxAct = if (slot.exists) 2 else 0
                    slotActionIdx = if (slotActionIdx >= maxAct) 0 else slotActionIdx + 1
                    ConsoleTheme.hapticTick(this)
                    updateSlotFocus()
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> {
                    val slot = slots.getOrNull(slotSelected)
                    if (slot == null) {
                        showingSlots = false
                        renderMain()
                    } else {
                        triggerSlotAction(slot, slotActionIdx)
                    }
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> {
                    showingSlots = false
                    renderMain()
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_MODE, KeyEvent.KEYCODE_BUTTON_START -> {
                    onResume()
                    return true
                }
            }
            return true
        }

        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> {
                if (selected > 0) {
                    selected--
                    ConsoleTheme.hapticTick(this)
                    UiSoundEffects.playTick(context)
                    updateFocus()
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (selected < items.size - 1) {
                    selected++
                    ConsoleTheme.hapticTick(this)
                    UiSoundEffects.playTick(context)
                    updateFocus()
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                items.getOrNull(selected)?.onAdjust?.invoke(-1)
                ConsoleTheme.hapticTick(this)
                UiSoundEffects.playSwitch(context)
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                items.getOrNull(selected)?.onAdjust?.invoke(1)
                ConsoleTheme.hapticTick(this)
                UiSoundEffects.playSwitch(context)
                return true
            }
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> {
                UiSoundEffects.playConfirm(context)
                items.getOrNull(selected)?.run?.invoke()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_MODE,
            KeyEvent.KEYCODE_BUTTON_START -> {
                onResume()
                return true
            }
        }
        return true
    }
}
