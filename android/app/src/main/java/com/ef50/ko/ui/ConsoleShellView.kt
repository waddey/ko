package com.ef50.ko.ui

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.ef50.ko.MainActivity
import com.ef50.ko.R
import com.ef50.ko.RomLibrary
import com.ef50.ko.Systems
import com.ef50.ko.input.ConsoleAction
import com.ef50.ko.input.ConsoleKeyEngine
import com.ef50.ko.input.KeyMapperOverlay
import com.ef50.ko.ui.ConsoleTheme.dp
import com.ef50.ko.ui.ConsoleTheme.sdp
import com.ef50.ko.ui.ConsoleTheme.styleBody
import com.ef50.ko.ui.ConsoleTheme.styleLabel
import com.ef50.ko.ui.ConsoleTheme.styleTitle
import com.ef50.ko.ui.ConsoleTheme.ButtonRole
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Primary Minimal Flat Dark console home screen — 100% pure Kotlin Views,
 * all-SVG VectorDrawables, zero OpenGL, zero idle polling loop.
 */
internal class ConsoleShellView(
    context: Context,
    private val keyEngine: ConsoleKeyEngine,
    private val versionName: String,
    private val onLaunchRom: (entry: RomLibrary.IndexEntry, fresh: Boolean) -> Unit,
    private val onFocusRom: (uri: String) -> Unit = {},
    private val onLaunchApp: (packageName: String) -> Unit,
    private val onSelectCore: (uri: String, core: String) -> Unit,
    private val onHideGame: (uri: String) -> Unit,
    private val onConfirmHideGame: (title: String, onConfirmed: () -> Unit) -> Unit = { _, go -> go() },
    private val onRestoreHiddenGames: () -> Unit = {},
    private val onManageHiddenApps: (onChanged: () -> Unit) -> Unit = { done -> done() },
    private val onRemoveDuplicateRoms: () -> Unit = {},
    private val onThemeChangedExternal: () -> Unit = {},
    private val onCoverStyleChanged: () -> Unit = {},
    private val onTogglePlatform: (platformKey: String, hideNow: Boolean) -> Unit,
    private val onPickRomFolder: () -> Unit,
    private val onPickBiosFolder: () -> Unit,
    private val onRefreshLibrary: () -> Unit,
    private val onPickSaveFolder: () -> Unit,
    private val onPickStateFolder: () -> Unit,
    private val onCheckUpdates: () -> Unit,
    private val onInstallUpdate: () -> Unit = {},
    private val onUpdateChannelChanged: () -> Unit = {},
    private val onOpenChannelRelease: () -> Unit = {},
    private val onOpenRa: () -> Unit,
    private val onShowCredits: () -> Unit = {},
    private val onExportBackup: () -> Unit = {},
    private val onImportBackup: () -> Unit = {},
    private val onFetchCovers: () -> Unit = {},
    private val onCheckCheats: ((downloadMissing: Boolean, onProgress: (String) -> Unit, onDone: (String) -> Unit) -> Unit) = { _, _, _ -> },
    private val onResetPlaytime: () -> Unit = {},
    private val onManageCollections: (uri: String, title: String, onDone: () -> Unit) -> Unit = { _, _, done -> done() },
    private val onCreateCollection: (onDone: () -> Unit) -> Unit = { done -> done() },
    private val onManageAllCollections: (onDone: () -> Unit) -> Unit = { done -> done() },
    private val onPickCustomCover: (uri: String) -> Unit = {},
    private val onResetCustomCover: (uri: String) -> Unit = {},
    private val onSurpriseMe: (pool: List<RomLibrary.IndexEntry>, onJump: (RomLibrary.IndexEntry) -> Unit) -> Unit = { _, _ -> },
    private val onOpenPlatformDisplay: () -> Unit = {},
    private val onReorderPlatforms: (onChanged: () -> Unit) -> Unit = { done -> done() },
    private val onEmulationPrefsChanged: () -> Unit = {},
    private val onScreenTimersChanged: () -> Unit = {},
    private val onOrientationChanged: () -> Unit = {},
    private val onRequestImmersive: () -> Unit = {},
    private val onSleepTimerChanged: () -> Unit = {},
    private val activeSleepLabel: () -> String = { "" },
    private val onShowHardwareReport: () -> Unit = {},
    private val onReportIssue: () -> Unit = {},
) : FrameLayout(context) {

    data class DisplayItem(
        val id: String,
        val title: String,
        val platform: String,
        val isApp: Boolean,
        val rom: RomLibrary.IndexEntry? = null,
        val packageName: String? = null,
    )

    private val artCache = ConsoleArtCache(context)
    private var allRoms: List<RomLibrary.IndexEntry> = emptyList()
    private var awaitingInitialLibrary: Boolean = context
        .getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE)
        .getString(MainActivity.ROM_ROOT, null) != null
    private var romsByUri: Map<String, RomLibrary.IndexEntry> = emptyMap()
    private var romsByGameKey: Map<String, RomLibrary.IndexEntry> = emptyMap()
    private var androidApps: List<DisplayItem> = emptyList()
    private var favorites: LinkedHashSet<String> = ConsoleStore.loadFavorites(context.filesDir)
    private var recents: List<String> = ConsoleStore.loadRecents(context.filesDir)
    private var collections: LinkedHashMap<String, LinkedHashSet<String>> = CollectionsStore.loadAll(context.filesDir)
    private var playtime: Map<String, PlaytimeStore.Entry> = PlaytimeStore.loadAll(context.filesDir)
    private val lastPosBySection = HashMap<String, Int>()
    private val hiddenSystems: MutableSet<String> = ConsoleStore.hiddenSystems(context)

    private var sections: List<String> = emptyList()
    private var activeSection = 0
    private var shownItems: List<DisplayItem> = emptyList()
    private var selectedPos = 0
    private enum class SearchScope(val label: String) {
        CURRENT("This Shelf"),
        ALL("All Games"),
        FAVORITES("Favorites"),
    }

    private var searchQuery = ""
    private var searchVisible = false
    private var searchScope = SearchScope.CURRENT
    private var cols: Int = 5
    private var autoContinueTriggered = false

    // Views
    private val countPill = TextView(context)
    private val sectionTitle = TextView(context)
    private val scanBadge = TextView(context)
    private val artBadge = TextView(context)
    private val statusTray = LinearLayout(context)
    private var artStatusText: String = ""
    private var artHideRun: Runnable? = null
    private var lastCoverRefreshAt: Long = 0L
    private var coverRefreshPending = false
    private val brandMark: ImageView
    private val continueBtn: ImageView
    private val shuffleBtn: ImageView
    private val searchBtn: ImageView
    private val settingsBtn: ImageView
    private val searchBarIcon: ImageView
    private val searchScopePill = TextView(context)
    private val searchCloseBtn: ImageView
    private val searchHistoryScroll = HorizontalScrollView(context)
    private val searchHistoryRow = LinearLayout(context)
    private val emptyIcon: ImageView
    private val wifiIcon: ImageView
    private val btIcon: ImageView
    private val battIcon = BatteryIconView(context)
    private val battText = TextView(context)
    private val clockText = TextView(context)
    private var lastBattPct: Int = -1
    private var lastBattCharging: Boolean = false
    private val stripScroll = HorizontalScrollView(context)
    private val stripContainer = FrameLayout(context)
    private val stripIndicator = View(context)
    private val stripRow = LinearLayout(context)
    private val stripPills = ArrayList<LinearLayout>()
    private var stripIndicatorAnim: ConsoleAnim.Handle? = null
    private var stripScrollAnim: ConsoleAnim.Handle? = null
    private var lastStripSections: List<String> = emptyList()
    private var lastStripTheme: ThemeMode? = null
    private var lastStripAccent: AccentPreset? = null
    private var lastStripScale: Float = -1f
    private var lastStripLang: AppLanguage? = null
    private val stripDivider = View(context)
    private val gridTopShadow = View(context)
    private val gridBottomShadow = View(context)
    private val searchBar = LinearLayout(context)
    private val searchInput = EditText(context)
    private val legend = LinearLayout(context)
    private val grid: GridView
    private val emptyBox = LinearLayout(context)
    private val emptyTitle = TextView(context)
    private val emptySubtitle = TextView(context)
    private val emptyBtn = TextView(context)
    private val letterHud = LinearLayout(context)
    private val letterHudChar = TextView(context)
    private val letterHudMeta = TextView(context)
    private val letterHudHide = Runnable {
        ConsoleAnim.animateView(letterHud, 180L, toAlpha = 0f) {
            letterHud.visibility = View.GONE
        }
    }
    private val adapter = GridAdapter()

    // Active modal overlay (ActionSheet / Settings / KeyMapper)
    private var actionSheet: GameActionSheet? = null
    private var settingsOverlay: ConsoleSettingsOverlay? = null
    private var keyMapperOverlay: KeyMapperOverlay? = null
    private val rootLayout = LinearLayout(context)
    private var systemNavBottomInset: Int = 0
    private var updateStatusCode: Int = 0
    private var updateStatusText: String = ""
    private var updateProgressPct: Int = -1
    private var systemReceiverRegistered = false

    private var clockFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    private var lastClock24h = true
    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            runCatching {
                if (intent.action == Intent.ACTION_BATTERY_CHANGED) updateBattery(intent)
                updateClockAndWifi()
            }
        }
    }

    private fun computeCols(): Int {
        val override = ConsoleStore.gridColsOverride(context)
        if (override in 2..6) return override
        val widthDp = context.resources.displayMetrics.widthPixels / context.resources.displayMetrics.density
        val eff = widthDp / ConsoleTheme.uiScale
        return when {
            eff >= 900f -> 5
            eff >= 620f -> 4
            eff >= 420f -> 3
            else -> 2
        }
    }

    init {
        ConsoleTheme.syncTheme(context)
        ConsoleTheme.syncScale(context)
        setBackgroundColor(ConsoleTheme.bg)
        isFocusable = true
        isFocusableInTouchMode = true
        cols = computeCols()

        val root = rootLayout.apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 18), dp(context, 12), dp(context, 18), dp(context, 8) + systemNavBottomInset)
        }
        addView(root, LayoutParams(-1, -1))

        // --- Top Status Bar ---
        val topBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        brandMark = ConsoleTheme.iconView(context, R.drawable.ic_slot_mark, 22, ConsoleTheme.accent)
        sectionTitle.apply {
            text = "All Games"
            styleTitle(18f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(context, 9), 0, dp(context, 8), 0)
        }
        countPill.apply {
            text = "0"
            styleLabel(10.5f, ConsoleTheme.inkSecondary, tabular = true)
            background = ConsoleTheme.pillBg(context, ConsoleTheme.surface, ConsoleTheme.border, 1f)
            setPadding(dp(context, 9), dp(context, 3), dp(context, 9), dp(context, 3))
        }
        // Left cluster dynamically caps sectionTitle so countPill hugs it and right-side icons never clip.
        val leftCluster = object : LinearLayout(context) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                val avail = MeasureSpec.getSize(widthMeasureSpec)
                val unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
                brandMark.measure(unspecified, unspecified)
                countPill.measure(unspecified, unspecified)
                val reserved = brandMark.measuredWidth + countPill.measuredWidth + dp(context, 4)
                sectionTitle.maxWidth = (avail - reserved).coerceAtLeast(dp(context, 48))
                super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            }
        }.apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        leftCluster.addView(brandMark)
        leftCluster.addView(sectionTitle)
        leftCluster.addView(countPill)
        topBar.addView(leftCluster, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(context, 8) })

        // Quick Continue Last Game SVG button (36dp touch target)
        continueBtn = ConsoleTheme.iconView(context, R.drawable.ic_ui_play, 17, ConsoleTheme.inkSecondary).apply {
            visibility = View.GONE
            setPadding(dp(context, 9), dp(context, 9), dp(context, 9), dp(context, 9))
            setOnClickListener {
                launchLastRecentGame()
            }
        }
        topBar.addView(continueBtn, LinearLayout.LayoutParams(dp(context, 36), dp(context, 36)).apply { rightMargin = dp(context, 2) })

        // Quick Surprise Me / Random Game SVG button (36dp touch target)
        shuffleBtn = ConsoleTheme.iconView(context, R.drawable.ic_ui_shuffle, 17, ConsoleTheme.inkSecondary).apply {
            visibility = View.GONE
            setPadding(dp(context, 9), dp(context, 9), dp(context, 9), dp(context, 9))
            setOnClickListener {
                triggerSurpriseMe()
            }
        }
        topBar.addView(shuffleBtn, LinearLayout.LayoutParams(dp(context, 36), dp(context, 36)).apply { rightMargin = dp(context, 2) })

        // Quick Search SVG button (36dp touch target for kids & adults)
        searchBtn = ConsoleTheme.iconView(context, R.drawable.ic_ui_search, 18, ConsoleTheme.inkSecondary).apply {
            setPadding(dp(context, 9), dp(context, 9), dp(context, 9), dp(context, 9))
            setOnClickListener { toggleSearch() }
        }
        topBar.addView(searchBtn, LinearLayout.LayoutParams(dp(context, 36), dp(context, 36)).apply { rightMargin = dp(context, 4) })

        // Quick Settings SVG button (36dp touch target for kids & adults)
        settingsBtn = ConsoleTheme.iconView(context, R.drawable.ic_ui_settings, 18, ConsoleTheme.inkSecondary).apply {
            setPadding(dp(context, 9), dp(context, 9), dp(context, 9), dp(context, 9))
            setOnClickListener {
                if (ConsoleStore.isKidSafeMode(context)) {
                    com.ef50.ko.SlotToast.makeText(
                        context,
                        "Kid-Safe Mode: Hold START (1.5s) for Settings",
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    openSettings()
                }
            }
        }
        topBar.addView(settingsBtn, LinearLayout.LayoutParams(dp(context, 36), dp(context, 36)).apply { rightMargin = dp(context, 8) })

        wifiIcon = ConsoleTheme.iconView(context, R.drawable.ic_ui_wifi, 16, ConsoleTheme.inkSecondary)
        topBar.addView(wifiIcon, LinearLayout.LayoutParams(dp(context, 16), dp(context, 16)).apply { rightMargin = dp(context, 8) })

        btIcon = ConsoleTheme.iconView(context, R.drawable.ic_ui_bluetooth, 16, ConsoleTheme.inkSecondary)
        topBar.addView(btIcon, LinearLayout.LayoutParams(dp(context, 16), dp(context, 16)).apply { rightMargin = dp(context, 10) })

        topBar.addView(battIcon, LinearLayout.LayoutParams(dp(context, 22), dp(context, 13)).apply { rightMargin = dp(context, 5) })

        battText.apply {
            text = "--%"
            styleLabel(11f, ConsoleTheme.inkSecondary, tabular = true)
        }
        topBar.addView(battText, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(context, 12) })
        applyStatusBarPrefs()

        clockText.apply {
            text = clockFmt.format(Date())
            styleLabel(12f, ConsoleTheme.inkSecondary, tabular = true)
        }
        topBar.addView(clockText)
        root.addView(topBar, LinearLayout.LayoutParams(-1, dp(context, 38)))

        // --- Platform Filter Strip ---
        stripScroll.apply {
            isHorizontalScrollBarEnabled = false
            clipChildren = false
            clipToPadding = false
            setPadding(0, dp(context, 2), 0, dp(context, 2))
            stripContainer.clipChildren = false
            stripContainer.clipToPadding = false
            stripIndicator.apply {
                visibility = View.INVISIBLE
                background = ConsoleTheme.pillBg(context, ConsoleTheme.focusRing, ConsoleTheme.focusRing, 1f)
                outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
                elevation = ConsoleTheme.dpF(context, 4f)
                val sh = ConsoleTheme.cardShadowColor(focused = true)
                outlineSpotShadowColor = sh
                outlineAmbientShadowColor = sh
            }
            stripRow.orientation = LinearLayout.HORIZONTAL
            stripRow.gravity = Gravity.CENTER_VERTICAL
            stripRow.clipChildren = false
            stripRow.clipToPadding = false
            stripRow.elevation = ConsoleTheme.dpF(context, 5f)
            stripRow.outlineProvider = null
            stripContainer.addView(stripIndicator, LayoutParams(0, 0))
            stripContainer.addView(stripRow, LayoutParams(-2, -1))
            addView(stripContainer, LayoutParams(-2, -1))
        }
        root.addView(stripScroll, LinearLayout.LayoutParams(-1, dp(context, 44)).apply { topMargin = dp(context, 6) })

        // Subtle separator line cleanly dividing platform strip from game cards
        stripDivider.apply {
            setBackgroundColor(ConsoleTheme.border)
            alpha = 0.7f
        }
        root.addView(stripDivider, LinearLayout.LayoutParams(-1, dp(context, 1).coerceAtLeast(1)).apply {
            topMargin = dp(context, 4)
        })

        // --- Collapsible Search Bar ---
        searchBar.apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            background = ConsoleTheme.flatBox(context, ConsoleTheme.surface, 10f, ConsoleTheme.borderStrong, 1f)
            setPadding(dp(context, 12), dp(context, 6), dp(context, 10), dp(context, 6))
        }
        searchBarIcon = ConsoleTheme.iconView(context, R.drawable.ic_ui_search, 16, ConsoleTheme.accent)
        searchBar.addView(searchBarIcon)
        searchInput.apply {
            hint = "Filter games by title…"
            setHintTextColor(ConsoleTheme.inkMuted)
            setTextColor(ConsoleTheme.ink)
            typeface = ConsoleTheme.medium()
            textSize = 13.5f
            background = null
            isSingleLine = true
            isFocusable = false
            isFocusableInTouchMode = false
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setPadding(dp(context, 10), dp(context, 2), dp(context, 10), dp(context, 2))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    searchQuery = s?.toString().orEmpty().trim()
                    selectedPos = 0
                    rebuildSearchHistoryChips()
                    applyFilter()
                }
            })
            setOnEditorActionListener { _, actionId, event ->
                val isEnter = event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN
                if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE || isEnter) {
                    if (searchQuery.length >= 2) {
                        ConsoleStore.addSearchHistory(context, searchQuery)
                        rebuildSearchHistoryChips()
                    }
                    hideKeyboard()
                    true
                } else false
            }
        }
        searchBar.addView(searchInput, LinearLayout.LayoutParams(0, -2, 1f))
        searchScopePill.apply {
            text = searchScope.label
            styleLabel(10f, ConsoleTheme.accent)
            background = ConsoleTheme.pillBg(context, ConsoleTheme.accentDim, ConsoleTheme.accent, 1f)
            setPadding(dp(context, 10), dp(context, 4), dp(context, 10), dp(context, 4))
            setOnClickListener { cycleSearchScope() }
        }
        searchBar.addView(searchScopePill, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(context, 8) })
        searchCloseBtn = ConsoleTheme.iconView(context, R.drawable.ic_ui_close, 16, ConsoleTheme.inkSecondary).apply {
            setOnClickListener {
                searchInput.setText("")
                toggleSearch(false)
            }
        }
        searchBar.addView(searchCloseBtn)
        root.addView(searchBar, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(context, 6) })

        // Recent Search History chips row (shown below search bar when query is empty)
        searchHistoryScroll.apply {
            visibility = View.GONE
            isHorizontalScrollBarEnabled = false
            searchHistoryRow.orientation = LinearLayout.HORIZONTAL
            searchHistoryRow.gravity = Gravity.CENTER_VERTICAL
            addView(searchHistoryRow, LayoutParams(-2, -2))
        }
        root.addView(searchHistoryScroll, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(context, 5) })

        // --- Content Area (Grid + Empty State) ---
        val contentFrame = FrameLayout(context).apply {
            clipChildren = true
            clipToPadding = true
        }
        grid = GridView(context).apply {
            numColumns = cols
            horizontalSpacing = dp(context, 12)
            verticalSpacing = dp(context, 12)
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            selector = ColorDrawable(Color.TRANSPARENT)
            isFocusable = false
            isFocusableInTouchMode = false
            isVerticalScrollBarEnabled = false
            clipChildren = true
            clipToPadding = false
            setPadding(dp(context, 8), dp(context, 14), dp(context, 8), dp(context, 16))
            adapter = this@ConsoleShellView.adapter
            setOnItemClickListener { _, _, position, _ ->
                selectedPos = position
                this@ConsoleShellView.adapter.notifyDataSetChanged()
                launchSelected(fresh = false)
            }
            setOnItemLongClickListener { _, _, position, _ ->
                selectedPos = position
                this@ConsoleShellView.adapter.notifyDataSetChanged()
                openActionSheet()
                true
            }
        }
        contentFrame.addView(grid, LayoutParams(-1, -1))

        // Top & bottom shelf edge shadows so cards glide cleanly beneath the platform bar & above the legend
        gridTopShadow.apply {
            background = ConsoleTheme.shelfShadowDrawable(topToBottom = true)
            isClickable = false
            isFocusable = false
        }
        contentFrame.addView(gridTopShadow, LayoutParams(-1, dp(context, 14), Gravity.TOP))

        gridBottomShadow.apply {
            background = ConsoleTheme.shelfShadowDrawable(topToBottom = false)
            isClickable = false
            isFocusable = false
        }
        contentFrame.addView(gridBottomShadow, LayoutParams(-1, dp(context, 10), Gravity.BOTTOM))

        emptyBox.apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            background = ConsoleTheme.flatBox(context, ConsoleTheme.surface, 16f, ConsoleTheme.border, 1f)
            setPadding(dp(context, 32), dp(context, 28), dp(context, 32), dp(context, 28))
        }
        emptyIcon = ConsoleTheme.iconView(context, R.drawable.ic_ui_folder, 38, ConsoleTheme.accent)
        emptyBox.addView(emptyIcon)
        emptyTitle.apply {
            text = AppStrings.t("no_games")
            styleTitle(17f)
            setPadding(0, dp(context, 12), 0, dp(context, 4))
        }
        emptyBox.addView(emptyTitle)
        emptySubtitle.apply {
            text = "Choose your ROM folder to populate your library."
            styleLabel(12f, ConsoleTheme.inkSecondary)
            gravity = Gravity.CENTER
        }
        emptyBox.addView(emptySubtitle)
        emptyBtn.apply {
            text = AppStrings.t("choose_rom_folder")
            styleBody(13f, ConsoleTheme.bg, bold = true)
            background = ConsoleTheme.pillBg(context, ConsoleTheme.focusRing)
            setPadding(dp(context, 18), dp(context, 9), dp(context, 18), dp(context, 9))
            setOnClickListener { onPickRomFolder() }
        }
        emptyBox.addView(emptyBtn, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(context, 16) })
        contentFrame.addView(emptyBox, LayoutParams(dp(context, 380), -2, Gravity.CENTER))

        // Compact floating status tray inside contentFrame so scan/cover/update pills never clip topBar icons
        // or sit above Settings / Action Sheet / Gameplay.
        statusTray.apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            isClickable = false
            isFocusable = false
            elevation = ConsoleTheme.dpF(context, 6f)
        }
        scanBadge.apply {
            visibility = View.GONE
            styleLabel(10.5f, ConsoleTheme.accent, tabular = true)
            background = ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.accent, 1f)
            setPadding(dp(context, 9), dp(context, 3), dp(context, 9), dp(context, 3))
            elevation = ConsoleTheme.dpF(context, 4f)
        }
        artBadge.apply {
            visibility = View.GONE
            styleLabel(10.5f, ConsoleTheme.accent, tabular = true)
            background = ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.accent, 1f)
            setPadding(dp(context, 9), dp(context, 3), dp(context, 9), dp(context, 3))
            elevation = ConsoleTheme.dpF(context, 4f)
        }
        statusTray.addView(scanBadge, LinearLayout.LayoutParams(-2, -2))
        statusTray.addView(artBadge, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(context, 6) })
        contentFrame.addView(statusTray, LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply {
            rightMargin = dp(context, 10)
            bottomMargin = dp(context, 10)
        })

        root.addView(contentFrame, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(context, 4) })

        // --- Bottom Dynamic SVG Legend Bar ---
        legend.apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 2), dp(context, 4), dp(context, 2), 0)
        }
        rebuildLegend()
        root.addView(legend, LinearLayout.LayoutParams(-1, sdp(context, 30)))

        // Quick Letter-Jump HUD Pill (shown briefly on R2 jump)
        letterHud.apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            alpha = 0f
            isClickable = false
            isFocusable = false
            background = ConsoleTheme.flatBox(context, ConsoleTheme.bgOverlay, 20f, ConsoleTheme.accent, 1.5f)
            setPadding(dp(context, 28), dp(context, 18), dp(context, 28), dp(context, 16))
        }
        letterHudChar.apply {
            text = "A"
            styleTitle(50f, ConsoleTheme.accent)
            gravity = Gravity.CENTER
        }
        letterHudMeta.apply {
            text = "1 / 1"
            styleLabel(11f, ConsoleTheme.inkSecondary, tabular = true)
            gravity = Gravity.CENTER
        }
        letterHud.addView(letterHudChar)
        letterHud.addView(letterHudMeta)
        addView(letterHud, LayoutParams(dp(context, 118), dp(context, 118), Gravity.CENTER))

        rebuildSections()
        applyFilter()
        updateClockAndWifi()
    }

    fun rebuildLegend() {
        legend.visibility = if (ConsoleStore.showLegendBar(context)) View.VISIBLE else View.GONE
        legend.removeAllViews()
        if (legend.visibility != View.VISIBLE) return
        val iconPx = sdp(context, 17)
        fun addHint(role: ButtonRole, label: String, trailingDp: Int = 9) {
            val iv = ImageView(context).apply {
                setImageResource(ConsoleTheme.buttonIcon(context, role))
                imageTintList = android.content.res.ColorStateList.valueOf(ConsoleTheme.inkSecondary)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            legend.addView(iv, LinearLayout.LayoutParams(iconPx, iconPx))
            legend.addView(TextView(context).apply {
                text = label
                styleLabel(10.5f, ConsoleTheme.inkSecondary)
                setPadding(dp(context, 4), 0, dp(context, trailingDp), 0)
            })
        }
        fun addDualHint(role1: ButtonRole, role2: ButtonRole, label: String, trailingDp: Int = 9) {
            val iv1 = ImageView(context).apply {
                setImageResource(ConsoleTheme.buttonIcon(context, role1))
                imageTintList = android.content.res.ColorStateList.valueOf(ConsoleTheme.inkSecondary)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            val iv2 = ImageView(context).apply {
                setImageResource(ConsoleTheme.buttonIcon(context, role2))
                imageTintList = android.content.res.ColorStateList.valueOf(ConsoleTheme.inkSecondary)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            legend.addView(iv1, LinearLayout.LayoutParams(iconPx, iconPx))
            legend.addView(iv2, LinearLayout.LayoutParams(iconPx, iconPx).apply { leftMargin = dp(context, 2) })
            legend.addView(TextView(context).apply {
                text = label
                styleLabel(10.5f, ConsoleTheme.inkSecondary)
                setPadding(dp(context, 4), 0, dp(context, trailingDp), 0)
            })
        }
        addHint(ButtonRole.CONFIRM, AppStrings.t("act_play"))
        addHint(ButtonRole.OPTIONS, AppStrings.t("options"))
        addHint(ButtonRole.FAVORITE, AppStrings.t("favorite"))
        addDualHint(ButtonRole.L1, ButtonRole.R1, "Platform")
        addHint(ButtonRole.SELECT, AppStrings.t("search"))
        addDualHint(ButtonRole.L2, ButtonRole.R2, "A-Z")
        legend.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        addHint(ButtonRole.START, AppStrings.t("settings"), trailingDp = 0)
    }

    fun onControllersChanged() {
        post {
            rebuildLegend()
            settingsOverlay?.refreshControllers()
            keyMapperOverlay?.refreshControllers()
        }
    }

    fun applyDisplayScale() {
        ConsoleTheme.syncScale(context)
        cols = computeCols()
        grid.numColumns = cols
        sectionTitle.styleTitle(18f)
        countPill.styleLabel(10.5f, ConsoleTheme.inkSecondary, tabular = true)
        scanBadge.styleLabel(10.5f, ConsoleTheme.accent, tabular = true)
        artBadge.styleLabel(10.5f, ConsoleTheme.accent, tabular = true)
        battText.styleLabel(11f, ConsoleTheme.inkSecondary, tabular = true)
        clockText.styleLabel(12f, ConsoleTheme.inkSecondary, tabular = true)
        (legend.layoutParams as? LinearLayout.LayoutParams)?.height = sdp(context, 30)
        rebuildStrip()
        rebuildLegend()
        adapter.notifyDataSetChanged()
        ensureSelectedVisible()
        requestLayout()
    }

    fun applyTheme() {
        ConsoleTheme.syncTheme(context)
        setBackgroundColor(ConsoleTheme.bg)
        val accentTint = android.content.res.ColorStateList.valueOf(ConsoleTheme.accent)
        val secTint = android.content.res.ColorStateList.valueOf(ConsoleTheme.inkSecondary)
        brandMark.imageTintList = accentTint
        sectionTitle.setTextColor(ConsoleTheme.ink)
        countPill.setTextColor(ConsoleTheme.inkSecondary)
        countPill.background = ConsoleTheme.pillBg(context, ConsoleTheme.surface, ConsoleTheme.border, 1f)
        scanBadge.setTextColor(ConsoleTheme.accent)
        scanBadge.background = ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.accent, 1f)
        artBadge.setTextColor(ConsoleTheme.accent)
        artBadge.background = ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.accent, 1f)
        stripIndicator.background = ConsoleTheme.pillBg(context, ConsoleTheme.focusRing, ConsoleTheme.focusRing, 1f)
        val indShadow = ConsoleTheme.cardShadowColor(focused = true)
        stripIndicator.outlineSpotShadowColor = indShadow
        stripIndicator.outlineAmbientShadowColor = indShadow
        stripDivider.setBackgroundColor(ConsoleTheme.border)
        gridTopShadow.background = ConsoleTheme.shelfShadowDrawable(topToBottom = true)
        gridBottomShadow.background = ConsoleTheme.shelfShadowDrawable(topToBottom = false)
        continueBtn.imageTintList = secTint
        shuffleBtn.imageTintList = secTint
        searchBtn.imageTintList = secTint
        settingsBtn.imageTintList = secTint
        searchBar.background = ConsoleTheme.flatBox(context, ConsoleTheme.surface, 10f, ConsoleTheme.borderStrong, 1f)
        searchBarIcon.imageTintList = accentTint
        searchScopePill.setTextColor(ConsoleTheme.accent)
        searchScopePill.background = ConsoleTheme.pillBg(context, ConsoleTheme.accentDim, ConsoleTheme.accent, 1f)
        searchCloseBtn.imageTintList = secTint
        searchInput.hint = AppStrings.t("search_games_hint")
        searchInput.setTextColor(ConsoleTheme.ink)
        searchInput.setHintTextColor(ConsoleTheme.inkMuted)
        rebuildSearchHistoryChips()
        emptyBox.background = ConsoleTheme.flatBox(context, ConsoleTheme.surface, 16f, ConsoleTheme.border, 1f)
        emptyIcon.imageTintList = accentTint
        emptyTitle.text = AppStrings.t("no_games")
        emptyTitle.setTextColor(ConsoleTheme.ink)
        emptySubtitle.setTextColor(ConsoleTheme.inkSecondary)
        emptyBtn.text = AppStrings.t("choose_rom_folder")
        emptyBtn.setTextColor(ConsoleTheme.bg)
        emptyBtn.background = ConsoleTheme.pillBg(context, ConsoleTheme.focusRing)
        sections.getOrNull(activeSection)?.let { sectionTitle.text = ConsoleTheme.platformDisplayName(it) }
        letterHud.background = ConsoleTheme.flatBox(context, ConsoleTheme.bgOverlay, 20f, ConsoleTheme.accent, 1.5f)
        letterHudChar.setTextColor(ConsoleTheme.accent)
        letterHudMeta.setTextColor(ConsoleTheme.inkSecondary)
        battIcon.refreshTheme()
        battText.setTextColor(
            when {
                lastBattCharging -> ConsoleTheme.success
                lastBattPct in 0..15 -> ConsoleTheme.danger
                lastBattPct in 16..30 -> ConsoleTheme.warning
                else -> ConsoleTheme.inkSecondary
            }
        )
        clockText.setTextColor(ConsoleTheme.inkSecondary)
        applyStatusBarPrefs()
        updateClockAndWifi()
        rebuildStrip()
        rebuildLegend()
        adapter.notifyDataSetChanged()
    }

    fun applySystemBottomInset(bottomPx: Int) {
        val next = bottomPx.coerceAtLeast(0)
        if (next == systemNavBottomInset) return
        systemNavBottomInset = next
        rootLayout.setPadding(dp(context, 18), dp(context, 12), dp(context, 18), dp(context, 8) + next)
        settingsOverlay?.setPadding(0, 0, 0, next)
        actionSheet?.setPadding(0, 0, 0, next)
        keyMapperOverlay?.setPadding(0, 0, 0, next)
    }

    fun openSearchFromExternal() {
        settingsOverlay?.let {
            it.toggleSearch()
            return
        }
        toggleSearch()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        resumeSystemMonitors()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(letterHudHide)
        artHideRun?.let { removeCallbacks(it) }
        artHideRun = null
        stripIndicatorAnim?.cancel()
        stripIndicatorAnim = null
        stripScrollAnim?.cancel()
        stripScrollAnim = null
        pauseSystemMonitors()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val nextCols = computeCols()
        val colsChanged = nextCols != cols
        if (colsChanged) {
            cols = nextCols
            grid.numColumns = cols
        }
        if (colsChanged || w != oldw) {
            adapter.notifyDataSetChanged()
        }
    }

    fun resumeSystemMonitors() {
        if (!systemReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(Intent.ACTION_TIME_TICK)
                addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            }
            val sticky = runCatching { context.registerReceiver(systemReceiver, filter) }.getOrNull()
            systemReceiverRegistered = true
            if (sticky != null) updateBattery(sticky)
        }
        applyStatusBarPrefs()
        updateClockAndWifi()
    }

    fun applyStatusBarPrefs() {
        val showWifi = ConsoleStore.showWifiIcon(context)
        val showBt = ConsoleStore.showBluetoothIcon(context)
        val battMode = ConsoleStore.batteryDisplayMode(context)
        val showBattIcon = battMode == BatteryDisplayMode.BOTH || battMode == BatteryDisplayMode.ICON
        val showBattPct = battMode == BatteryDisplayMode.BOTH || battMode == BatteryDisplayMode.PERCENT

        wifiIcon.visibility = if (showWifi) View.VISIBLE else View.GONE
        btIcon.visibility = if (showBt) View.VISIBLE else View.GONE
        battIcon.visibility = if (showBattIcon) View.VISIBLE else View.GONE
        battText.visibility = if (showBattPct) View.VISIBLE else View.GONE

        (battIcon.layoutParams as? LinearLayout.LayoutParams)?.let { lp ->
            lp.rightMargin = dp(context, if (showBattPct) 5 else 12)
            battIcon.layoutParams = lp
        }
        (wifiIcon.layoutParams as? LinearLayout.LayoutParams)?.let { lp ->
            lp.rightMargin = dp(context, if (showBt) 8 else 10)
            wifiIcon.layoutParams = lp
        }
    }

    fun pauseSystemMonitors() {
        if (systemReceiverRegistered) {
            runCatching { context.unregisterReceiver(systemReceiver) }
            systemReceiverRegistered = false
        }
    }

    fun trimArtCache(clearAll: Boolean) {
        artCache.trimToMemory(clearAll)
    }

    fun isSearchFocused(): Boolean =
        (searchVisible && searchInput.hasFocus()) || (settingsOverlay?.isSearchFocused() == true)
    fun hasModalOpen(): Boolean = actionSheet != null || settingsOverlay != null || keyMapperOverlay != null

    fun setHiddenSystems(keys: Set<String>) {
        hiddenSystems.clear()
        keys.forEach { hiddenSystems.add(it.lowercase(Locale.ROOT)) }
        rebuildSections()
        applyFilter()
    }

    fun currentRoms(): List<RomLibrary.IndexEntry> = allRoms

    fun markInitialLibraryLoaded() {
        if (awaitingInitialLibrary) {
            awaitingInitialLibrary = false
            applyFilter()
        }
    }

    fun setGames(entries: List<RomLibrary.IndexEntry>) {
        awaitingInitialLibrary = false
        allRoms = entries.sortedBy { it.displayTitle.ifBlank { it.title }.lowercase(Locale.ROOT) }
        romsByUri = allRoms.associateBy { it.uri }
        val byKey = HashMap<String, RomLibrary.IndexEntry>(allRoms.size)
        for (e in allRoms) {
            runCatching { com.ef50.ko.GameKeys.name(e.uri) }.getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?.let { byKey.putIfAbsent(it, e) }
        }
        romsByGameKey = byKey
        rebuildSections()
        applyFilter()
        updateQuickActionButtons()
        if (!autoContinueTriggered && ConsoleStore.continueMode(context) == ContinueMode.AUTO_LAUNCH) {
            autoContinueTriggered = true
            val target = findLastRecentRom()
            if (target != null) {
                postDelayed({
                    if (isAttachedToWindow && !hasModalOpen()) {
                        onLaunchRom(target, false)
                    }
                }, 320L)
            }
        }
    }

    fun onCustomCoverUpdated(uri: String) {
        artCache.invalidate(uri)
        post {
            adapter.notifyDataSetChanged()
        }
    }

    private fun findLastRecentRom(): RomLibrary.IndexEntry? {
        for (r in recents) {
            val found = romsByUri[r] ?: romsByGameKey[r]
                ?: allRoms.firstOrNull {
                    it.filename.isNotEmpty() && r.endsWith(it.filename, ignoreCase = true)
                }
            if (found != null && found.platform.lowercase(Locale.ROOT) !in hiddenSystems) return found
        }
        return null
    }

    private fun updateQuickActionButtons() {
        val showContinue = ConsoleStore.continueMode(context) != ContinueMode.OFF && findLastRecentRom() != null
        continueBtn.visibility = if (showContinue) View.VISIBLE else View.GONE
        shuffleBtn.visibility = if (allRoms.isNotEmpty()) View.VISIBLE else View.GONE
    }

    private fun launchLastRecentGame() {
        val entry = findLastRecentRom() ?: run {
            com.ef50.ko.SlotToast.makeText(context, "No recent game yet.", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        UiSoundEffects.playConfirm(context)
        onLaunchRom(entry, false)
    }

    private fun triggerSurpriseMe() {
        val visible = shownItems.mapNotNull { it.rom }
        val pool = if (visible.size >= 2) visible else allRoms.filter { it.platform.lowercase(Locale.ROOT) !in hiddenSystems }
        if (pool.isEmpty()) {
            com.ef50.ko.SlotToast.makeText(context, "Load games first to use Surprise Me.", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        UiSoundEffects.playConfirm(context)
        onSurpriseMe(pool) { entry ->
            val targetIdx = shownItems.indexOfFirst { it.id == entry.uri }
            if (targetIdx >= 0) {
                selectedPos = targetIdx
                adapter.notifyDataSetChanged()
                ensureSelectedVisible()
            } else {
                val secIdx = sections.indexOf(entry.platform).takeIf { it >= 0 }
                    ?: sections.indexOf(ConsoleTheme.SECTION_ALL)
                if (secIdx >= 0) switchSection(secIdx)
                val nextIdx = shownItems.indexOfFirst { it.id == entry.uri }
                if (nextIdx >= 0) {
                    selectedPos = nextIdx
                    adapter.notifyDataSetChanged()
                    ensureSelectedVisible()
                }
            }
        }
    }

    private fun cycleSearchScope() {
        val vals = SearchScope.entries
        searchScope = vals[(vals.indexOf(searchScope) + 1) % vals.size]
        searchScopePill.text = searchScope.label
        UiSoundEffects.playSwitch(context)
        selectedPos = 0
        applyFilter()
    }

    private fun rebuildSearchHistoryChips() {
        searchHistoryRow.removeAllViews()
        if (!searchVisible || searchQuery.isNotEmpty()) {
            searchHistoryScroll.visibility = View.GONE
            return
        }
        val history = ConsoleStore.searchHistory(context)
        if (history.isEmpty()) {
            searchHistoryScroll.visibility = View.GONE
            return
        }
        searchHistoryRow.addView(TextView(context).apply {
            text = "Recent:"
            styleLabel(10f, ConsoleTheme.inkMuted)
            setPadding(dp(context, 4), 0, dp(context, 8), 0)
        })
        history.forEach { term ->
            val chip = TextView(context).apply {
                text = term
                styleLabel(10.5f, ConsoleTheme.inkSecondary)
                background = ConsoleTheme.pillBg(context, ConsoleTheme.surface, ConsoleTheme.border, 1f)
                setPadding(dp(context, 10), dp(context, 4), dp(context, 10), dp(context, 4))
                setOnClickListener {
                    searchInput.setText(term)
                    searchInput.setSelection(term.length)
                    UiSoundEffects.playConfirm(context)
                }
            }
            searchHistoryRow.addView(chip, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(context, 6) })
        }
        val clearChip = TextView(context).apply {
            text = "Clear"
            styleLabel(10f, ConsoleTheme.danger)
            setPadding(dp(context, 8), dp(context, 4), dp(context, 8), dp(context, 4))
            setOnClickListener {
                ConsoleStore.clearSearchHistory(context)
                rebuildSearchHistoryChips()
            }
        }
        searchHistoryRow.addView(clearChip)
        searchHistoryScroll.visibility = View.VISIBLE
    }

    fun loadAndroidAppsAsync() {
        Thread({
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = runCatching { pm.queryIntentActivities(intent, 0) }.getOrDefault(emptyList())
            val selfPkg = context.packageName
            val list = resolved
                .filter { it.activityInfo.packageName != selfPkg }
                .map {
                    val pkg = it.activityInfo.packageName
                    DisplayItem(
                        id = "android://$pkg",
                        title = it.loadLabel(pm).toString(),
                        platform = ConsoleTheme.SECTION_APPS,
                        isApp = true,
                        packageName = pkg,
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.title.lowercase(Locale.ROOT) }
            post {
                androidApps = list
                rebuildSections()
                if (sections.getOrNull(activeSection) == ConsoleTheme.SECTION_APPS) {
                    applyFilter()
                }
            }
        }, "slot-ui-apps").start()
    }

    fun unlistGame(uri: String) {
        allRoms = allRoms.filterNot { it.uri == uri }
        romsByUri = allRoms.associateBy { it.uri }
        applyFilter()
    }

    fun refreshState() {
        favorites = ConsoleStore.loadFavorites(context.filesDir)
        recents = ConsoleStore.loadRecents(context.filesDir)
        collections = CollectionsStore.loadAll(context.filesDir)
        playtime = PlaytimeStore.loadAll(context.filesDir)
        rebuildSections()
        applyFilter()
    }

    private fun updateStatusTrayVisibility() {
        statusTray.visibility =
            if (scanBadge.visibility == View.VISIBLE || artBadge.visibility == View.VISIBLE) View.VISIBLE
            else View.GONE
    }

    fun setScanProgress(done: Int, total: Int) {
        post {
            if (done <= 0 && total <= 0) {
                scanBadge.visibility = View.GONE
                updateStatusTrayVisibility()
                return@post
            }
            scanBadge.visibility = View.VISIBLE
            scanBadge.text = if (total > 0) "Scanning $done/$total" else "Found $done…"
            updateStatusTrayVisibility()
        }
    }

    fun setArtworkProgress(checked: Int, total: Int, saved: Int, active: Boolean, added: Int = 0) {
        post {
            artHideRun?.let { removeCallbacks(it) }
            artHideRun = null
            if (active) {
                artBadge.visibility = View.VISIBLE
                artBadge.setTextColor(ConsoleTheme.accent)
                artBadge.background = ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.accent, 1f)
                if (total > 0) {
                    artBadge.text = "Covers $checked/$total"
                    artStatusText = "$checked / $total · $saved saved"
                } else {
                    artBadge.text = "Covers…"
                    artStatusText = "Checking catalog…"
                }
                settingsOverlay?.setArtworkStatus(artStatusText)
                updateStatusTrayVisibility()
            } else {
                when {
                    added > 0 -> {
                        val noun = if (added == 1) "cover" else "covers"
                        artBadge.visibility = View.VISIBLE
                        artBadge.text = "✓ $added $noun added"
                        artBadge.setTextColor(ConsoleTheme.success)
                        artBadge.background = ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.success, 1f)
                        artStatusText = "Done · $added added"
                        settingsOverlay?.setArtworkStatus(artStatusText)
                        updateStatusTrayVisibility()
                        val r = Runnable {
                            artHideRun = null
                            artBadge.visibility = View.GONE
                            updateStatusTrayVisibility()
                        }
                        artHideRun = r
                        postDelayed(r, 3500L)
                    }
                    total > 0 -> {
                        artBadge.visibility = View.VISIBLE
                        artBadge.text = "Covers complete"
                        artBadge.setTextColor(ConsoleTheme.success)
                        artBadge.background = ConsoleTheme.pillBg(context, ConsoleTheme.surfaceElevated, ConsoleTheme.success, 1f)
                        artStatusText = "Done · All checked ($checked/$total)"
                        settingsOverlay?.setArtworkStatus(artStatusText)
                        updateStatusTrayVisibility()
                        val r = Runnable {
                            artHideRun = null
                            artBadge.visibility = View.GONE
                            updateStatusTrayVisibility()
                        }
                        artHideRun = r
                        postDelayed(r, 2500L)
                    }
                    else -> {
                        artBadge.visibility = View.GONE
                        artStatusText = ""
                        settingsOverlay?.setArtworkStatus("")
                        updateStatusTrayVisibility()
                    }
                }
            }
        }
    }

    fun onCoverSaved(uri: String) {
        artCache.invalidate(uri)
        post {
            val now = android.os.SystemClock.uptimeMillis()
            val elapsed = now - lastCoverRefreshAt
            if (elapsed >= 400L) {
                lastCoverRefreshAt = now
                coverRefreshPending = false
                adapter.notifyDataSetChanged()
            } else if (!coverRefreshPending) {
                coverRefreshPending = true
                postDelayed({
                    coverRefreshPending = false
                    lastCoverRefreshAt = android.os.SystemClock.uptimeMillis()
                    if (isAttachedToWindow) adapter.notifyDataSetChanged()
                }, (400L - elapsed).coerceAtLeast(50L))
            }
        }
    }

    fun setUpdateStatus(status: Int, available: String) {
        updateStatusCode = status
        updateStatusText = available
        if (status != com.ef50.ko.SlotUpdater.DOWNLOADING) {
            updateProgressPct = -1
            if (scanBadge.text.startsWith("Updating")) {
                scanBadge.visibility = View.GONE
                updateStatusTrayVisibility()
            }
        }
        settingsOverlay?.setUpdateStatus(status, available)
        if (status == com.ef50.ko.SlotUpdater.DOWNLOADING) {
            settingsOverlay?.setUpdateProgress(updateProgressPct)
        }
    }

    fun setUpdateProgress(percent: Int) {
        updateProgressPct = percent
        settingsOverlay?.setUpdateProgress(percent)
        if (updateStatusCode == com.ef50.ko.SlotUpdater.DOWNLOADING) {
            scanBadge.visibility = View.VISIBLE
            scanBadge.text = if (percent in 0..100) "Updating $percent%" else "Updating…"
            updateStatusTrayVisibility()
        }
    }

    fun returnHome() {
        keyMapperOverlay?.let { ConsoleAnim.cancel(it); removeView(it) }
        keyMapperOverlay = null
        settingsOverlay?.let { ConsoleAnim.cancel(it); removeView(it) }
        settingsOverlay = null
        actionSheet?.let { ConsoleAnim.cancel(it); removeView(it) }
        actionSheet = null
        if (searchVisible) {
            searchInput.setText("")
            toggleSearch(false)
        } else {
            hideKeyboard()
        }
        rebuildLegend()
        requestFocus()
    }

    private fun dismissOverlaySmooth(view: View) {
        ConsoleAnim.animateView(
            view = view,
            durationMs = 140L,
            toAlpha = 0f,
            toTy = dp(context, 14).toFloat(),
            toScale = 0.975f,
        ) {
            removeView(view)
        }
    }

    fun clearArtCache() {
        artCache.clear()
        adapter.notifyDataSetChanged()
        if (shownItems.isNotEmpty()) ensureSelectedVisible()
    }

    fun shutdown() {
        stripIndicatorAnim?.cancel()
        stripIndicatorAnim = null
        stripScrollAnim?.cancel()
        stripScrollAnim = null
        artCache.shutdown()
    }

    private fun visibleAndroidApps(): List<DisplayItem> {
        val hidden = ConsoleStore.hiddenApps(context)
        return if (hidden.isEmpty()) androidApps else androidApps.filter { it.id !in hidden }
    }

    private fun rebuildSections() {
        val currentKey = sections.getOrNull(activeSection)
        val present = allRoms.map { it.platform }.toSet()
        val visApps = visibleAndroidApps()
        val hasAnyFav = favorites.isNotEmpty() && (
            allRoms.any { it.platform.lowercase(Locale.ROOT) !in hiddenSystems && ConsoleStore.isFavorite(favorites, it.uri) } ||
                visApps.any { ConsoleStore.isFavorite(favorites, it.id) }
            )
        val list = ArrayList<String>()
        if (ConsoleStore.showRecentsTab(context) && recents.isNotEmpty()) list.add(ConsoleTheme.SECTION_RECENTS)
        if (hasAnyFav) list.add(ConsoleTheme.SECTION_FAVORITES)
        for (colName in collections.keys) {
            list.add(ConsoleTheme.SECTION_COLLECTION_PREFIX + colName)
        }
        if (ConsoleStore.showAllTab(context)) list.add(ConsoleTheme.SECTION_ALL)
        val savedOrder = ConsoleStore.platformOrder(context)
        val rank = savedOrder.withIndex().associate { (i, k) -> k to i }
        val orderedPlatforms = Systems.PLATFORMS.withIndex().sortedWith(
            compareBy<IndexedValue<String>> { rank[it.value.lowercase(Locale.ROOT)] ?: (savedOrder.size + it.index) }
        ).map { it.value }
        for (p in orderedPlatforms) {
            if (p in present && p.lowercase(Locale.ROOT) !in hiddenSystems) list.add(p)
        }
        if (visApps.isNotEmpty()) list.add(ConsoleTheme.SECTION_APPS)
        if (list.isEmpty()) list.add(ConsoleTheme.SECTION_ALL)
        sections = list
        activeSection = currentKey?.let { list.indexOf(it) }?.takeIf { it >= 0 } ?: 0
        rebuildStrip()
        updateQuickActionButtons()
    }

    private fun rebuildStrip() {
        val curTheme = ConsoleTheme.currentTheme
        val curAccent = ConsoleTheme.currentAccentPreset
        val curScale = ConsoleTheme.uiScale
        val curLang = AppStrings.activeLanguage()
        val sameLayout = sections == lastStripSections &&
            stripPills.size == sections.size &&
            lastStripTheme == curTheme &&
            lastStripAccent == curAccent &&
            lastStripScale == curScale &&
            lastStripLang == curLang
        if (sameLayout) {
            updateStripSelection(animate = false)
            return
        }
        lastStripSections = sections.toList()
        lastStripTheme = curTheme
        lastStripAccent = curAccent
        lastStripScale = curScale
        lastStripLang = curLang
        stripIndicator.background = ConsoleTheme.pillBg(context, ConsoleTheme.focusRing, ConsoleTheme.focusRing, 1f)
        stripRow.removeAllViews()
        stripPills.clear()
        sections.forEachIndexed { idx, key ->
            val selected = idx == activeSection
            val pill = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = if (selected) null else ConsoleTheme.pillInactiveBg(context)
                setPadding(dp(context, 12), dp(context, 6), dp(context, 13), dp(context, 6))
                setOnClickListener {
                    switchSection(idx)
                    haptic()
                }
            }
            val contentColor = if (selected) ConsoleTheme.bg else ConsoleTheme.inkSecondary
            pill.addView(ConsoleTheme.iconView(context, ConsoleTheme.platformIcon(key), 14, contentColor))
            pill.addView(TextView(context).apply {
                text = ConsoleTheme.platformShortName(key)
                styleLabel(11.5f, contentColor)
                setPadding(dp(context, 6), 0, 0, 0)
            })
            stripPills.add(pill)
            stripRow.addView(pill, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(context, 6) })
        }
        updateStripSelection(animate = false)
    }

    private fun updateStripSelection(animate: Boolean) {
        stripPills.forEachIndexed { idx, pill ->
            val selected = idx == activeSection
            pill.background = if (selected) null else ConsoleTheme.pillInactiveBg(context)
            val contentColor = if (selected) ConsoleTheme.bg else ConsoleTheme.inkSecondary
            (pill.getChildAt(0) as? ImageView)?.imageTintList =
                android.content.res.ColorStateList.valueOf(contentColor)
            (pill.getChildAt(1) as? TextView)?.setTextColor(contentColor)
        }
        moveStripIndicator(activeSection, animate)
        stripScrollAnim?.cancel()
        stripScrollAnim = null
        stripPills.getOrNull(activeSection)?.let { pill ->
            pill.post {
                val targetX = (pill.left - (stripScroll.width - pill.width) / 2).coerceAtLeast(0)
                if (animate) {
                    val startScrollX = stripScroll.scrollX
                    stripScrollAnim = ConsoleAnim.run(
                        durationMs = 220L,
                        onUpdate = { f ->
                            stripScroll.scrollTo((startScrollX + (targetX - startScrollX) * f).toInt(), 0)
                        },
                    )
                } else {
                    stripScroll.scrollTo(targetX, 0)
                }
            }
        }
    }

    private fun moveStripIndicator(index: Int, animate: Boolean) {
        val pill = stripPills.getOrNull(index) ?: run {
            stripIndicator.visibility = View.INVISIBLE
            return
        }
        stripIndicatorAnim?.cancel()
        stripIndicatorAnim = null
        if (pill.width <= 0 || pill.height <= 0) {
            pill.post {
                if (activeSection == index && pill.width > 0 && pill.height > 0) {
                    moveStripIndicator(index, animate = false)
                }
            }
            return
        }
        val targetX = pill.left.toFloat()
        val targetY = pill.top.toFloat()
        val targetW = pill.width
        val targetH = pill.height
        if (!animate || stripIndicator.visibility != View.VISIBLE) {
            val lp = (stripIndicator.layoutParams as? FrameLayout.LayoutParams)
                ?: FrameLayout.LayoutParams(targetW, targetH)
            lp.width = targetW
            lp.height = targetH
            stripIndicator.layoutParams = lp
            stripIndicator.translationX = targetX
            stripIndicator.translationY = targetY
            stripIndicator.visibility = View.VISIBLE
            return
        }
        val startX = stripIndicator.translationX
        val startW = stripIndicator.width.takeIf { it > 0 } ?: targetW
        val lp = (stripIndicator.layoutParams as? FrameLayout.LayoutParams)
            ?: FrameLayout.LayoutParams(startW, targetH)
        lp.height = targetH
        stripIndicator.translationY = targetY
        stripIndicator.layoutParams = lp
        stripIndicator.visibility = View.VISIBLE
        stripIndicatorAnim = ConsoleAnim.run(
            durationMs = 240L,
            interpolator = ConsoleTheme.easeOutBack,
            onUpdate = { f ->
                stripIndicator.translationX = startX + (targetX - startX) * f
                val wRatio = ConsoleTheme.easeOut.getInterpolation(f.coerceIn(0f, 1f))
                val w = (startW + (targetW - startW) * wRatio).toInt().coerceAtLeast(1)
                val curLp = stripIndicator.layoutParams as? FrameLayout.LayoutParams
                if (curLp != null && curLp.width != w) {
                    curLp.width = w
                    stripIndicator.layoutParams = curLp
                    stripIndicator.requestLayout()
                }
            },
        )
    }

    private fun animateSectionTransition(dir: Int) {
        ConsoleAnim.animateView(
            view = sectionTitle,
            durationMs = 180L,
            fromAlpha = 0.35f,
            toAlpha = 1f,
            fromTx = (dir * dp(context, 16)).toFloat(),
            toTx = 0f,
        )
        ConsoleAnim.animateView(
            view = countPill,
            durationMs = 180L,
            fromAlpha = 0.35f,
            toAlpha = 1f,
            fromTx = (dir * dp(context, 12)).toFloat(),
            toTx = 0f,
        )
        val content = if (grid.visibility == View.VISIBLE) grid else emptyBox
        ConsoleAnim.animateView(
            view = content,
            durationMs = 220L,
            fromAlpha = 0.25f,
            toAlpha = 1f,
            fromTx = (dir * dp(context, 40)).toFloat(),
            toTx = 0f,
            fromScale = 0.985f,
            toScale = 1f,
        )
    }

    private fun applyFilter() {
        val sec = sections.getOrNull(activeSection) ?: ConsoleTheme.SECTION_ALL
        sectionTitle.text = ConsoleTheme.platformDisplayName(sec)
        val visApps = visibleAndroidApps()
        val base: List<DisplayItem> = when {
            sec == ConsoleTheme.SECTION_APPS -> visApps
            sec == ConsoleTheme.SECTION_RECENTS -> {
                val out = ArrayList<DisplayItem>()
                for (r in recents) {
                    val found = romsByUri[r] ?: romsByGameKey[r]
                        ?: allRoms.firstOrNull {
                            it.filename.isNotEmpty() && r.endsWith(it.filename, ignoreCase = true)
                        }
                    if (found != null && found.platform.lowercase(Locale.ROOT) !in hiddenSystems) {
                        out.add(toItem(found))
                    }
                }
                out
            }
            sec == ConsoleTheme.SECTION_FAVORITES -> allRoms
                .filter { it.platform.lowercase(Locale.ROOT) !in hiddenSystems && ConsoleStore.isFavorite(favorites, it.uri) }
                .map { toItem(it) } + visApps.filter { ConsoleStore.isFavorite(favorites, it.id) }
            sec.startsWith(ConsoleTheme.SECTION_COLLECTION_PREFIX) -> {
                val colName = sec.removePrefix(ConsoleTheme.SECTION_COLLECTION_PREFIX)
                val items = collections[colName].orEmpty()
                allRoms.filter {
                    it.platform.lowercase(Locale.ROOT) !in hiddenSystems && CollectionsStore.contains(items, it.uri)
                }.map { toItem(it) }
            }
            sec == ConsoleTheme.SECTION_ALL -> allRoms
                .filter { it.platform.lowercase(Locale.ROOT) !in hiddenSystems }
                .map { toItem(it) }
            else -> allRoms.filter { it.platform == sec }.map { toItem(it) }
        }
        val sortedBase = if (sec == ConsoleTheme.SECTION_RECENTS || sec == ConsoleTheme.SECTION_APPS) base else {
            when (ConsoleStore.sortOrder(context)) {
                SortOrder.TITLE_ASC -> base.sortedBy { it.title.lowercase(Locale.ROOT) }
                SortOrder.TITLE_DESC -> base.sortedByDescending { it.title.lowercase(Locale.ROOT) }
                SortOrder.RECENTLY_PLAYED -> base.sortedWith(
                    compareByDescending<DisplayItem> { PlaytimeStore.get(playtime, it.id)?.lastPlayedMs ?: 0L }
                        .thenBy { it.title.lowercase(Locale.ROOT) }
                )
                SortOrder.MOST_PLAYED -> base.sortedWith(
                    compareByDescending<DisplayItem> { PlaytimeStore.get(playtime, it.id)?.seconds ?: 0L }
                        .thenBy { it.title.lowercase(Locale.ROOT) }
                )
            }
        }
        val q = searchQuery.lowercase(Locale.ROOT)
        val searchPool: List<DisplayItem> = if (q.isEmpty()) {
            sortedBase
        } else {
            when (searchScope) {
                SearchScope.CURRENT -> sortedBase
                SearchScope.ALL -> allRoms
                    .filter { it.platform.lowercase(Locale.ROOT) !in hiddenSystems }
                    .map { toItem(it) } + visApps
                SearchScope.FAVORITES -> allRoms
                    .filter { it.platform.lowercase(Locale.ROOT) !in hiddenSystems && ConsoleStore.isFavorite(favorites, it.uri) }
                    .map { toItem(it) } + visApps.filter { ConsoleStore.isFavorite(favorites, it.id) }
            }
        }
        shownItems = if (q.isEmpty()) sortedBase else searchPool.filter { item ->
            item.title.lowercase(Locale.ROOT).contains(q) ||
                item.rom?.displayTitle?.lowercase(Locale.ROOT)?.contains(q) == true ||
                item.rom?.filename?.lowercase(Locale.ROOT)?.contains(q) == true
        }
        countPill.text = shownItems.size.toString()
        selectedPos = selectedPos.coerceIn(0, (shownItems.size - 1).coerceAtLeast(0))

        if (shownItems.isEmpty()) {
            grid.visibility = View.GONE
            emptyBox.visibility = View.VISIBLE
            if (allRoms.isEmpty() && sec != ConsoleTheme.SECTION_APPS) {
                if (awaitingInitialLibrary) {
                    emptyTitle.text = "Loading library…"
                    emptySubtitle.text = "Reading your games…"
                    emptyBtn.visibility = View.GONE
                } else {
                    emptyTitle.text = "No ROM folder selected"
                    emptySubtitle.text = "Choose your games folder to get started."
                    emptyBtn.text = "Press ${ConsoleTheme.confirmGlyphName(context)} to Choose ROM Folder"
                    emptyBtn.visibility = View.VISIBLE
                }
            } else {
                emptyTitle.text = if (q.isNotEmpty()) "No matches for \"$searchQuery\"" else "Nothing here yet"
                emptySubtitle.text = if (q.isNotEmpty()) "Try clearing your search filter." else "Press L1 / R1 to switch platforms."
                emptyBtn.visibility = View.GONE
            }
        } else {
            emptyBox.visibility = View.GONE
            grid.visibility = View.VISIBLE
        }
        adapter.notifyDataSetChanged()
        if (shownItems.isNotEmpty()) ensureSelectedVisible()
    }

    private fun toItem(entry: RomLibrary.IndexEntry): DisplayItem {
        val raw = entry.displayTitle.ifBlank { entry.title }.ifBlank { entry.filename }
        val clean = if (ConsoleStore.isCleanTitles(context)) TitleCleaner.clean(raw) else raw
        return DisplayItem(
            id = entry.uri,
            title = clean,
            platform = entry.platform,
            isApp = false,
            rom = entry,
        )
    }

    private fun updateBattery(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        if (level >= 0) {
            val pct = (level * 100) / scale
            lastBattPct = pct
            lastBattCharging = charging
            battIcon.update(pct, charging)
            battText.text = "$pct%"
            val color = when {
                charging -> ConsoleTheme.success
                pct <= 15 -> ConsoleTheme.danger
                pct <= 30 -> ConsoleTheme.warning
                else -> ConsoleTheme.inkSecondary
            }
            battText.setTextColor(color)
        }
    }

    private fun updateClockAndWifi() {
        val want24h = ConsoleStore.isClock24h(context)
        if (want24h != lastClock24h) {
            lastClock24h = want24h
            clockFmt = SimpleDateFormat(if (want24h) "HH:mm" else "h:mm a", Locale.getDefault())
        }
        clockText.text = clockFmt.format(Date())
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val wifiConnected = cm?.activeNetwork?.let { net ->
            cm.getNetworkCapabilities(net)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        } == true
        wifiIcon.imageTintList = android.content.res.ColorStateList.valueOf(
            if (wifiConnected) ConsoleTheme.inkSecondary else ConsoleTheme.inkMuted
        )
        wifiIcon.alpha = if (wifiConnected) 1f else 0.35f

        val btOn = runCatching {
            (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter?.isEnabled == true
        }.getOrDefault(false)
        btIcon.imageTintList = android.content.res.ColorStateList.valueOf(
            if (btOn) ConsoleTheme.accent else ConsoleTheme.inkMuted
        )
        btIcon.alpha = if (btOn) 1f else 0.35f
    }

    private fun haptic() {
        ConsoleTheme.hapticTick(this)
    }

    private fun toggleSearch(force: Boolean? = null) {
        val next = force ?: !searchVisible
        searchVisible = next
        if (next) {
            searchBar.visibility = View.VISIBLE
            searchScopePill.text = searchScope.label
            rebuildSearchHistoryChips()
            ConsoleAnim.animateView(
                view = searchBar,
                durationMs = 150L,
                fromAlpha = 0f,
                toAlpha = 1f,
                fromTy = -dp(context, 8).toFloat(),
                toTy = 0f,
            )
            searchInput.isFocusable = true
            searchInput.isFocusableInTouchMode = true
            searchInput.requestFocus()
            searchInput.post {
                if (searchVisible && searchInput.hasFocus()) {
                    windowInsetsController?.show(WindowInsets.Type.ime())
                    (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                        ?.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT)
                }
            }
        } else {
            hideKeyboard()
            searchHistoryScroll.visibility = View.GONE
            ConsoleAnim.animateView(
                view = searchBar,
                durationMs = 110L,
                toAlpha = 0f,
                toTy = -dp(context, 6).toFloat(),
            ) {
                if (!searchVisible) {
                    searchBar.visibility = View.GONE
                    searchBar.alpha = 1f
                    searchBar.translationY = 0f
                }
            }
        }
    }

    fun dismissKeyboard() {
        settingsOverlay?.dismissKeyboard()
        hideKeyboard()
    }

    private fun hideKeyboard() {
        searchInput.clearFocus()
        searchInput.isFocusable = false
        searchInput.isFocusableInTouchMode = false
        windowInsetsController?.hide(WindowInsets.Type.ime())
        (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
            ?.hideSoftInputFromWindow(searchInput.windowToken ?: windowToken, 0)
        requestFocus()
        postDelayed({ onRequestImmersive() }, 120L)
    }

    private fun switchSection(targetIndex: Int) {
        if (sections.isEmpty()) return
        val prev = activeSection
        val clamped = ((targetIndex % sections.size) + sections.size) % sections.size
        val dir = when {
            clamped == prev -> 0
            prev == sections.lastIndex && clamped == 0 -> 1
            prev == 0 && clamped == sections.lastIndex -> -1
            clamped > prev -> 1
            else -> -1
        }
        sections.getOrNull(activeSection)?.let { curKey ->
            lastPosBySection[curKey] = selectedPos
        }
        activeSection = clamped
        selectedPos = if (ConsoleStore.rememberPlatformFocus(context)) {
            sections.getOrNull(activeSection)?.let { lastPosBySection[it] } ?: 0
        } else 0
        updateStripSelection(animate = true)
        UiSoundEffects.playSwitch(context)
        applyFilter()
        if (dir != 0) animateSectionTransition(dir)
    }

    private fun letterBucket(title: String): Char {
        val first = title.firstOrNull()?.uppercaseChar() ?: return '#'
        return if (first.isLetter()) first else '#'
    }

    private fun jumpLetter(forward: Boolean) {
        if (shownItems.isEmpty()) return
        val groupStarts = ArrayList<Int>(28)
        for (i in shownItems.indices) {
            if (i == 0 || letterBucket(shownItems[i].title) != letterBucket(shownItems[i - 1].title)) {
                groupStarts.add(i)
            }
        }
        selectedPos = if (groupStarts.size <= 1) {
            if (forward) 0 else shownItems.lastIndex
        } else {
            val curGroup = groupStarts.indexOfLast { it <= selectedPos }.coerceAtLeast(0)
            val targetGroup = if (forward) {
                (curGroup + 1) % groupStarts.size
            } else {
                (curGroup - 1 + groupStarts.size) % groupStarts.size
            }
            groupStarts[targetGroup]
        }
        haptic()
        UiSoundEffects.playTick(context)
        adapter.notifyDataSetChanged()
        ensureSelectedVisible()
        shownItems.getOrNull(selectedPos)?.takeIf { !it.isApp }?.let { onFocusRom(it.id) }
        val ch = letterBucket(shownItems.getOrNull(selectedPos)?.title.orEmpty()).toString()
        letterHudChar.text = ch
        letterHudMeta.text = "${selectedPos + 1} / ${shownItems.size}"
        removeCallbacks(letterHudHide)
        letterHud.visibility = View.VISIBLE
        ConsoleAnim.animateView(
            view = letterHud,
            durationMs = 120L,
            fromAlpha = 0f,
            toAlpha = 1f,
            fromScale = 0.86f,
            toScale = 1f,
        )
        postDelayed(letterHudHide, 850L)
    }

    private fun launchSelected(fresh: Boolean) {
        hideKeyboard()
        val item = shownItems.getOrNull(selectedPos) ?: run {
            if (allRoms.isEmpty()) onPickRomFolder()
            return
        }
        haptic()
        UiSoundEffects.playConfirm(context)
        if (searchQuery.length >= 2) {
            ConsoleStore.addSearchHistory(context, searchQuery)
        }
        val childIdx = selectedPos - grid.firstVisiblePosition
        val cardView = if (childIdx in 0 until grid.childCount) grid.getChildAt(childIdx) else null
        if (cardView != null) {
            ConsoleAnim.animateView(cardView, 75L, toScale = 0.96f)
        }
        if (item.isApp) {
            item.packageName?.let { onLaunchApp(it) }
        } else {
            item.rom?.let { onLaunchRom(it, fresh) }
        }
    }

    private fun toggleSelectedFavorite() {
        val item = shownItems.getOrNull(selectedPos) ?: return
        val added = ConsoleStore.toggleFavorite(context.filesDir, item.id)
        favorites = ConsoleStore.loadFavorites(context.filesDir)
        haptic()
        rebuildSections()
        applyFilter()
        // Keep selection stable if not on Favorites tab
        if (added && sections.getOrNull(activeSection) == ConsoleTheme.SECTION_FAVORITES) {
            adapter.notifyDataSetChanged()
        }
        if (added) {
            grid.post {
                val childIdx = selectedPos - grid.firstVisiblePosition
                if (childIdx in 0 until grid.childCount) {
                    val holder = grid.getChildAt(childIdx)?.tag as? CardHolder
                    holder?.favStar?.let { star ->
                        if (star.visibility == View.VISIBLE) {
                            ConsoleAnim.animateView(
                                view = star,
                                durationMs = 180L,
                                interpolator = ConsoleTheme.easeOutBack,
                                fromScale = 0.55f,
                                toScale = 1f,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun openActionSheet() {
        hideKeyboard()
        val item = shownItems.getOrNull(selectedPos) ?: return
        if (actionSheet != null) return
        val ptEntry = if (item.isApp) null else PlaytimeStore.get(playtime, item.id)
        val ptMode = ConsoleStore.playtimeBadgeMode(context)
        val ptText = if (ptEntry != null && ptMode != PlaytimeBadgeMode.OFF) {
            val dur = PlaytimeStore.formatDuration(ptEntry.seconds)
            val ago = PlaytimeStore.formatLastPlayed(ptEntry.lastPlayedMs)
            listOf(dur, ago).filter { it.isNotEmpty() }.joinToString(" · ")
        } else ""
        val colCount = if (item.isApp) 0 else CollectionsStore.collectionsForGame(collections, item.id).size
        val raBadge = if (item.isApp) "" else {
            com.ef50.ko.RaGameSummary.lookup(context.filesDir, item.id)?.formatBadge().orEmpty()
        }
        val sheet = GameActionSheet(
            context = context,
            title = item.title,
            platform = item.platform,
            isFavorite = ConsoleStore.isFavorite(favorites, item.id),
            isRecent = !item.isApp && ConsoleStore.isRecent(recents, item.id),
            currentCore = ConsoleStore.selectedCoreFor(context.filesDir, item.id)
                ?: Systems.row(item.platform)?.cores?.firstOrNull(),
            kidSafe = ConsoleStore.isKidSafeMode(context),
            playtimeSubtitle = ptText,
            raSummary = raBadge,
            collectionCount = colCount,
            onPlay = { fresh -> launchSelected(fresh) },
            onToggleFavorite = {
                val added = ConsoleStore.toggleFavorite(context.filesDir, item.id)
                favorites = ConsoleStore.loadFavorites(context.filesDir)
                rebuildSections()
                applyFilter()
                added
            },
            onRemoveFromRecents = if (item.isApp) null else {
                {
                    if (ConsoleStore.removeRecent(context.filesDir, item.id)) {
                        recents = ConsoleStore.loadRecents(context.filesDir)
                        rebuildSections()
                        applyFilter()
                        com.ef50.ko.SlotToast.makeText(
                            context,
                            "Removed from Recents",
                            android.widget.Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
            onManageCollections = if (item.isApp) null else {
                {
                    onManageCollections(item.id, item.title) {
                        collections = CollectionsStore.loadAll(context.filesDir)
                        rebuildSections()
                        applyFilter()
                    }
                }
            },
            onPickCustomCover = if (item.isApp) null else {
                { onPickCustomCover(item.id) }
            },
            onResetCustomCover = if (item.isApp) null else {
                { onResetCustomCover(item.id) }
            },
            onSelectCore = if (item.isApp) null else { core -> onSelectCore(item.id, core) },
            onHide = {
                onConfirmHideGame(item.title) {
                    if (item.isApp) {
                        ConsoleStore.hideApp(context, item.id)
                        rebuildSections()
                        applyFilter()
                    } else {
                        onHideGame(item.id)
                        allRoms = allRoms.filterNot { it.uri == item.id }
                        romsByUri = allRoms.associateBy { it.uri }
                        applyFilter()
                    }
                }
            },
            onClose = {
                val cur = actionSheet
                actionSheet = null
                if (cur != null) dismissOverlaySmooth(cur)
            },
        )
        actionSheet = sheet
        sheet.setPadding(0, 0, 0, systemNavBottomInset)
        addView(sheet, LayoutParams(-1, -1))
    }

    fun toggleSettings() {
        val current = settingsOverlay
        if (current != null) {
            settingsOverlay = null
            dismissOverlaySmooth(current)
            rebuildLegend()
            adapter.notifyDataSetChanged()
        } else {
            openSettings()
        }
    }

    fun openSettings() {
        hideKeyboard()
        if (settingsOverlay != null) return
        val overlay = ConsoleSettingsOverlay(
            context = context,
            keyEngine = keyEngine,
            hiddenSystems = hiddenSystems,
            versionName = versionName,
            onPickRomFolder = onPickRomFolder,
            onPickBiosFolder = onPickBiosFolder,
            onRefreshLibrary = onRefreshLibrary,
            onRestoreHiddenGames = onRestoreHiddenGames,
            onManageHiddenApps = { onChanged ->
                onManageHiddenApps {
                    rebuildSections()
                    applyFilter()
                    onChanged()
                }
            },
            onRemoveDuplicateRoms = onRemoveDuplicateRoms,
            onPickSaveFolder = onPickSaveFolder,
            onPickStateFolder = onPickStateFolder,
            onTogglePlatform = { key, hideNow ->
                onTogglePlatform(key, hideNow)
                rebuildSections()
                applyFilter()
            },
            onOpenKeyMapper = { openKeyMapper() },
            onDisplayScaleChanged = { applyDisplayScale() },
            onThemeChanged = {
                applyTheme()
                onThemeChangedExternal()
            },
            onCoverStyleChanged = onCoverStyleChanged,
            onUiPrefsChanged = {
                cols = computeCols()
                grid.numColumns = cols
                searchInput.hint = AppStrings.t("search_games_hint")
                emptyTitle.text = AppStrings.t("no_games")
                emptyBtn.text = AppStrings.t("choose_rom_folder")
                rebuildLegend()
                applyStatusBarPrefs()
                updateClockAndWifi()
                rebuildSections()
                applyFilter()
                onEmulationPrefsChanged()
            },
            onClearArtCache = { clearArtCache() },
            onCheckUpdates = onCheckUpdates,
            onInstallUpdate = onInstallUpdate,
            onUpdateChannelChanged = onUpdateChannelChanged,
            onOpenChannelRelease = onOpenChannelRelease,
            onOpenRa = onOpenRa,
            onShowCredits = onShowCredits,
            onExportBackup = onExportBackup,
            onImportBackup = onImportBackup,
            onFetchCovers = onFetchCovers,
            onCheckCheats = onCheckCheats,
            onResetPlaytime = {
                onResetPlaytime()
                playtime = emptyMap()
                applyFilter()
            },
            onCreateCollection = {
                onCreateCollection {
                    collections = CollectionsStore.loadAll(context.filesDir)
                    rebuildSections()
                    applyFilter()
                }
            },
            onManageAllCollections = {
                onManageAllCollections {
                    collections = CollectionsStore.loadAll(context.filesDir)
                    rebuildSections()
                    applyFilter()
                }
            },
            onSurpriseMe = { triggerSurpriseMe() },
            onReorderPlatforms = {
                onReorderPlatforms {
                    rebuildSections()
                    applyFilter()
                }
            },
            onOpenPlatformDisplay = onOpenPlatformDisplay,
            onEmulationPrefsChanged = onEmulationPrefsChanged,
            onScreenTimersChanged = onScreenTimersChanged,
            onOrientationChanged = onOrientationChanged,
            onSleepTimerChanged = onSleepTimerChanged,
            activeSleepLabel = activeSleepLabel,
            onShowHardwareReport = onShowHardwareReport,
            onReportIssue = onReportIssue,
            onClose = {
                val cur = settingsOverlay
                settingsOverlay = null
                if (cur != null) dismissOverlaySmooth(cur)
                rebuildLegend()
                adapter.notifyDataSetChanged()
            },
        )
        overlay.setUpdateStatus(updateStatusCode, updateStatusText)
        if (artStatusText.isNotEmpty()) {
            overlay.setArtworkStatus(artStatusText)
        }
        if (updateStatusCode == com.ef50.ko.SlotUpdater.DOWNLOADING) {
            overlay.setUpdateProgress(updateProgressPct)
        }
        settingsOverlay = overlay
        overlay.setPadding(0, 0, 0, systemNavBottomInset)
        addView(overlay, LayoutParams(-1, -1))
        ConsoleAnim.animateView(
            view = overlay,
            durationMs = 200L,
            fromAlpha = 0f,
            toAlpha = 1f,
            fromTy = dp(context, 18).toFloat(),
            toTy = 0f,
            fromScale = 0.975f,
            toScale = 1f,
        )
    }

    fun openKeyMapper(initialScope: String = ConsoleKeyEngine.GLOBAL_SCOPE) {
        hideKeyboard()
        if (keyMapperOverlay != null) return
        val overlay = KeyMapperOverlay(
            context = context,
            keyEngine = keyEngine,
            initialScope = initialScope,
            onClose = {
                val cur = keyMapperOverlay
                keyMapperOverlay = null
                if (cur != null) dismissOverlaySmooth(cur)
            },
        )
        keyMapperOverlay = overlay
        overlay.setPadding(0, 0, 0, systemNavBottomInset)
        addView(overlay, LayoutParams(-1, -1))
        ConsoleAnim.animateView(
            view = overlay,
            durationMs = 200L,
            fromAlpha = 0f,
            toAlpha = 1f,
            fromTy = dp(context, 18).toFloat(),
            toTy = 0f,
            fromScale = 0.975f,
            toScale = 1f,
        )
    }

    /** Handle hardware/remapped directional and action inputs while browsing. */
    fun handleKeyCode(keyCode: Int): Boolean {
        if (keyMapperOverlay != null) return true // captured via keyEngine.captureListener
        settingsOverlay?.let { return it.handleKey(keyCode) }
        actionSheet?.let { return it.handleKey(keyCode) }

        if (isSearchFocused()) {
            if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_BUTTON_B ||
                keyCode == KeyEvent.KEYCODE_BUTTON_L2 || keyCode == KeyEvent.KEYCODE_BUTTON_SELECT
            ) {
                toggleSearch(false)
                return true
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN || keyCode == KeyEvent.KEYCODE_DPAD_UP ||
                keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_BUTTON_A
            ) {
                hideKeyboard()
                selectedPos = selectedPos.coerceIn(0, (shownItems.size - 1).coerceAtLeast(0))
                adapter.notifyDataSetChanged()
                ensureSelectedVisible()
                return true
            }
            if (keyCode == KeyEvent.KEYCODE_BUTTON_L1 || keyCode == KeyEvent.KEYCODE_BUTTON_R1) {
                if (searchVisible && searchQuery.isNotEmpty()) {
                    cycleSearchScope()
                    return true
                }
                hideKeyboard()
                if (sections.isNotEmpty()) {
                    val delta = if (keyCode == KeyEvent.KEYCODE_BUTTON_R1) 1 else -1
                    switchSection(activeSection + delta)
                    haptic()
                }
                return true
            }
            if (keyCode == KeyEvent.KEYCODE_BUTTON_START) {
                hideKeyboard()
                openSettings()
                return true
            }
            return false
        }

        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> moveSelection(-1, 0)
            KeyEvent.KEYCODE_DPAD_RIGHT -> moveSelection(1, 0)
            KeyEvent.KEYCODE_DPAD_UP -> moveSelection(0, -1)
            KeyEvent.KEYCODE_DPAD_DOWN -> moveSelection(0, 1)
            KeyEvent.KEYCODE_BUTTON_SELECT -> toggleSearch()
            else -> return false
        }
        return true
    }

    fun handleAction(action: ConsoleAction): Boolean {
        if (keyMapperOverlay != null) return true
        settingsOverlay?.let {
            val code = when (action) {
                ConsoleAction.CONFIRM -> KeyEvent.KEYCODE_BUTTON_A
                ConsoleAction.BACK -> KeyEvent.KEYCODE_BUTTON_B
                ConsoleAction.PREV_PLATFORM -> KeyEvent.KEYCODE_BUTTON_L1
                ConsoleAction.NEXT_PLATFORM -> KeyEvent.KEYCODE_BUTTON_R1
                ConsoleAction.SEARCH -> KeyEvent.KEYCODE_BUTTON_SELECT
                ConsoleAction.LETTER_JUMP_PREV -> KeyEvent.KEYCODE_BUTTON_L2
                ConsoleAction.MENU -> KeyEvent.KEYCODE_BUTTON_START
                else -> return false
            }
            return it.handleKey(code, alreadySwapped = true)
        }
        actionSheet?.let {
            val code = when (action) {
                ConsoleAction.CONFIRM -> KeyEvent.KEYCODE_BUTTON_A
                ConsoleAction.BACK, ConsoleAction.OPTIONS -> KeyEvent.KEYCODE_BUTTON_B
                else -> return false
            }
            return it.handleKey(code, alreadySwapped = true)
        }
        when (action) {
            ConsoleAction.CONFIRM -> launchSelected(fresh = false)
            ConsoleAction.BACK -> if (searchVisible) toggleSearch(false) else return false
            ConsoleAction.OPTIONS -> openActionSheet()
            ConsoleAction.FAVORITE -> toggleSelectedFavorite()
            ConsoleAction.PREV_PLATFORM -> if (sections.isNotEmpty()) {
                hideKeyboard()
                switchSection(activeSection - 1)
                haptic()
            }
            ConsoleAction.NEXT_PLATFORM -> if (sections.isNotEmpty()) {
                hideKeyboard()
                switchSection(activeSection + 1)
                haptic()
            }
            ConsoleAction.SEARCH -> toggleSearch()
            ConsoleAction.LETTER_JUMP_PREV -> jumpLetter(forward = false)
            ConsoleAction.LETTER_JUMP -> jumpLetter(forward = true)
            ConsoleAction.MENU -> openSettings()
            else -> return false
        }
        return true
    }

    private fun moveSelection(dx: Int, dy: Int) {
        if (shownItems.isEmpty()) return
        val raw = selectedPos + dx + dy * cols
        val next = when {
            dy > 0 && selectedPos + cols >= shownItems.size && selectedPos < shownItems.lastIndex ->
                shownItems.lastIndex
            else -> raw.coerceIn(0, shownItems.lastIndex)
        }
        if (next != selectedPos) {
            selectedPos = next
            haptic()
            UiSoundEffects.playTick(context)
            adapter.notifyDataSetChanged()
            ensureSelectedVisible()
            shownItems.getOrNull(selectedPos)?.takeIf { !it.isApp }?.let { onFocusRom(it.id) }
        }
    }

    private fun ensureSelectedVisible() {
        val target = selectedPos
        if (shownItems.isEmpty() || target < 0 || target >= shownItems.size) return
        grid.post {
            if (!isAttachedToWindow || shownItems.isEmpty() || grid.height <= 0) return@post
            val first = grid.firstVisiblePosition
            val last = grid.lastVisiblePosition
            val padTop = grid.paddingTop + dp(context, 10)
            val padBottom = grid.height - grid.paddingBottom - dp(context, 14)

            if (target < first || target > last) {
                grid.setSelection(target)
                grid.post {
                    val f2 = grid.firstVisiblePosition
                    val child2 = grid.getChildAt(target - f2) ?: return@post
                    when {
                        child2.bottom > padBottom ->
                            grid.smoothScrollBy(child2.bottom - padBottom, 110)
                        child2.top < padTop ->
                            grid.smoothScrollBy(child2.top - padTop, 110)
                    }
                }
                return@post
            }
            val child = grid.getChildAt(target - first) ?: return@post
            when {
                child.bottom > padBottom ->
                    grid.smoothScrollBy(child.bottom - padBottom, 110)
                child.top < padTop ->
                    grid.smoothScrollBy(child.top - padTop, 110)
            }
        }
    }

    private fun platformStageHeightPx(sectionKey: String): Int {
        val portraitH = sdp(context, 126)
        if (searchQuery.isNotEmpty() ||
            sectionKey == ConsoleTheme.SECTION_ALL ||
            sectionKey == ConsoleTheme.SECTION_RECENTS ||
            sectionKey == ConsoleTheme.SECTION_FAVORITES ||
            sectionKey.startsWith(ConsoleTheme.SECTION_COLLECTION_PREFIX)
        ) {
            return portraitH
        }
        val style = ConsoleStore.coverArtStyle(context)
        val ratio: Float = if (sectionKey == ConsoleTheme.SECTION_APPS) {
            0.85f
        } else if (style == CoverArtStyle.CARTRIDGE_LABELS) {
            when (sectionKey.lowercase(Locale.ROOT)) {
                "gba", "snes", "ws" -> 0.56f
                "gb", "gbc", "md", "gg", "ngp", "lynx", "pokemini" -> 0.95f
                else -> 1.38f // nes, sms, pce, neogeo, pico8
            }
        } else {
            // BOX_COVERS: anchored so NES, GG, MD stay pixel-identical to portraitH (sdp(126))
            when (sectionKey.lowercase(Locale.ROOT)) {
                "snes" -> 0.72f
                "arcade", "atari2600", "sega32x" -> 1.38f
                "gb", "gbc", "gba", "pce", "ngp", "pokemini" -> 1.00f
                "pico8" -> 1.28f
                else -> 1.38f // nes, gg, md, sms, lynx, ws, neogeo
            }
        }
        val gridW = when {
            grid.width > 0 -> grid.width
            width > 0 -> (width - dp(context, 36)).coerceAtLeast(dp(context, 320))
            else -> (resources.displayMetrics.widthPixels - dp(context, 36)).coerceAtLeast(dp(context, 320))
        }
        val colCount = cols.coerceAtLeast(1)
        val hSpacing = dp(context, 12) * (colCount - 1)
        val gridPad = dp(context, 16)
        val cardW = ((gridW - gridPad - hSpacing) / colCount).coerceAtLeast(dp(context, 80))
        val stagePad = dp(context, 14) // CoverStageView 7dp inner padding × 2
        val availW = (cardW - dp(context, 16) - stagePad).coerceAtLeast(dp(context, 48))
        val minH = sdp(context, 64)
        return (availW * ratio + stagePad).toInt().coerceIn(minH, portraitH)
    }

    private inner class GridAdapter : BaseAdapter() {
        override fun getCount(): Int = shownItems.size
        override fun getItem(position: Int): DisplayItem = shownItems[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val holder: CardHolder
            val card: LinearLayout
            if (convertView == null) {
                card = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(context, 8), dp(context, 8), dp(context, 8), dp(context, 9))
                    outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
                    clipToOutline = false
                }
                val thumbFrame = FrameLayout(context)
                val art = CoverStageView(context)
                thumbFrame.addView(art, LayoutParams(-1, -1))
                val favStar = ConsoleTheme.iconView(context, R.drawable.ic_ui_star, 14, ConsoleTheme.warning).apply {
                    background = ConsoleTheme.pillBg(context, 0xA80E1014.toInt())
                    setPadding(dp(context, 4), dp(context, 4), dp(context, 4), dp(context, 4))
                }
                thumbFrame.addView(favStar, LayoutParams(dp(context, 22), dp(context, 22), Gravity.TOP or Gravity.END).apply {
                    topMargin = dp(context, 6)
                    rightMargin = dp(context, 6)
                })
                val ptBadge = TextView(context).apply {
                    visibility = View.GONE
                    styleLabel(9.5f, Color.WHITE, tabular = true)
                    background = ConsoleTheme.pillBg(context, 0xB80E1014.toInt())
                    setPadding(dp(context, 6), dp(context, 2), dp(context, 6), dp(context, 2))
                }
                thumbFrame.addView(ptBadge, LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).apply {
                    bottomMargin = dp(context, 6)
                    leftMargin = dp(context, 6)
                })
                card.addView(thumbFrame, LinearLayout.LayoutParams(-1, sdp(context, 126)))

                val title = TextView(context).apply {
                    styleBody(12.5f, ConsoleTheme.ink, bold = true)
                    maxLines = 2
                    minLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(dp(context, 2), dp(context, 7), dp(context, 2), 0)
                }
                card.addView(title)

                val tag = TextView(context).apply {
                    styleLabel(10f, ConsoleTheme.inkMuted)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(dp(context, 2), dp(context, 2), dp(context, 2), 0)
                }
                card.addView(tag)

                holder = CardHolder(thumbFrame, art, favStar, ptBadge, title, tag)
                card.tag = holder
            } else {
                card = convertView as LinearLayout
                holder = card.tag as CardHolder
            }

            val item = shownItems.getOrNull(position) ?: return card
            val currentSection = sections.getOrNull(activeSection) ?: ConsoleTheme.SECTION_ALL
            val stageH = platformStageHeightPx(currentSection)
            val focused = position == selectedPos && !hasModalOpen()
            val curTheme = ConsoleTheme.currentTheme
            val curAccent = ConsoleTheme.currentAccentPreset
            val curScale = ConsoleTheme.uiScale
            val themeChanged = holder.lastTheme != curTheme || holder.lastAccent != curAccent || holder.lastScale != curScale
            if (themeChanged) {
                holder.art.refreshTheme()
                holder.title.styleBody(12.5f, ConsoleTheme.ink, bold = true)
                holder.tag.styleLabel(10f, ConsoleTheme.inkMuted)
                holder.lastTheme = curTheme
                holder.lastAccent = curAccent
                holder.lastScale = curScale
                holder.lastStageHeightPx = -1
                holder.lastFocused = null
            }
            if (holder.lastStageHeightPx != stageH) {
                (holder.thumbFrame.layoutParams as? LinearLayout.LayoutParams)?.let { lp ->
                    lp.height = stageH
                    holder.thumbFrame.layoutParams = lp
                }
                holder.lastStageHeightPx = stageH
            }
            val focusChanged = holder.lastFocused != focused
            val initialBind = holder.lastFocused == null
            if (focusChanged || themeChanged) {
                card.background = ConsoleTheme.cardBg(context, focused, 12f)
                val sh = ConsoleTheme.cardShadowColor(focused)
                card.outlineSpotShadowColor = sh
                card.outlineAmbientShadowColor = sh
                holder.lastFocused = focused
            }
            val targetScale = if (focused) 1.038f else 1f
            val targetLift = if (focused) -dp(context, 4).toFloat() else 0f
            val targetElev = ConsoleTheme.dpF(context, if (focused) 10f else 2.5f)
            if (initialBind) {
                ConsoleAnim.cancel(card)
                card.scaleX = targetScale
                card.scaleY = targetScale
                card.translationY = targetLift
                card.elevation = targetElev
            } else if (focusChanged) {
                ConsoleAnim.animateView(
                    view = card,
                    durationMs = 155L,
                    interpolator = if (focused) ConsoleTheme.easeOutBack else ConsoleTheme.easeOut,
                    toScale = targetScale,
                    toTy = targetLift,
                    toElevation = targetElev,
                )
            }
            val showTitles = ConsoleStore.showCardTitles(context)
            val showPlatformTag = showTitles && (
                (searchQuery.isNotEmpty() && searchScope != SearchScope.CURRENT) ||
                    currentSection == ConsoleTheme.SECTION_ALL ||
                    currentSection == ConsoleTheme.SECTION_RECENTS ||
                    currentSection == ConsoleTheme.SECTION_FAVORITES ||
                    currentSection.startsWith(ConsoleTheme.SECTION_COLLECTION_PREFIX)
                )
            holder.title.visibility = if (showTitles) View.VISIBLE else View.GONE
            holder.tag.visibility = if (showPlatformTag) View.VISIBLE else View.GONE
            holder.title.text = item.title
            holder.title.setTextColor(if (focused) ConsoleTheme.ink else ConsoleTheme.cardTitleUnfocused)
            val accent = ConsoleTheme.platformAccent(item.platform)
            holder.tag.text = ConsoleTheme.platformShortName(item.platform)
            holder.tag.setTextColor(if (focused) accent else ConsoleTheme.inkMuted)
            holder.favStar.visibility = if (ConsoleStore.isFavorite(favorites, item.id)) View.VISIBLE else View.GONE
            val showPtCard = !item.isApp && ConsoleStore.playtimeBadgeMode(context) == PlaytimeBadgeMode.CARDS_AND_SHEET
            val durText = if (showPtCard) PlaytimeStore.get(playtime, item.id)?.let { PlaytimeStore.formatDuration(it.seconds) }.orEmpty() else ""
            if (durText.isNotEmpty()) {
                holder.ptBadge.text = durText
                holder.ptBadge.visibility = View.VISIBLE
            } else {
                holder.ptBadge.visibility = View.GONE
            }
            artCache.bind(holder.art, item.id, item.platform, accent)
            return card
        }
    }

    private class CardHolder(
        val thumbFrame: FrameLayout,
        val art: CoverStageView,
        val favStar: ImageView,
        val ptBadge: TextView,
        val title: TextView,
        val tag: TextView,
        var lastFocused: Boolean? = null,
        var lastTheme: ThemeMode? = null,
        var lastAccent: AccentPreset? = null,
        var lastScale: Float = -1f,
        var lastStageHeightPx: Int = -1,
    )
}
