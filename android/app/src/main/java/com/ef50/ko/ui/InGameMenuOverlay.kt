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
    private val onResume: () -> Unit,
    private val onRestartGame: (() -> Unit)? = null,
    private val onListSlots: (() -> List<SaveSlotManager.SlotInfo>)? = null,
    private val onSaveSlot: ((slotIndex: Int, onDone: (List<SaveSlotManager.SlotInfo>) -> Unit) -> Unit)? = null,
    private val onLoadSlot: ((slotIndex: Int) -> Unit)? = null,
    private val onDeleteSlot: ((slotIndex: Int, onDone: (List<SaveSlotManager.SlotInfo>) -> Unit) -> Unit)? = null,
    private val onVideoModeChanged: ((mode: Int) -> Unit)? = null,
    private val onBrightnessChanged: ((fraction: Float) -> Unit)? = null,
    private val onToggleMute: (() -> Boolean)? = null,
    private val onOpenKeyMapper: () -> Unit,
    private val onSaveAndExit: () -> Unit,
) : FrameLayout(context) {

    private companion object {
        val BRIGHTNESS_STEPS = floatArrayOf(-1f, 0.10f, 0.25f, 0.40f, 0.55f, 0.70f, 0.85f, 1.0f)
        val BRIGHTNESS_LABELS = arrayOf("Auto", "10%", "25%", "40%", "55%", "70%", "85%", "100%")
        val VIDEO_MODE_LABELS = arrayOf("INTEGER", "ORIGINAL", "STRETCH")
    }

    private data class Item(
        val icon: Int,
        val label: String,
        val hint: String,
        val valueText: (() -> String)? = null,
        val onAdjust: ((dir: Int) -> Unit)? = null,
        val danger: Boolean = false,
        val run: () -> Unit,
    )

    private var brightnessIdx = findClosestBrightnessIndex(initialBrightness)
    private var videoModeIdx = initialVideoMode.coerceIn(0, VIDEO_MODE_LABELS.lastIndex)
    private var muted = initialMuted
    private var showingSlots = false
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
    private val valueViews = HashMap<Int, TextView>()
    private val slotRowViews = ArrayList<LinearLayout>()
    private val slotActionViews = ArrayList<List<TextView>>()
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
                slotSelected = 0
                slotActionIdx = 0
                renderSlots()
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

    private fun renderMain() {
        val pausedTxt = AppStrings.t("pause_title")
        headLabel.text = if (sleepTimerLabel.isNotEmpty()) "$pausedTxt  ·  $sleepTimerLabel" else pausedTxt
        bodyBox.removeAllViews()
        rowViews.clear()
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
            col.addView(TextView(context).apply { text = item.label; styleBody(13.5f, color, bold = true) })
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

    private fun renderSlots() {
        headLabel.text = "SAVE STATES  ·  SLOTS 1-4"
        hintText.text = "Left / Right: Save, Load, Del"
        bodyBox.removeAllViews()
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
        bodyScroll.post {
            rowViews.getOrNull(selected)?.let { r ->
                bodyScroll.smoothScrollTo(0, (r.top - dp(context, 40)).coerceAtLeast(0))
            }
        }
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
    }

    fun handleKey(keyCode: Int): Boolean {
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
                    updateFocus()
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (selected < items.size - 1) {
                    selected++
                    ConsoleTheme.hapticTick(this)
                    updateFocus()
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                items.getOrNull(selected)?.onAdjust?.invoke(-1)
                ConsoleTheme.hapticTick(this)
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                items.getOrNull(selected)?.onAdjust?.invoke(1)
                ConsoleTheme.hapticTick(this)
                return true
            }
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> {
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
