## ko. v1.2.0 (Stable, `com.ef50.ko`)

### What's New
- **Bulletproof Persistence Across Updates**
  - Hidden platforms are now stored synchronously in both `SharedPreferences` (`hidden_systems`) and `filesDir/konkr-hidden-systems.json` and safely merged on startup so they never reset after an update.
  - All settings and custom keybinds (`console_keymap.json`) flush synchronously before launching the APK updater, and `console_keymap.json` is now included in ZIP backups and restores.
  - Hardened atomic JSON file writes (`renameTo` fallback) across `ConsoleStore` and `ConsoleKeyEngine`.
- **Recents & All Games Controls**
  - Added **Recents Tab** and **All Games Tab** enable/disable toggles (enabled by default) in **Settings → Platforms**.
  - Added **Remove from Recents** right inside the Game Options sheet (`X` / `□`) for any recently played game.
- **Two New Themes: Retro & Playful**
  - **Retro:** Warm classic handheld cream & burgundy with soft brown depth shadows.
  - **Playful:** Vibrant deep indigo with pop pink & gold highlights and subtle pink focus glow.
- **Obtainium Ready**
  - Added [`docs/obtainium-ko.json`](https://waddey.github.io/ko/obtainium-ko.json) and one-tap **Add to Obtainium** buttons on both the GitHub Page and README.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.

### Verification
- Package ID: `com.ef50.ko`, App Label: `ko.`, `versionCode = 10`, `versionName = 1.2.0`, ABI: `arm64-v8a`
- Signed with `CN=slot-lowram, O=community, C=US` (`305cbbe5b913172971838f48abc5c69dee0ac35b1cb8b34161671d94ad5765db`)
- APK Size: `93,821,466` bytes (**89.48 MB**)
- APK SHA-256: `c11d695b9865b7a09dc59ee37376be353233f0a37420e4ddade5e532ecd7fae5`
