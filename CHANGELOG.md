# ko. Changelog

Standalone pure-Kotlin console frontend for Android handhelds (`com.ef50.ko`), engineered for ultra-low RAM, ultra-low CPU usage, and zero idle battery drain.

## v1.5.0-beta.12 (29 December 2026, Beta Channel)
> **Beta Warning:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use **Stable** (`v1.4.1`) for daily play.
- **Pause Menu Default Indicators:** **Filter (Shader)** and **Frame (Bezel)** in the In-Game Pause Menu now tag the active platform's default option with `(Default)` in the value pill and display `Default: <name>` in the row hint so you can always spot and return to defaults quickly.
- **Active Cheat Badge on Pause Menu:** Shows a live `<N> ON` pill right next to the **Cheats** title whenever one or more cheats are enabled, queried immediately on open and updated live after toggling, refreshing, or disabling all cheats.

## v1.5.0-beta.11 (29 December 2026, Beta Channel)
> **Beta Warning:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use **Stable** (`v1.4.1`) for daily play.
- **Fix Top Bar Icon Clipping:** Moved `scanBadge` ("Scanning X/Y"), `artBadge` ("Covers X/Y"), and the update progress badge out of the top status bar into a compact floating `statusTray` at the bottom-right corner of the game grid (`contentFrame`), and dynamically capped the section title width so Wi-Fi, Bluetooth, Battery, Clock, Search, and Settings icons never clip on any platform tab.
- **Fix Stuck "Scanning" & "Covers" Badges:** Cleared `scanBadge` across every scan exit path (unchanged library, partial scan, error, OOM, and `finally` when `scansRunning == 0`), and cleared `artBadge` on early deferred/offline exits so finished scans never leave stale pills on screen.

## v1.5.0-beta.10 (29 December 2026, Beta Channel)
> **Beta Warning:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use **Stable** (`v1.4.1`) for daily play.
- **Seamless Beta <-> Stable Channel Switching:** Ported `SlotUpdater.downloadChannelSwitch()` and `switchToChannelRelease()` from Stable `v1.4.1`. Switching **Stable -> Beta** from `v1.4.1` (`23`) installs `v1.5.0-beta.10` (`24`) in-place with one tap. Switching **Beta -> Stable** installs in-place when a newer Stable `versionCode` exists, or saves the verified Stable APK to `Downloads/ko-<version>-arm64.apk` with a guided **Export Settings Backup / Uninstall Beta Now** dialog.

## v1.5.0-beta.9 (29 December 2026, Beta Channel)
> **Beta Warning:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use **Stable** (`v1.4.0`) for daily play.
- **Independent Filters & Blending for Arcade, Atari 2600 & Sega 32X:** Added dedicated `shader_arcade`/`shader_atari2600`/`shader_sega32x` and `blending_arcade`/`blending_atari2600`/`blending_sega32x` fields in Rust (previously aliased to Neo Geo, NES, and Mega Drive, which ignored Platform Display edits).
- **Procedural Console Frames (Zero APK Bloat):** Added built-in procedural bezels for **Arcade** (cabinet side bars with cyan/magenta accent stripes, amber LED, and `ARCADE` badge, including vertical arcade games on 4:3 panels), **Atari 2600** (walnut woodgrain trim, orange accent line, and `2600` badge), and **Sega 32X** (Sega grid, crimson/silver trim, power bar, and `32X` badge), plus optional Neo Geo / Genesis / Mega Drive frame choices.
- **Live In-Game Filter & Frame Controls:** Added **Filter (Shader)** and **Frame (Bezel)** right below **Screen Size** in the In-Game Pause Menu (with `Off` as the first option and all 10 UI languages) backed by a new live `nativeReloadDisplay()` reload hook.
- **Global Turn-Off Buttons:** Updated **Settings -> Platform Display** to show both filter and frame on every row and added one-tap **Turn All Filters Off**, **Turn All Frames Off**, and **Reset All Display Defaults** actions.

## v1.5.0-beta.8 (29 December 2026, Beta Channel)
> **Beta Warning:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use **Stable** (`v1.4.0`) for daily play.
- **Fix Restart Game (Fresh Boot) & Load Slot:** Replaced the 450 ms `pendingRestartRun` timer (which `returnToConsoleUi()` cancelled as soon as `nativeExitGame()` finished in ~85 ms) with a `PendingRelaunch` handoff directly inside `returnToConsoleUi()` so both **Restart Game** and **Load Slot** relaunch cleanly without flashing or returning to Home.
- **Fix Load Slot Overwrite & Auto-Resume OFF:** Deferred `SaveSlotManager.stageSlotForLoad()` until **after** `nativeExitGame()` and `drainPendingSaveFlush()` finish so exiting never overwrites the chosen slot, and added `forceLoadState` so explicitly loading a slot works even when Auto Save & Resume State is turned off.

