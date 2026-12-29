## ko. v1.4.1 (Stable, `com.ef50.ko`)

Minor Stable update built on the proven `v1.4.0` native emulation engine (15 classic platforms, byte-for-byte identical `libslot_android.so` and `libfbneo_libretro.so`). Upgrades cleanly via OTA from `v1.3.0`, `v1.4.0`, and **in-place** from `v1.5.0-beta.9` (`versionCode = 23 > 22`).

### What's New
- **Seamless Beta <-> Stable Channel Switching:**
  - Switching **Settings -> System -> Update Channel** between **Stable** and **Beta** now downloads and SHA-256/signature-verifies the target release directly in-app.
  - Installs **in-place** automatically whenever the target `versionCode` is higher than installed (preserving all settings, saves, favorites, and keybinds).
  - If Android blocks a downgrade to a lower `versionCode`, saves the verified APK to `Downloads/ko-<version>-arm64.apk` and opens a guided **Switch to Stable** dialog with one-tap **Export Settings Backup**, **Uninstall Beta Now**, and **Open Release Page** actions.
- **One-Tap Beta Round-Trip:** Pair with **`v1.5.0-beta.10`** (`versionCode = 24`) to switch from Stable `v1.4.1` back to Beta in-place with one tap.
- **Clearer Beta Warning:** Updated the Beta channel description to note that experimental beta builds may have broken features.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.
