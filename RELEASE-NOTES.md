## ko. v1.5.0-beta.4 (Beta, `com.ef50.ko`)

> **Beta Notice:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use the **Stable** channel (`v1.4.0`) for reliable daily play.

Fixes the **Language** row truncation in Settings, adds **Check Cheats** / **Refresh Cheats** controls, and automatically unlists broken Arcade (FBNeo) romsets on launch failure.

### What's New
- **Fixed Language Row Truncation:** Changed the System default value label from `System Default (English)` to `System (EN)` and capped Settings row value labels to `155 dp` (single-line ellipsized) so row titles never collapse to `Lan...`.
- **Check Cheats (Library) & Refresh Cheats (Pause Menu):**
  - Added **Check Cheats** in **Settings -> Library** to clear stale FBNeo `.none-*` markers and check how many games have cheats available (built-in packs, FBNeo `.ini`, and `CustomCheats/`) without reading ROM bytes.
  - Added **Refresh Cheats** (row and `X` button shortcut) inside the in-game Pause Menu Cheats screen to re-stage FBNeo cheats and re-read `CustomCheats/` after updating ROMs.
  - Added `set_check_cheats` and `pause_refresh_cheats` across all 10 supported languages.
- **Auto-Unlist Incompatible FBNeo Arcade Romsets:** When FinalBurn Neo reports `Romset is unknown`, missing ROM files/CRC mismatch, `Failed initializing driver`, or `marked as not working` (or fails to start its driver), `ko.` cleanly aborts launch, removes the broken duplicate/bad entry from the shelf automatically, persists it as hidden, and shows a toast explaining why. Restore anytime from **Settings -> Advanced -> Restore Hidden Games**.
- **Includes All `v1.5.0-beta.3` Features:** Fixed Save State Slot 1 clipping, live Pause Menu Cheats, Screen Size (`INTEGER` / `ORIGINAL` / `STRETCH`), and expanded Arcade BIOS staging.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **FinalBurn Neo**, **Stella 2014**, **PicoDrive**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.