## v1.5.0-beta.7 (29 December 2026, Beta Channel)
> **Beta Warning:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use **Stable** (`v1.4.0`) for daily play.
- **Check & Download Missing Cheats:** Tapping **Settings -> Library -> Check Cheats** now offers **Check & Download Missing** (fetches missing Arcade/Neo Geo `.ini` files from pinned `finalburnneo/FBNeo-cheats` into `BIOS/fbneo/cheats/` and missing console/handheld `.cht` files from `libretro/libretro-database` into `CustomCheats/` with 24h index caching and live progress) alongside **Check Local Only** (offline scan).
- **In-Game Refresh Fallback:** Pressing **Refresh Cheats** (`X`) in the Pause Menu checks local cheats immediately and, if none are found, downloads missing cheats for that game in the background on `cheatWorker`.
- **Fix Extra Bottom Padding:** Removed the `persistentTaskbarBottom` fallback heuristic that added `68px` bottom padding even after `WindowInsetsController` hid the Android navigation bar, restoring the bottom legend bar to the exact same edge height as Stable.

## v1.5.0-beta.6 (29 December 2026, Beta Channel)
> **Beta Warning:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use **Stable** (`v1.4.0`) for daily play.
- **Backward & Forward Letter Jump:** Mapped **L2** to skip backward by starting letter, **R2** to skip forward by starting letter (wrapping both ways with group-start precision), and **SELECT** to open **Quick Search** (with automatic v2 -> v3 keymap migration that preserves custom non-L2 Search bindings).
- **Arcade Full-Height Default:** Stopped `VideoMode::at_launch()` and `mode_choices()` from collapsing Arcade `Original Ratio` into `Integer` based on dummy `320x224` dimensions so Arcade games start at full screen height by default while keeping `Integer`, `Original Ratio`, and `Stretch` as distinct pause-menu choices.
- **Immersive Navigation Bar Fix:** Replaced deprecated `systemUiVisibility` flags with API 31+ `WindowInsetsController` across lifecycle and focus transitions, added a 2s debounced re-hide for transient bars, and forwarded visible or persistent Android 14 / GammaOS 3-button taskbar bottom insets to `ConsoleShellView`, `ConsoleSettingsOverlay`, `GameActionSheet`, `KeyMapperOverlay`, and `InGameMenuOverlay` so menus and legend hints always sit cleanly above the bottom bar.
- **Screen Dim & Screen Off Timers:** Added **Screen Dim Timer** (default **1 min**, `Off`/`30s`/`1m`/`2m`/`5m`/`10m`) and **Screen Off Timer** (default **10 min**, `Off`/`2m`/`5m`/`10m`/`15m`/`30m`) in **Settings -> Display & UI** across all 10 languages, plus fixed stuck `FLAG_KEEP_SCREEN_ON` when exiting a game.

## v1.5.0-beta.5 (29 December 2026, Beta Channel)
> **Beta Warning:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use **Stable** (`v1.4.0`) for daily play.
- **Fix All Arcade Games Getting Unlisted:** Fixed a bug in `v1.5.0-beta.4` where FinalBurn Neo passed `"%s"` as its `log_cb` format string, preventing the driver-started log check from matching and causing every Arcade game to be mistakenly unlisted.
- **Reliable Driver Verification:** Replaced the log-string heuristic with FBNeo's authoritative `retro_serialize_size() == 0` check (which returns `0` whenever `nBurnDrvActive == -1` on any unknown romset, missing ROM/CRC mismatch, failed driver init, or not-working driver failure, and `> 0` for every working driver).
- **Guard Stale Unlist Signals:** Cleared pending `UNLIST_GAME` signals on `DirectLaunch` and verified the payload URI matches `glLaunchUri` before hiding any game in Kotlin.

## v1.5.0-beta.4 (29 December 2026, Beta Channel)
> **Beta Warning:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use **Stable** (`v1.4.0`) for daily play.
- **Fix Language Row Truncation:** Shortened `System Default (English)` to `System (EN)` and capped Settings value pill width (`155 dp`, single-line ellipsized) so **Language** never collapses to `Lan...`.
- **Check & Refresh Cheats:** Added **Check Cheats** in **Settings -> Library** (clears stale FBNeo `.none-*` markers and scans your entire library against built-in packs, FBNeo `.ini` cheats, and `CustomCheats/` without reading ROM files) plus **Refresh Cheats** (`X` button or row) inside the Pause Menu Cheats view.
- **Auto-Unlist Broken FBNeo Arcade Sets:** Detects FBNeo load errors (`Romset is unknown`, missing ROM files/CRC mismatch, `Failed initializing driver`, `marked as not working`), aborts cleanly instead of hanging or showing a black screen, hides/unlists the broken entry from the shelf immediately, and persists the hide (restorable anytime in **Settings -> Advanced -> Restore Hidden Games**).

