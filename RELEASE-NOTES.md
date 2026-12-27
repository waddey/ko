## ko. v1.3.0 (Stable, `com.ef50.ko`)

### What's New
- **Clean Game Titles Toggle**
  - Hides noisy ROM dump tags like `(USA)`, `(Europe)`, `(Rev 1)`, and `[!]` on home cards (enabled by default in **Settings → Display & UI**). Search still matches both clean and raw names.
- **Multi-Slot Save States (Slots 1-4) with Thumbnails**
  - Manual snapshot slots right inside the in-game pause menu, with live screenshot previews captured via `PixelCopy` and atomic staging on top of auto-resume.
- **In-Game Pause Menu Brightness & Audio Mute**
  - Adjust screen brightness (`Auto`, `10%-100%`) and mute or unmute game audio directly while paused without leaving the game.
- **Per-Platform Shaders, Bezels & Frame Blending**
  - Customize CRT/LCD shaders, classic bezels, and frame blending per console in **Settings → Emulation**. Writes cleanly to `slot-konkr-settings.json` / `slot-konkr-device.json` while keeping all existing keys intact.
- **Custom Cover Picker & Reset**
  - Pick any local PNG/JPG image as a game's cover directly from the Game Options sheet (`X` / `□`), or clear it to re-fetch defaults.
- **Surprise Me & Quick Continue**
  - Added a random game picker button in the top bar (and **Settings → Library**), plus a **Continue Last Game** quick play button (or optional auto-launch on startup).
- **Search History & Scope Filter**
  - Quick-tap recent search chips and a scope toggle (`This Shelf` / `All Games` / `Favorites`) in the search bar.
- **Collection Editing & Platform Reordering**
  - Rename or delete custom collections in **Settings → Library**, and reorder platform tabs in **Settings → Platforms** (persisted in `konkr-platform-order.json` and included in ZIP backups).
- **RetroAchievements Summary, Optional UI Sounds & Top-Bar Polish**
  - Shows cached RA unlocked/total progress inside Game Options, adds optional lazy synthesized UI sounds (OFF by default, zero idle RAM when off), and matches the top-bar clock text and battery fill dimness to the gear, search, Wi-Fi, and Bluetooth icons.
- **GitHub Page & F-Droid Repo**
  - Added a scannable F-Droid repo QR code and collapsed the issue report form behind a button on [`waddey.github.io/ko`](https://waddey.github.io/ko/). Removed legacy upstream workflows and retained the latest 2 stable APKs in the signed F-Droid repo for rollback support.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.

### Verification
- Package ID: `com.ef50.ko`, App Label: `ko.`, `versionCode = 11`, `versionName = 1.3.0`, ABI: `arm64-v8a`
- Signed with `CN=slot-lowram, O=community, C=US` (`305cbbe5b913172971838f48abc5c69dee0ac35b1cb8b34161671d94ad5765db`)
- APK Size: `93,944,402` bytes (**89.59 MB**)
- APK SHA-256: `c55cc0ab74a3650b5059dd8d4df6059b38595560e8abd59edce93a59852b6bc9`
