## ko. v1.4.0 (Stable, `com.ef50.ko`)

Stable release built on the proven `v1.3.0` native emulation engine (15 classic platforms, byte-for-byte identical `libslot_android.so` and `libfbneo_libretro.so`). Upgrades cleanly via OTA from both `v1.3.0` and `v1.4.0-beta.1`.

### What's New
- **2 New Themes**
  - **Mono**: Crisp high-contrast grayscale monochrome palette.
  - **Terminal**: Deep phosphor green CRT terminal palette with subtle green focus glow.
- **Language Switching (System Default + English Fallback)**
  - Added **Language** in **Settings → Display & UI** with instant live UI refresh (no restart needed).
  - Follows your Android system language by default and falls back cleanly to English if a language is not yet included.
  - Supports **English**, **Español**, **Français**, **Deutsch**, **Português**, **Italiano**, **日本語**, **한국어**, **中文 (简体)**, and **Русский**.
- **Seamless Stable / Beta Channel Switching**
  - Choose **Stable** or **Beta** from a clean picker in **Settings → System → Update Channel** with immediate synchronous persistence and queued re-checks.
  - When running a Beta build on the **Stable** channel, **Settings → System** clearly shows the latest Stable version with a one-tap link.

### Beta Channel Note
- **Arcade (FBNeo full core)**, **Atari 2600 (Stella 2014)**, and **Sega 32X (PicoDrive)** are available on the **Beta** channel in **`v1.5.0-beta.1`** (which includes the `themes.rs` fix for the `v1.4.0-beta.1` black screen on launch).

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.