## v1.5.0-beta.3 (29 December 2026, Beta Channel)
> **Beta Warning:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use **Stable** (`v1.4.0`) for daily play.
- **Fix Save State Slot 1 Clipping:** Reset scroll position to the top when entering Pause Menu sub-views and scroll only when a focused row leaves the visible viewport, keeping **Slot 1** fully visible.
- **Live Pause Menu Cheats:** Added **Cheats** directly inside the modern in-game pause menu, supporting built-in libretro-database `.cht.z` packs, FinalBurn Neo `.ini` option cheats, and `CustomCheats/<system>/*.cht`, with source tabs (`L1`/`R1`), 6-row paging (`L2`/`R2`), `Y` Disable All shortcut, and all 10 UI languages.
- **Arcade (FBNeo) Note:** If FBNeo reports `"This game is known but one of your romsets is missing files for THIS VERSION of FBNeo"`, use **FBNeo v1.0.0.3 Non-Merged** romsets and place required BIOS zips (such as `qsound_hle.zip` for CPS1/CPS2 or `neogeo.zip` for Neo Geo) in your ROM folder, then run **Refresh Library**.

## v1.5.0-beta.2 (29 December 2026, Beta Channel)
> **Beta Warning:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use **Stable** (`v1.4.0`) for daily play.
- **Pause Menu Screen Size:** Added **Screen Size** (`INTEGER` / `ORIGINAL` / `STRETCH`) right above **Screen Brightness** in the in-game pause menu, synced live with the GL thread and saved per game (`Config/video_mode.ini`), including Stretch support for GBA and all 10 UI languages.
- **Pause Menu Scrolling:** Wrapped pause menu items in a bounded `ScrollView` with smooth focus tracking so rows never clip on `1280×960` or smaller screens.
- **Arcade (FBNeo) Romset & BIOS Fixes:**
  - Lowercases the FBNeo ROM alias stem (`rom_stem.to_ascii_lowercase()`) so uppercase/mixed-case arcade zip names (like `SF2.zip`) match FBNeo drivers on Android's case-sensitive filesystem.
  - Expands and synchronizes `ARCADE_BIOS_SETS` in `Systems.kt` and `BiosLibrary.kt` (`namco50`..`namco62`, `taitocchip`, `nmk004`, `acpsx`, `stvbios`, `neocd`, `neocdz`, `coleco`, `msx`, `channelf`, `spec128k`, `fdsbios`, `playch10`, `vsbios`, `nss`, `megaplay`, `megatech`, and more).
  - Mirrors staged `.zip` BIOS archives from `BIOS/` into `BIOS/fbneo/` with lowercase symlinks so drivers checking either path find them.
  - Forces `fbneo-neogeo-mode = DIPSWITCH` for non-NeoGeo Arcade sets and sets `fbneo-samplerate = 48000` explicitly.
- **Beta Channel Warning:** Updated the **Settings → System → Update Channel** descriptions to warn that Beta pre-releases are experimental and may have broken functions or games.
- **Arcade Compatibility Note:** FBNeo requires **Non-Merged FBNeo romsets** with MAME shortnames (e.g., `sf2.zip`). MAME-only 3D/CHD games, human-readable filenames, or Split clones missing their parent ROM inside the zip will still show `Romset is unknown` or `Failed initializing driver`.

## v1.5.0-beta.1 (29 December 2026, Beta Channel)
- **Fix:** Resolved the `v1.4.0-beta.1` game launch black screen by updating `crates/slot-ui/src/themes.rs` (`shelves: [Mosaic; MOSAIC_KEYS.len()]` + fallbacks for `ARCADE`, `ATARI2600`, and `SEGA32X`) so all 5 built-in themes parse cleanly.
- Carries **Arcade (FinalBurn Neo full core)**, **Atari 2600 (Stella 2014)**, and **Sega 32X (PicoDrive)** on top of `v1.4.0` (**Mono** & **Terminal** themes, **Language** switcher, upgraded **Stable / Beta** channel switcher).

