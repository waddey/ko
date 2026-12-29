## ko. v1.5.0-beta.10 (Beta, `com.ef50.ko`)

> **Beta Notice:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use the **Stable** channel (`v1.4.1`) for reliable daily play.

Brings the upgraded **Beta <-> Stable channel switching** from Stable `v1.4.1` and bumps `versionCode` to `24` so switching from **Stable `v1.4.1` (`23`)** to **Beta `v1.5.0-beta.10` (`24`)** works in-place with one tap.

### What's New
- **Seamless Beta <-> Stable Channel Switching:**
  - Switching **Settings -> System -> Update Channel** between **Stable** and **Beta** downloads and SHA-256/signature-verifies the target release directly in-app.
  - Installs **in-place** automatically whenever the target `versionCode` is higher than installed (for example, Stable `v1.4.1` -> Beta `v1.5.0-beta.10` or Beta -> a newer Stable).
  - If Android blocks downgrading to a lower `versionCode`, saves the verified Stable APK to `Downloads/ko-<version>-arm64.apk` and opens a guided **Switch to Stable** dialog with one-tap **Export Settings Backup**, **Uninstall Beta Now**, and **Open Release Page** actions.

### Includes All `v1.5.0-beta.9` Features
- Independent **CRT/LCD Filters (Shaders)**, **Procedural Console Frames (Bezels)**, and **Frame Blending** for **Arcade**, **Atari 2600**, and **Sega 32X**, live Pause Menu **Filter / Frame** controls, global **Turn All Filters / Frames Off** buttons, **Restart Game & Load Slot** fixes, **Check & Download Missing Cheats**, exact bottom legend bar height fix, **L2 / R2** A-Z letter jumping, **SELECT** Quick Search, **Arcade** full-height default, and **Screen Dim / Off** timers.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **Libretro Database**, **FinalBurn Neo**, **FBNeo-cheats**, **Stella 2014**, **PicoDrive**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.
