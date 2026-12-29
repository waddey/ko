## ko. v1.5.0-beta.6 (Beta, `com.ef50.ko`)

> **Beta Notice:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use the **Stable** channel (`v1.4.0`) for reliable daily play.

Improves home-screen browsing ergonomics, Arcade default display scaling, Android 14 immersive bar handling, and adds configurable screen dim/off timers.

### What's New
- **Backward & Forward Letter Jump (`L2` / `R2`) + Search (`SELECT`):**
  - **L2** skips backward to the previous letter group and **R2** skips forward to the next letter group (wrapping cleanly across A-Z and `#`).
  - **SELECT** opens **Quick Search** on the home screen (Settings search still accepts both `SELECT` and `L2`).
  - Existing v2 keymaps automatically migrate default `L2` Search to `SELECT` + `L2` Previous Letter while keeping custom non-L2 Search bindings.
- **Arcade Full Screen Height by Default:** Fixed `VideoMode::at_launch()` and `mode_choices()` so FinalBurn Neo Arcade games no longer collapse `Original Ratio` into `Integer` using placeholder `320x224` dimensions. Arcade games now start at full screen height by default, with `Integer`, `Original Ratio`, and `Stretch` all available in the Pause Menu.
- **Fixed Bottom Android Navigation Bar Overlap:** Replaced deprecated `systemUiVisibility` calls with Android `WindowInsetsController` immersive mode (re-applied on resume, focus gain, and keyboard/dialog dismissal with a 2s auto-hide after transient swipes). On Android 14 / GammaOS devices where a persistent 3-button taskbar remains drawn over Home despite immersive requests, `ko.` automatically applies matching bottom safe-area inset padding so the legend bar and menus sit cleanly above it.
- **Screen Dim & Screen Off Timers (`Settings -> Display & UI`):**
  - **Screen Dim Timer:** `Off`, `30s`, **`1m` (default)**, `2m`, `5m`, `10m`. Smoothly dims after inactivity; any key or touch restores brightness immediately.
  - **Screen Off Timer:** `Off`, `2m`, `5m`, **`10m` (default)**, `15m`, `30m`. Safely pauses running gameplay, clears `FLAG_KEEP_SCREEN_ON`, and shows a pure black veil so OLED/LCD panels go dark even when Android's system timeout is longer. The first tap/button press wakes cleanly without accidentally launching a game.
  - Fixed stuck `FLAG_KEEP_SCREEN_ON` after exiting a game to the home screen.
  - Translated across all 10 supported languages.

### Includes All `v1.5.0-beta.5` Fixes
- Fixed FBNeo false Arcade unlisting (`retro_serialize_size() == 0` check), Language truncation (`System (EN)`), Check/Refresh Cheats, live Pause Menu Cheats, Screen Size, and Save State Slot 1 clipping fix.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **FinalBurn Neo**, **Stella 2014**, **PicoDrive**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.