## v1.4.0-beta.1 (29 December 2026, Beta Channel, Superseded)
- Launched the **Beta release channel** (`prerelease: true`) so **Stable** users and F-Droid remain on `v1.3.0`.
- Upgraded **Settings → System → Update Channel** to a clean **Stable / Beta** choice picker with immediate synchronous switching (`.commit()`), queued re-checks during rapid toggles, and a clear status row showing the latest Stable version when running a Beta build.
- Added **Arcade (FinalBurn Neo full core)** with CPS1/CPS2/CPS3 and classic arcade board support, plus automatic BIOS `.zip` staging/filtering (`neogeo.zip`, `aes.zip`, `pgm.zip`, `qsound.zip`, `skns.zip`, and more) so BIOS archives never show up as playable games.
- Added **Atari 2600 (`Stella 2014`)** supporting `.a26` and Atari 2600 `.bin` files inside `atari2600` / `2600` folders (leaving Mega Drive `.bin` detection unchanged).
- Added **Sega 32X (`PicoDrive`)** supporting `.32x` ROMs using the already-bundled PicoDrive core.
- Preserved `0 FPS` idle / `0 KB` GLES home screen, lazy `dlopen` core loading on launch, and zero startup DAT/XML parsing.
- Added Libretro Thumbnails box cover mappings (`FBNeo_-_Arcade_Games`, `Atari_-_2600`, `Sega_-_32X`), custom SVG platform icons, and per-platform aspect scaling for all three new systems.
- Added **Mono** (high-contrast grayscale monochrome) and **Terminal** (phosphor green CRT terminal) themes in **Settings → Display & UI**.
- Added **Language** switching in **Settings → Display & UI** with live refresh (no restart required), **System Default** detection, English fallback for unsupported locales, and translations for English, Español, Français, Deutsch, Português, Italiano, 日本語, 한국어, 中文 (简体), and Русский.

## v1.3.0 (28 December 2026)
- Added **Clean Game Titles** toggle (default ON in **Settings → Display & UI**) to hide noisy ROM dump tags like `(USA)`, `(Europe)`, `(Rev 1)`, and `[!]` while keeping search matching against raw titles and filenames.
- Added **Multi-Slot Save States (Slots 1-4)** with live thumbnail previews inside the in-game pause menu, synced cleanly with the active auto-resume state.
- Added **Brightness** (`Auto`, `10%-100%`) and **Game Audio Mute** controls directly inside the in-game pause menu.
- Added **Per-Platform Shaders & Bezels** presets in **Settings → Emulation** (writes directly to `slot-konkr-settings.json` / `slot-konkr-device.json` while preserving unknown keys).
- Added **Custom Cover Picker** and **Reset Cover Art** in the Game Options sheet to pick any local PNG/JPG image as a cover.
- Added **Surprise Me** random game picker and **Continue Last Game** quick button (or optional auto-launch on startup).
- Added **Search History** chips and a scope toggle (`This Shelf` / `All Games` / `Favorites`) in the search bar.
- Added **Manage Collections** (rename/delete) in **Settings → Library** and **Reorder Platforms** in **Settings → Platforms** (persisted in `konkr-platform-order.json` and included in ZIP backups).
- Added local cached **RetroAchievements summary** on the Game Options sheet when available.
- Added optional lazy **Console UI Sounds** (`SoundPool`, OFF by default, zero idle RAM when off) in **Settings → Controls & Keys**.
- Matched the top-bar clock text and battery fill dimness to the gear, search, Wi-Fi, and Bluetooth icons (`ConsoleTheme.inkSecondary`).
- Updated the GitHub Page with `v1.3.0` features, a scannable F-Droid repo QR code, and a collapsible **Report a bug or request a feature** button; removed legacy upstream workflows and retained the latest 2 stable APKs in the F-Droid repo for rollback support.

## v1.2.0 (27 December 2026)
- Hardened persistence across app updates and ZIP backups: hidden platforms are saved synchronously in both `SharedPreferences` (`hidden_systems`) and `konkr-hidden-systems.json`, merged safely at startup instead of overwritten, `console_keymap.json` is now included in ZIP backup & restore with `reload()`, and settings/keybinds flush synchronously right before launching an update installer.
- Added **Recents Tab** and **All Games Tab** show/hide toggles (both enabled by default) in **Settings → Platforms**.
- Added **Remove from Recents** to the Game Options sheet for recently played games.
- Added **Retro** (warm classic handheld cream & burgundy) and **Playful** (vibrant indigo with pop pink & gold highlights) themes across cards, cover stages, shadows, and overlays.
- Added Obtainium configuration (`docs/obtainium-ko.json`), one-tap **Add to Obtainium** links on the GitHub Page and README, and updated `PersistenceAndRecentsTest`.

