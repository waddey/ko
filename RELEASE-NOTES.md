## ko. v1.5.0-beta.7 (Beta, `com.ef50.ko`)

> **Beta Notice:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use the **Stable** channel (`v1.4.0`) for reliable daily play.

Adds online downloading of missing cheats directly from **Check Cheats** and fixes the extra bottom padding on the home-screen legend bar.

### What's New & Fixed
- **Check & Download Missing Cheats (`Settings -> Library -> Check Cheats`):**
  - Choose **Check & Download Missing** to scan your library and download missing cheats with live progress (`Downloading cheats X/Y`), or **Check Local Only** for an offline scan.
  - Downloads Arcade & Neo Geo `.ini` files from `finalburnneo/FBNeo-cheats` (pinned commit) into `BIOS/fbneo/cheats/`, and console/handheld `.cht` files (including Sega 32X) from `libretro/libretro-database` into `CustomCheats/` with 24-hour directory index caching.
  - **Pause Menu Refresh Cheats (`X`):** Checks local cheats first; if none are found for the running game, downloads missing cheats in the background automatically.
- **Bottom Legend Bar Height:** Removed the `persistentTaskbarBottom` fallback (`getInsetsIgnoringVisibility(navigationBars())`) from `v1.5.0-beta.6`, which added `68px` of extra empty space even when `WindowInsetsController` successfully hid the bottom navigation bar. Now `ko.` uses only the visible `navigationBars()` inset while keeping API 31+ `WindowInsetsController` immersive mode and the 2s debounced re-hide.

### Includes All `v1.5.0-beta.6` Features
- **L2 / R2** backward/forward A-Z letter jumping and **SELECT** Quick Search (v2 -> v3 keymap migration).
- **Arcade** full screen height default (`VideoMode::Aspect` kept distinct from `Integer`).
- **Screen Dim Timer** (default **1m**) and **Screen Off Timer** (default **10m**) in **Settings -> Display & UI** across all 10 languages.
- All `v1.5.0-beta.5` fixes (FBNeo false Arcade unlisting fix, Language label fix, Slot 1 fix).

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **Libretro Database**, **FinalBurn Neo**, **FBNeo-cheats**, **Stella 2014**, **PicoDrive**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.
