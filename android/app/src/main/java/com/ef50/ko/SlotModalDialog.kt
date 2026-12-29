package com.ef50.ko

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.WindowInsets
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.ef50.ko.ui.ConsoleTheme

/**
 * Single native-Slot-style confirmation / form surface for application-owned
 * dialogs. A vertical selected-row list, authentic font and controller legend
 * match Slot's menus. Android-owned permission and IME screens stay native.
 *
 * B cancels; D-pad navigates all fields/actions; A selects (or edits a field).
 * Sensitive confirmations default to the first, caller-provided safe action.
 */
internal class SlotModalDialog(
    private val activity: Activity,
    title: String,
    message: String,
    private val onDismiss: () -> Unit = {},
) {
    private val isRaLogin = title.equals("RETROACHIEVEMENTS", ignoreCase = true)
    private val isRaSignOut = title.equals("SIGN OUT", ignoreCase = true)
    private var busy = false
    private val buttons = ArrayList<TextView>()
    private val secretFields = ArrayList<EditText>()
    private val fields = ArrayList<EditText>()
    /** Each field's label, shown and hidden with it. */
    private val fieldLabels = HashMap<EditText, View>()
    private var messageText: TextView? = null
    /** Rows whose value Left / Right (or A) change: the value's step. */
    private val choices = HashMap<TextView, (Int) -> Unit>()
    /** Explicitly tracked selection so D-pad never loses highlight in touch mode. */
    private var focusedTarget: View? = null
    private var onL1: (() -> Unit)? = null
    private var onR1: (() -> Unit)? = null
    private lateinit var legend: LinearLayout
    private val dialog = object : Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen) {
        /** Closing: its window still takes the keys while it fades out,
         *  so an A pressed right after B reached it and was lost; they go
         *  to slot. instead (Siham 2026-11-17, Settings after RA). */
        private var closing = false

        override fun dismiss() {
            closing = true
            hideIme()
            super.dismiss()
        }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (closing) return activity.dispatchKeyEvent(event)
            // Controller keys as the shelf reads them (Settings > Controls),
            // so a swapped A / B works here too (issue #123).
            val keyCode = SlotKeys.menuCode(event, activity)
            if (keyCode == SlotKeys.NONE) return true
            when (keyCode) {
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> {
                    if (event.action == KeyEvent.ACTION_DOWN &&
                        event.repeatCount == 0 && !busy) {
                        // B while typing closes the keyboard only: the page
                        // and its text stay (Siham 2026-11-09).
                        val imeShown = window?.decorView?.rootWindowInsets
                            ?.isVisible(WindowInsets.Type.ime()) == true
                        val focus = focusedTarget?.takeIf { it in focusTargets() } ?: currentFocus
                        if (imeShown && focus is EditText) {
                            hideIme(focus)
                        } else dismiss()
                    }
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1 -> {
                    val action = if (keyCode == KeyEvent.KEYCODE_BUTTON_L1) onL1 else onR1
                    if (action != null) {
                        if (event.action == KeyEvent.ACTION_DOWN &&
                            event.repeatCount == 0 && !busy) action()
                        return true
                    }
                }
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                    if (event.action == KeyEvent.ACTION_DOWN && !busy) {
                        moveFocus(
                            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) 1 else -1,
                            wrap = event.repeatCount == 0,
                        )
                    }
                    return true
                }
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    val focus = focusedTarget?.takeIf { it in focusTargets() } ?: currentFocus
                    // Preserve editing/cursor semantics when IME has focus.
                    if (focus is EditText) return super.dispatchKeyEvent(event)
                    if (event.action == KeyEvent.ACTION_DOWN &&
                        event.repeatCount == 0 && !busy) {
                        val step = if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) 1 else -1
                        val choice = (focus as? TextView)?.let { choices[it] }
                        if (choice != null) choice(step) else moveFocus(step)
                    }
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER -> {
                    if (event.action == KeyEvent.ACTION_DOWN &&
                        event.repeatCount == 0 && !busy) {
                        val focus = focusedTarget?.takeIf { it in focusTargets() } ?: currentFocus
                        if (focus is EditText) {
                            focus.requestFocus()
                            val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE)
                                as? InputMethodManager
                            imm?.showSoftInput(focus, InputMethodManager.SHOW_IMPLICIT)
                        } else if (focus is TextView && choices.containsKey(focus)) {
                            choices[focus]?.invoke(1)
                        } else {
                            (focus as? TextView)?.takeIf { it in buttons && it.isEnabled }
                                ?.performClick()
                        }
                    }
                    return true
                }
            }
            return super.dispatchKeyEvent(event)
        }
    }
    private val root = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(28), dp(22), dp(28), dp(14))
        setBackgroundColor(ConsoleTheme.bg)
    }
    private val body = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(2), dp(4), dp(2), dp(4))
    }
    private val formBox = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
    }
    private val scroll = ScrollView(activity).apply {
        isVerticalScrollBarEnabled = false
        isFocusable = false
        isFocusableInTouchMode = false
        clipToPadding = false
        isFillViewport = false
    }
    private val actions = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
    }
    private val errorText = SlotUi.label(activity, "", 12f, ConsoleTheme.danger, upper = false).apply {
        visibility = View.GONE
        setPadding(0, dp(8), 0, 0)
    }

    private fun focusTargets(): List<View> =
        (fields + buttons).filter { it.isEnabled && it.visibility == View.VISIBLE }

    private fun hideIme(anchor: View? = dialog.currentFocus) {
        dialog.window?.insetsController?.hide(WindowInsets.Type.ime())
        val token = anchor?.windowToken ?: dialog.window?.decorView?.windowToken
        if (token != null) {
            (activity.getSystemService(Context.INPUT_METHOD_SERVICE)
                as? InputMethodManager)?.hideSoftInputFromWindow(token, 0)
        }
    }

    private fun applyTargetFocusStyle(view: View, focused: Boolean) {
        if (view !in buttons) return
        val tv = view as? TextView ?: return
        view.background = SlotUi.rowBackground(activity, focused)
        if (choices.containsKey(tv)) {
            tv.setTextColor(if (focused) SlotUi.menuInk else SlotUi.menuMuted)
        } else {
            tv.setTextColor(if (focused) ConsoleTheme.ink else ConsoleTheme.inkSecondary)
        }
    }

    private fun scrollTargetIntoView(target: View, forceTop: Boolean) {
        scroll.post {
            if (forceTop) {
                scroll.smoothScrollTo(0, 0)
                return@post
            }
            val content = scroll.getChildAt(0) ?: return@post
            var top = 0
            var node: View? = target
            while (node != null && node !== content) {
                top += node.top
                node = node.parent as? View
            }
            if (node !== content) return@post
            val bottom = top + target.height
            val sy = scroll.scrollY
            val vh = scroll.height
            if (vh <= 0) return@post
            val pad = dp(12)
            if (top - pad < sy) scroll.smoothScrollTo(0, (top - pad).coerceAtLeast(0))
            else if (bottom + pad > sy + vh) scroll.smoothScrollTo(0, (bottom + pad - vh).coerceAtLeast(0))
        }
    }

    private fun setFocusedTarget(target: View?, scrollIntoView: Boolean = true) {
        val prev = focusedTarget
        focusedTarget = target
        buttons.forEach { applyTargetFocusStyle(it, it === target) }
        if (prev is EditText && target !is EditText) {
            hideIme(prev)
            prev.clearFocus()
        }
        if (target is EditText) {
            target.requestFocus()
        }
        if (scrollIntoView && target != null) {
            val first = focusTargets().firstOrNull()
            scrollTargetIntoView(target, forceTop = (target === first))
        }
    }

    private fun moveFocus(delta: Int, wrap: Boolean = true) {
        val items = focusTargets()
        if (items.isEmpty()) return
        if (items.size <= 1) {
            // Single-button info dialogs (e.g., Credits): D-pad scrolls the content smoothly.
            scroll.smoothScrollBy(0, delta * dp(110))
            setFocusedTarget(items.firstOrNull(), scrollIntoView = false)
            return
        }
        val prev = focusedTarget?.takeIf { it in items } ?: dialog.currentFocus
        val active = items.indexOf(prev)
        val next = when {
            active < 0 -> 0
            wrap -> (active + delta + items.size) % items.size
            else -> (active + delta).coerceIn(0, items.lastIndex)
        }
        setFocusedTarget(items[next], scrollIntoView = true)
    }

    /** Hints' gap: 35 where they fit, down to 18 on a narrow screen; still
     *  too wide, the obvious key goes (A SELECT, else B BACK), as slot.'s
     *  own legends (Siham 2026-11-15). */
    private fun fitLegend() {
        val room = activity.resources.displayMetrics.widthPixels -
            root.paddingLeft - root.paddingRight
        fun widths(): Int {
            var total = 0
            for (i in 0 until legend.childCount) {
                val child = legend.getChildAt(i)
                child.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
                total += child.measuredWidth
            }
            return total
        }
        fun setGap(gap: Int) {
            for (i in 1 until legend.childCount) {
                (legend.getChildAt(i).layoutParams as? LinearLayout.LayoutParams)?.leftMargin = gap
            }
            legend.requestLayout()
        }
        var gaps = (legend.childCount - 1).coerceAtLeast(0)
        if (widths() + gaps * dp(35) <= room) { setGap(dp(35)); return }
        val gap = if (gaps == 0) 0 else ((room - widths()) / gaps).coerceAtLeast(dp(18))
        setGap(gap.coerceAtMost(dp(35)))
        if (widths() + gaps * gap <= room || legend.childCount < 2) return
        val confirmGlyph = ConsoleTheme.confirmGlyphName(activity)
        val backGlyph = ConsoleTheme.backGlyphName(activity)
        val obvious = legendKeys.indexOfFirst { it == confirmGlyph || it == "A" }.takeIf { it >= 0 }
            ?: legendKeys.indexOfFirst { it == backGlyph || it == "B" }.takeIf { it >= 0 }
            ?: 0
        legend.removeViewAt(obvious)
        legendKeys.removeAt(obvious)
        (legend.getChildAt(0)?.layoutParams as? LinearLayout.LayoutParams)?.leftMargin = 0
        gaps = (legend.childCount - 1).coerceAtLeast(0)
        if (gaps > 0) setGap(((room - widths()) / gaps).coerceIn(dp(18), dp(35)))
    }

    /** The keys in the legend, in order (fitLegend drops one by name). */
    private val legendKeys = mutableListOf<String>()

    init {
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = ConsoleTheme.flatBox(activity, ConsoleTheme.surface, 16f, ConsoleTheme.borderStrong, 1f)
            setPadding(dp(24), dp(20), dp(24), dp(14))
        }
        card.addView(SlotUi.menuHeader(activity, title),
            LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        if (message.isNotBlank()) {
            val text = SlotUi.label(activity, message, 13.5f, ConsoleTheme.inkSecondary,
                upper = false).apply {
                setPadding(0, 0, 0, dp(12))
                maxLines = if (isRaLogin) 2 else Int.MAX_VALUE
            }
            messageText = text
            body.addView(text)
        }
        body.addView(formBox, LinearLayout.LayoutParams(-1, -2))
        body.addView(errorText)
        body.addView(actions, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        scroll.addView(body, android.widget.FrameLayout.LayoutParams(-1, -2))
        card.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        legend = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val confirmGlyph = ConsoleTheme.confirmGlyphName(activity)
        val backGlyph = ConsoleTheme.backGlyphName(activity)
        legend.addView(SlotUi.nativeHint(activity, confirmGlyph, "SELECT"))
        legend.addView(SlotUi.nativeHint(activity, backGlyph, "BACK"),
            LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(24) })
        legendKeys.addAll(listOf(confirmGlyph, backGlyph))
        fitLegend()
        card.addView(legend, LinearLayout.LayoutParams(-1, dp(34)).apply { topMargin = dp(8) })
        root.addView(card, LinearLayout.LayoutParams(-1, -1))
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(root)
        dialog.setCanceledOnTouchOutside(false)
        dialog.setOnDismissListener {
            secretFields.forEach { it.text.clear() }
            onDismiss()
            (activity as? MainActivity)?.immersive()
        }
    }

    fun addInput(label: String, hint: String, password: Boolean = false): EditText {
        // Fixed logical pixels are essential on the 960x640 KONKR:
        // high OEM density formerly made two 48dp fields overflow the RA
        // viewport until the first D-pad focus movement scrolled it.
        val labelHeight = if (isRaLogin) SlotUi.menuPixel(activity, 22) else dp(27)
        val fieldHeight = if (isRaLogin) SlotUi.menuPixel(activity, 45) else dp(48)
        val fieldGap = if (isRaLogin) SlotUi.menuPixel(activity, 16) else dp(10)
        val caption = SlotUi.label(activity, label, 13f, SlotUi.menuMuted)
        formBox.addView(caption,
            LinearLayout.LayoutParams(-1, labelHeight).apply {
                topMargin = if (isRaLogin) SlotUi.menuPixel(activity, 3) else dp(4)
                // Give USERNAME/PASSWORD visible breathing room above the box.
                // The compact 960x640 RA viewport still fits without scrolling.
                if (isRaLogin) bottomMargin = SlotUi.menuPixel(activity, 7)
            })
        val field = SlotUi.field(activity, hint, password)
        if (isRaLogin) {
            // The box is 45 canvas pixels: Android's 48dp minimum and 10dp
            // insets outgrew it on the KONKR and cut the text's top off.
            val side = SlotUi.menuPixel(activity, 13)
            field.setPadding(side, 0, side, 0)
            field.minHeight = 0
            field.minimumHeight = 0
            field.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            field.includeFontPadding = false
        }
        field.contentDescription = label
        field.setOnFocusChangeListener { view, focused ->
            if (focused) setFocusedTarget(view, scrollIntoView = false)
        }
        formBox.addView(field, LinearLayout.LayoutParams(-1, fieldHeight).apply {
            bottomMargin = fieldGap
        })
        fields.add(field)
        fieldLabels[field] = caption
        if (password) secretFields.add(field)
        return field
    }

    fun addButton(label: String, onClick: () -> Unit): TextView {
        val button = SlotUi.label(activity, label, 14f, ConsoleTheme.inkSecondary, upper = false).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), 0, dp(14), 0)
            isFocusable = true
            isClickable = true
            contentDescription = label
            setOnFocusChangeListener { view, focused ->
                if (focused) {
                    setFocusedTarget(view, scrollIntoView = false)
                } else {
                    applyTargetFocusStyle(view, focused = (focusedTarget === view))
                }
            }
            setOnClickListener {
                if (!busy) {
                    setFocusedTarget(this, scrollIntoView = false)
                    onClick()
                }
            }
        }
        actions.addView(button, LinearLayout.LayoutParams(-1, dp(42)).apply {
            bottomMargin = dp(4)
        })
        buttons.add(button)
        return button
    }

    /**
     * A row with a value Left / Right (or A) step through, as slot.'s own
     * settings: "REGION   < USA >". [onChange] hears the new index.
     */
    fun addChoice(label: String, values: List<String>, selected: Int, onChange: (Int) -> Unit): TextView {
        var index = selected.coerceIn(0, values.size - 1)
        val row = SlotUi.label(activity, "", 16f, SlotUi.menuMuted).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(SlotUi.menuEntryInset(activity), 0, SlotUi.menuEntryInset(activity), 0)
            isFocusable = true
            contentDescription = label
            setOnFocusChangeListener { view, focused ->
                if (focused) {
                    setFocusedTarget(view, scrollIntoView = false)
                } else {
                    applyTargetFocusStyle(view, focused = (focusedTarget === view))
                }
            }
        }
        fun show() { row.text = "$label   < ${values[index]} >" }
        show()
        choices[row] = { step ->
            index = (index + step + values.size) % values.size
            show()
            onChange(index)
        }
        row.setOnClickListener {
            if (!busy) {
                setFocusedTarget(row, scrollIntoView = false)
                choices[row]?.invoke(1)
            }
        }
        formBox.addView(row, LinearLayout.LayoutParams(-1, SlotUi.menuPixel(activity, 46)))
        buttons.add(row)
        return row
    }

    /** The legend's keys, in place of A SELECT and B BACK. */
    fun setLegend(vararg keys: Pair<String, String>) {
        legend.removeAllViews()
        legendKeys.clear()
        keys.forEachIndexed { i, (key, action) ->
            legend.addView(SlotUi.nativeHint(activity, key, action),
                LinearLayout.LayoutParams(-2, -2).apply { if (i > 0) leftMargin = dp(35) })
            legendKeys.add(key)
        }
        fitLegend()
    }

    /** The sentence under the title, for a form with several modes. */
    fun setMessage(message: String) {
        messageText?.text = message
    }

    /** Shows or hides a field with its label (a form's other mode). */
    fun setFieldVisible(field: EditText, visible: Boolean) {
        val state = if (visible) View.VISIBLE else View.GONE
        field.visibility = state
        fieldLabels[field]?.visibility = state
        if (!visible && (dialog.currentFocus == field || focusedTarget == field)) {
            setFocusedTarget(focusTargets().firstOrNull(), scrollIntoView = true)
        }
    }

    /** L1 and R1 switch a form's modes; the legend names them in place of
     *  A, an obvious key, so it still fits narrow screens. */
    fun setShoulders(left: String, right: String, onLeft: () -> Unit, onRight: () -> Unit) {
        onL1 = onLeft
        onR1 = onRight
        legend.removeAllViews()
        legend.addView(SlotUi.nativeHint(activity, "L1", left))
        legend.addView(SlotUi.nativeHint(activity, "R1", right),
            LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(35) })
        legend.addView(SlotUi.nativeHint(activity, "B", "BACK"),
            LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(35) })
        legendKeys.clear()
        legendKeys.addAll(listOf("L1", "R1", "B"))
        fitLegend()
    }

    /** The first field or button shown, focused. */
    fun focusFirst() {
        setFocusedTarget(focusTargets().firstOrNull(), scrollIntoView = true)
    }

    fun setError(message: String) {
        errorText.text = message
        errorText.visibility = if (message.isBlank()) View.GONE else View.VISIBLE
    }

    fun setBusy(value: Boolean) {
        busy = value
        buttons.forEach { it.isEnabled = !value; it.alpha = if (value) .52f else 1f }
        dialog.setCancelable(!value)
    }

    fun show() {
        dialog.show()
        dialog.window?.apply {
            setWindowAnimations(R.style.SlotWindowAnimation)
            setBackgroundDrawable(ColorDrawable(SlotUi.menuBackground))
            addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT)
            decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        }
        // Safe first choice on confirmations; first editable field on forms.
        // Start at the top after all inputs and buttons are measured.
        scroll.post { scroll.scrollTo(0, 0) }
        val first = fields.firstOrNull { it.visibility == View.VISIBLE } ?: buttons.firstOrNull()
        setFocusedTarget(first, scrollIntoView = false)
        if (first is EditText) {
            first.post { if (dialog.currentFocus == null) first.requestFocus() }
        }
    }

    fun dismiss() = dialog.dismiss()
    fun isShowing(): Boolean = dialog.isShowing
    private fun dp(amount: Int) = SlotUi.dp(activity, amount)
}