## v1.1.3 (27 December 2026)
- Added **Report Bug / Feature Request** in **Settings → System** to open a pre-filled GitHub issue on `waddey/ko` with non-personal device diagnostics (plus a **Copy Report & Link** fallback when no browser is available).
- Added pure-JVM `IssueReportHelper` and unit tests (`IssueReportHelperTest`).
- Added an interactive **Report a bug or request a feature** form to the GitHub Page (`docs/index.html#issues`).

## v1.1.2 (27 December 2026)
- Separated platform filter pills from the game card grid with borderless pill fills, a subtle hairline divider, and soft top/bottom shelf edge shadows.
- Added real hardware elevation shadows to game cards (including a subtle accent focus halo on AMOLED) and modal overlays (`GameActionSheet`, `InGameMenuOverlay`, choice picker, and key capture modal).
- Upgraded UI transitions across the app: spring (`easeOutBack`) active pill glide, directional header/count/grid slides with subtle scale, card elevation + scale focus animation, async cover cross-fade, press-to-play card dip, favorite star pop, directional Settings pane slides, status toast slide-in, and smooth overlay open/close animations (still 0 FPS idle and immune to `animator_duration_scale = 0`).
- Added a static GitHub Page (`docs/index.html` → `https://waddey.github.io/ko/`), simplified the README download button (clear **Download APK**, no package name), and refreshed all `1280×960` screenshots from hardware.

## v1.1.1 (27 December 2026)
- Added **Search in Settings** (`L2`, `SELECT`, or header search button) to search across all 7 Settings categories with live category prefixes and full controller/touch navigation.
- Added **per-platform cover art card height scaling** so each platform's grid cards match its cover aspect ratio (preserving NES, Game Gear, and Mega Drive's tall-box scale, square framing for GB/GBC/GBA/PCE/NGP/Pokémon mini, landscape framing for SNES, plus Cartridge Labels proportions).
- Hid redundant platform labels below card titles inside dedicated platform tabs and Apps, while keeping platform labels visible in **All Games**, **Recents**, **Favorites**, custom **Collections**, and **Search** results.

## v1.1.0 (27 December 2026)
- Added retail **Box Covers** support (`BoxCoverFetcher` / `BoxCoverMatcher` powered by **Libretro Thumbnails** `Named_Boxarts`) across all 14 non-PICO-8 classic platforms with cached per-repo indexes, smart title/region matching, 480 px downscaling, and live progress reporting.
- Added **Cover Art Style** picker (**Box Covers** default / **Cartridge Labels**) in **Settings → Display & UI**, keeping `BoxCovers/` and `Labels/` stored separately so switching is instant with graceful fallback.

## v1.0.2 (27 December 2026)
- Added OS-independent wall-clock `Choreographer` animator (`ConsoleAnim`, 0 CPU / 0 FPS idle) so animations run smoothly even when handheld firmware (e.g. GammaOS Lite) sets Android's global `animator_duration_scale` to `0`.
- Added **UI Animations** speed picker (`Smooth` / `Fast` / `Off`) in **Settings → Display & UI**.

## v1.0.1 (27 December 2026)
- Added sliding platform pill animation (interpolating position, width, and centered scroll) across the platform strip.
- Added smooth hardware-composited transitions for platform grid/header switches, search bar, `R2` Letter-Jump HUD pill, focused card scale/lift, Settings categories, Key Mapper tabs, and overlay fade/pop-ins.
- Replaced blind click-to-cycle toggling in **Settings → Display & UI** with selectable option-picker modals (including live color swatches for **Accent Color**).

## v1.0.0 (27 December 2026)
- First stable standalone release of **`ko.`** (`com.ef50.ko`, 15 built-in classic platforms, lean ~89.4 MB APK).
- Fixed double A/B swap in Settings and Game Options menus.
- Fixed live cover art progress badge (`Covers X/Y` / `✓ N covers added`) so interrupted passes and retry pauses clear cleanly instead of sticking.
- Fixed Extra / Quick Key (AyaSpace) Kid-Safe Mode guard, menu toggling, and multi-trigger matching in modal dialogs.
- Fixed Key Mapper D-Pad Up/Down navigation on row 0 and swapped-Back exit on the Test Buttons tab.
- Updated modal dialog bottom legends to reflect the active controller profile (`A`/`B` or `✕`/`○`) and A/B swap state.
- Added **Stable / Beta** update channel selector in **Settings → System**.
- Fixed the `"All"` platform header to display **`All Games`**.

## Credits & Upstream Foundations
Built by **waddey** (GPL-3.0-or-later). Built upon upstream work by **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.` playshell), **Markus (MarkusMaribu)** (original artwork), **Libretro Team & Core Authors**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.
