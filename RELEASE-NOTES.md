## ko. v1.5.2 (Stable, `com.ef50.ko`)

Fixes every issue caught in community feedback from Reddit!

### What's Fixed in v1.5.2
- **START-only Exit Bug After `SELECT + START`:** Cleared stuck `select_physical`, `screen_hotkey_held`, `combo_releases`, and `buttons` state on exit and launch (`on_exit_game` + `nativeResetInput()`) so subsequent game sessions never quit from pressing `START` alone.
- **Apps Favorites & Hide Support:** Pressing `Y` or using the Action Sheet on an Android app now adds/removes it from Favorites, shows the star badge on its card, and lists it in the Favorites tab (and Favorites search scope). Added **Hide from View** for apps plus a **Hidden Apps** manager in **Settings -> Advanced**.
- **Console UI Sounds Fix:** Switched `UiSoundEffects` from muted system touch-sound stream (`USAGE_ASSISTANCE_SONIFICATION`) to Media/Game stream (`USAGE_GAME`), queued the first sound until `SoundPool` finishes decoding, raised tone volumes, and added click/tick sounds across Settings, Game Action Sheet, and Pause Menu.
- **Home Screen Bottom Bar Legend:** Updated the platform switch hint to show both **`[L1][R1] Platform`**.
- **Remappable Fast Forward & Rewind Hotkeys:** Added **Fast Forward (In-Game)** (default `R2`) and **Rewind (In-Game)** (default `L2`) to the **Shortcuts** tab in the Key Mapper (`Settings -> Controls & Keys` or Pause Menu -> Controls), with full live key and analog trigger routing.

---

## ko. v1.5.1 (Stable, `com.ef50.ko`)

Fixes upside-down launch on reverse-landscape phones and telescopic USB-C controllers, and adds a manual **Screen Orientation** selector.

### What's Fixed in v1.5.1
- **Auto Landscape by Default (`sensorLandscape`):** Switched `MainActivity` and `SlotHomeActivity` from fixed `landscape` to `sensorLandscape`, so devices mounted in reverse landscape (including many Snapdragon 8 Gen 2 phones and handheld grips) open right-side up automatically.
- **Screen Orientation Setting (`Settings -> Display & UI`):** Choose between **Auto Landscape** (default), **Landscape** (90 deg lock), **Reverse Landscape** (270 deg lock), or **Follow System** (including portrait).
- **Smooth Rotation:** Added `onConfigurationChanged` handling (`orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden`) so rotating never restarts the app or interrupts an active game.

---

## ko. v1.5.0 (Stable, `com.ef50.ko`)

A major Stable milestone bringing 3 new classic platforms (18 total), Mono and Terminal themes, 10 UI languages, live Pause Menu shader/frame/size preview, full on-demand cheat downloads, idle screen dim/off timers, and smooth scrolling across all menus.

### What's New in v1.5.0

- **3 New Built-In Platforms (18 Total):**
  - **Arcade (FinalBurn Neo):** Full-height default scaling, procedural arcade bezel, box art lookup, FBNeo `.ini` cheats, and automatic unlisting for incompatible/missing romsets.
  - **Atari 2600 (Stella 2014):** Built-in core, procedural woodgrain frame, shaders, box art, and on-demand cheat downloads.
  - **Sega 32X (PicoDrive):** Built-in core, procedural Sega 32X frame, shaders, box art, and on-demand cheat downloads.
- **2 New Themes & 10 UI Languages:**
  - Added **Mono** and **Terminal** themes alongside Dark, AMOLED Black, Light, Retro, and Playful.
  - Added 10 UI languages (follows system language by default, falls back to English when unavailable).
- **Upgraded In-Game Pause Menu:**
  - Live single-frame **Filter (Shader)**, **Frame (Bezel)**, and **Screen Size** preview behind the translucent Pause Menu while keeping 0 FPS idle rendering.
  - `(Default)` pill markers and `Default: <name>` subtitle hints aligned with Rust's fresh-install defaults (including `LCD3x` for handhelds and `GBA Classic` for GBA).
  - Live green `<N> ON` badge beside **Cheats** using zero-I/O in-memory tracking (`nativeActiveCheatCount()`), with no full-ROM re-read on pause.
  - Save States **Slots 1-4** with thumbnails, **Restart Game (Fresh Boot)**, and in-game **Cheats** toggle/refresh/clear.
  - Global **Turn All Filters Off**, **Turn All Frames Off**, and **Reset All Display Defaults** in Platform Display.
- **On-Demand Cheat Downloader:**
  - Switched directory indexing to GitHub's Git Trees API, removing the 1,000-file truncation affecting large SNES, NES, and Mega Drive libraries.
  - Added Atari 2600 cheat discovery alongside Sega 32X, consoles/handhelds, and FBNeo Arcade/Neo Geo.
- **Menu Scrolling, Navigation & Layout Polish:**
  - Fixed **Platform Display** and long modal dialogs (`SlotModalDialog`) so rows scroll cleanly inside the card without clipping or hiding the bottom button legend; preserved single-tap touch clicks alongside explicit D-pad focus tracking.
  - Auto-scrolled the Settings left category rail, reset the right pane scroll on category switch, and clamped the choice picker and Game Action Sheet heights cleanly.
  - Added **L2 / R2** A-Z jumping and **SELECT** Quick Search on the home screen.
  - Moved `Scanning` / `Covers` pills to an unclipped bottom-right status tray and fixed bottom navigation bar inset sizing.
- **Power & Channel Switching:**
  - Added **Screen Dim** (1 minute default, skipped during active unpaused gameplay so cutscenes and RPG dialogue stay bright) and **Screen Off** (10 minute default) timers with off options.
  - Seamless **Stable <-> Beta** channel switching in Settings with `per_page=100` GitHub release discovery.

> **Arcade (FBNeo) Tip:** Use FBNeo v1.0.0.3 Non-Merged romsets with MAME shortnames (for example `sf2.zip`) plus any required BIOS zips (`neogeo.zip`, `qsound_hle.zip`, `pgm.zip`), then run Refresh Library.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **Libretro Database**, **FinalBurn Neo**, **FBNeo-cheats**, **Stella 2014**, **PicoDrive**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.
