<p align="center"><img src=".github/resources/ko-32x-retro.png" alt="ko. Sega 32X in Retro Theme (1280×960)" width="100%"></p>

# ko. Launcher (`ko.`)

**A lightweight, pure-Kotlin console frontend and retro game launcher for Android handhelds (`com.ef50.ko`). Built for low RAM use, low CPU overhead, and zero idle battery drain, with built-in libretro cores for 18 classic platforms.**

[![Download APK](https://img.shields.io/badge/%E2%AC%87_Download_APK-v1.5.2-22C55E?style=for-the-badge&logo=android&logoColor=white)](https://github.com/waddey/ko/releases/download/v1.5.2/ko-1.5.2-arm64.apk)
[![Add to F-Droid / Droid-ify / Neo Store](https://img.shields.io/badge/F--Droid_Repo-Droid--ify_%7C_Neo_Store-1976D2?style=for-the-badge&logo=f-droid&logoColor=white)](https://fdroid.link/#https://waddey.github.io/ko/fdroid/repo?fingerprint=FE1AEB96DD669392777C7BA7ACC6A564623F85D452F5B6A14D0A6690B3EE0AD1)
[![Add to Obtainium](https://img.shields.io/badge/Add_to-Obtainium-8B5CF6?style=for-the-badge&logo=android&logoColor=white)](https://apps.obtainium.imranr.dev/redirect.html?r=obtainium%3A%2F%2Fapp%2F%257B%2522id%2522%253A%2522com.ef50.ko%2522%252C%2522url%2522%253A%2522https%253A%252F%252Fgithub.com%252Fwaddey%252Fko%2522%252C%2522author%2522%253A%2522waddey%2522%252C%2522name%2522%253A%2522ko.%2522%252C%2522preferredApkIndex%2522%253A0%252C%2522additionalSettings%2522%253A%2522%257B%255C%2522includePrereleases%255C%2522%253Afalse%252C%255C%2522fallbackToOlderReleases%255C%2522%253Atrue%252C%255C%2522filterReleaseTitlesByRegEx%255C%2522%253A%255C%2522%255C%2522%252C%255C%2522filterReleaseNotesByRegEx%255C%2522%253A%255C%2522%255C%2522%252C%255C%2522verifyLatestTag%255C%2522%253Afalse%252C%255C%2522sortMethodChoice%255C%2522%253A%255C%2522date%255C%2522%252C%255C%2522useLatestAssetDateAsReleaseDate%255C%2522%253Afalse%252C%255C%2522releaseTitleAsVersion%255C%2522%253Afalse%252C%255C%2522trackOnly%255C%2522%253Afalse%252C%255C%2522versionExtractionRegEx%255C%2522%253A%255C%2522%255C%2522%252C%255C%2522matchGroupToUse%255C%2522%253A%255C%2522%255C%2522%252C%255C%2522versionDetection%255C%2522%253Atrue%252C%255C%2522releaseDateAsVersion%255C%2522%253Afalse%252C%255C%2522useVersionCodeAsOSVersion%255C%2522%253Afalse%252C%255C%2522apkFilterRegEx%255C%2522%253A%255C%2522ko-.*-arm64%255C%255C%255C%255C.apk%255C%2522%252C%255C%2522invertAPKFilter%255C%2522%253Afalse%252C%255C%2522autoApkFilterByArch%255C%2522%253Atrue%252C%255C%2522appName%255C%2522%253A%255C%2522ko.%255C%2522%252C%255C%2522appAuthor%255C%2522%253A%255C%2522waddey%255C%2522%252C%255C%2522shizukuPretendToBeGooglePlay%255C%2522%253Afalse%252C%255C%2522allowInsecure%255C%2522%253Afalse%252C%255C%2522exemptFromBackgroundUpdates%255C%2522%253Afalse%252C%255C%2522skipUpdateNotifications%255C%2522%253Afalse%252C%255C%2522about%255C%2522%253A%255C%2522Lightweight%2520pure-Kotlin%2520console%2520frontend%2520for%2520Android%2520handhelds%2520with%252018%2520built-in%2520classic%2520cores.%255C%2522%252C%255C%2522refreshBeforeDownload%255C%2522%253Afalse%252C%255C%2522includeZips%255C%2522%253Afalse%252C%255C%2522zippedApkFilterRegEx%255C%2522%253A%255C%2522%255C%2522%257D%2522%257D)
[![Project Page](https://img.shields.io/badge/Website-waddey.github.io%2Fko-38BDF8?style=for-the-badge&logo=githubpages&logoColor=white)](https://waddey.github.io/ko/)
[![All Releases](https://img.shields.io/badge/All_Releases-GitHub-161920?style=for-the-badge&logo=github&logoColor=white)](https://github.com/waddey/ko/releases)

---

## Low RAM & Low CPU

Most Android console frontends keep an OpenGL scene running in the background, using hundreds of megabytes of RAM and draining battery even while you pick a game. **`ko.` keeps the home screen completely idle:**

- **0 FPS Idle · 0 KB GLES on the Home Screen:** OpenGL ES stays off while you browse, search, or change settings. It starts only when you launch a game and shuts back down on exit.
- **No Background Polling Loops:** Clock, battery, Wi-Fi, Bluetooth, and cover download indicators are event-driven (no 100 ms ticker or idle rumble thread), and monitors pause during gameplay.
- **Small Memory Footprint:** Uses plain Android/Kotlin Views (no Jetpack Compose overhead) and a capped **12 MB `RGB_565` thumbnail LRU cache** (≤ 280 px). On a 3 GB handheld with **3,537 games**, `ko.` idles at **~22.5 MB native heap** and **~123 MB total PSS**.
- **Automatic RAM Tiering:** Reads `/proc/meminfo` `MemTotal` at startup and picks a texture tier automatically: **Ultra (`1.0×`)** ≤ 2.2 GiB, **Balanced (`4/3×`)** ≤ 3.5 GiB, and **Full** > 3.5 GiB.
- **Smaller APK & Fast Pre-Warming:** Focuses on 2D and classic cores (~15 MB smaller without heavy 3D assets), 900 ms debounced hover ROM pre-warming, and quick cache release via `onTrimMemory()` / `onLowMemory()`.

<p align="center"><img src=".github/resources/ko-perf-chart.svg" alt="ko. vs similar Android frontends idle memory comparison" width="100%"></p>

*Measured values come from `dumpsys meminfo` (2.82 GiB RAM, 3,537 games). Typical values for other frontend types are approximate ranges that vary by theme, artwork cache, and library size.*

| Metric (3,537 Games, 2.8 GiB RAM Handheld) | Heavy GL Frontend Baseline | **`ko.` Pure-Kotlin UI** | Reduction |
| --- | ---: | ---: | ---: |
| **Native Heap Allocation (Idle)** | 550.8 MB | **22.5 MB** | **−96%** |
| **Total PSS (Idle)** | 578.6 MB | **123.4 MB** | **−79%** |
| **Active GLES Memory (Home Screen)** | Active FBOs & Atlas | **0 KB (Off)** | **−100%** |
| **Idle Frame Rate / Polling** | Continuous / Timers | **0 FPS (Event-Driven)** | **Zero drain** |

---

## Screenshots

| Sega 32X (Retro) | Pause Menu | Playful Theme | SNES Scaling |
| :---: | :---: | :---: | :---: |
| <img src=".github/resources/ko-32x-retro.png" alt="ko. Sega 32X Retro Theme" width="100%"> | <img src=".github/resources/ko-pause.png" alt="ko. In-Game Pause Menu" width="100%"> | <img src=".github/resources/ko-playful.png" alt="ko. Playful Theme" width="100%"> | <img src=".github/resources/ko-snes.png" alt="ko. SNES Landscape Scaling" width="100%"> |

| Light Mode | AMOLED Black | Settings & Display |
| :---: | :---: | :---: |
| <img src=".github/resources/ko-light.png" alt="ko. Light Mode" width="100%"> | <img src=".github/resources/ko-amoled.png" alt="ko. AMOLED Black" width="100%"> | <img src=".github/resources/ko-settings.png" alt="ko. Settings Display & UI" width="100%"> |

---

## What's New in `ko. v1.5.2`

- **Input, Apps, Audio & Hotkey Fixes (`v1.5.2`):** Cleared stuck chord state after `SELECT + START` so subsequent sessions never exit from pressing `START` alone, enabled Favorites & star badges on **Android Apps** plus **Hide from View** and a **Hidden Apps** manager (`Settings -> Advanced`), switched **Console UI Sounds** to the `USAGE_GAME` media stream, updated the bottom legend to **`[L1][R1] Platform`**, and added remappable **Fast Forward** (`R2`) and **Rewind** (`L2`) hotkeys in Key Mapper (`Shortcuts` tab).
- **Auto Landscape & Screen Orientation (`v1.5.1`):** Uses `sensorLandscape` by default so reverse-landscape phones and telescopic USB-C grips open right-side up automatically, with a **Screen Orientation** picker (`Auto Landscape`, `Landscape`, `Reverse Landscape`, `Follow System`) in `Settings -> Display & UI` and smooth rotation without app restarts.
- **3 New Built-In Platforms, 18 Total (`v1.5.0`):** **Arcade (FBNeo)** with full-height default and bad-romset auto-unlisting, **Atari 2600 (Stella 2014)**, and **Sega 32X (PicoDrive)**, each with custom procedural frames, shaders, box art, and cheats.
- **7 Themes & 10 Languages (`v1.5.0`):** Added **Mono** and **Terminal** themes alongside Dark, AMOLED Black, Light, Retro, and Playful, plus 10 UI languages (follows system language by default).
- **Live Pause Menu Preview & On-Demand Cheats (`v1.5.0`):** Preview **Filter (Shader)**, **Frame (Bezel)**, and **Screen Size** live behind the translucent Pause Menu at 0 FPS idle with `(Default)` tags, zero-I/O `<N> ON` active cheat badge, full GitHub Git Trees cheat indexing, **Screen Dim / Off** timers, and seamless **Stable / Beta** channel switching.

### Also Included from `v1.3.0` / `v1.4.x`

- **Clean Game Titles, Slots 1-4 Save States & Restart Game:** Hide noisy ROM tags, keep 4 manual snapshot slots with thumbnails, and fresh-boot anytime from the Pause Menu.
- **Custom Cover Art, Surprise Me & Search History:** Pick local cover images, launch a random game, use **Continue Last Game**, and filter searches by scope.
- **Collection Editing, Platform Reordering & RetroAchievements Summary:** Rename/delete collections, reorder platform tabs, view cached RA progress, and toggle optional UI sounds.

---

## Features

- **100% Controller-Only Modern UI:** Dark (`#0E1014`), **AMOLED Black** (`#000000`), and **Light** (`#F4F6FA`) modes, 6 accent colors, adjustable display/icon scaling (`85%–130%`), and crisp geometric SVG icons.
- **Full-Cover Ambient Stage Cards:** Renders 100% of every game cover at its true aspect ratio over a color-matched 2-tone diagonal gradient extracted using just 8 bytes per cached entry.
- **Live Cover Art Progress:** See exact `Covers X/Y` progress while missing box art downloads in the background, with live card updates as each image saves.
- **Universal Key Detection & Profiles:** Activity-level key/motion interception, controller profiles (`Auto`, `Xbox`, `Nintendo`, `PlayStation`, `Generic`), auto-swapping AB/✕○ glyphs, analog deadzone & stick-as-D-pad toggle, live key detector with 250 ms arm guard, and configurable extra/quick key.
- **Custom Collections & Per-Platform Focus:** Create custom playlists (`Kids Picks`, `Multiplayer`, `RPGs`, `Quick Play`, or custom names) and remember your last selected card separately for every platform tab.
- **Playtime Badges & Smart Sorting:** Zero-overhead local session tracking (`konkr-playtime.json`) with `Recently Played` and `Most Played` sort orders and `R2` Quick Letter-Jump HUD pill.
- **Kid-Safe Mode & Sleep Timer:** Lock Settings behind a 1.5 s `START` hold, hide risky actions, confirm hides/resets, and set a `15–90 min` sleep timer with `5m`/`1m` warnings and optional bedtime unlock screen.
- **One-Press ZIP Backup & Safe Duplicate Removal:** Zip-slip-protected backup/restore of saves, config, collections, playtime, and settings; region-priority & optional exact SHA-1 duplicate scanner that always protects favorites, recents, and saves.
- **Clean Launch & Instant Escape:** Zero loading screens, instant `START + SELECT` Home shortcut (either order, anywhere), `B`/`BACK`/`MODE` escape hatch while launching, and 10 s launch watchdog recovery.

---

## 7-Tab Settings Reference

| Tab | Controls |
| --- | --- |
| **Library** | ROM / BIOS / Save / State folders, Refresh Library, Fetch Missing Cover Art (with live progress), New Custom Collection, Default Sort Order, Remember Focus per Platform |
| **Platforms** | Checklist to show or hide any classic system on the home strip |
| **Emulation** | Auto Save & Resume State, Show FPS / Perf Counter, Fast-Forward Speed (`2×`/`3×`/`4×`/`6×`/`MAX`) |
| **Controls & Keys** | Controller Profile, Swap Menu Confirm / Back, Extra / Quick Key Action & Assign, In-Game Layout Preset, Live Key Detector & Mapper, Analog Deadzone (`15%–45%`), Left Stick as D-Pad in 2D Cores, Navigation Haptics, Connected Controllers |
| **Display & UI** | Theme (`Dark` / `AMOLED Black` / `Light` / `Retro` / `Playful` / `Mono` / `Terminal`), Language (10 languages, System default), Screen Orientation (`Auto Landscape` / `Landscape` / `Reverse Landscape` / `Follow System`), Accent Color, Display & Icon Size (`85%–130%`), Grid Columns (`Auto` / `2–6`), Show Card Titles, Playtime Badges, Clock Format (`24h`/`12h`), Bottom Hints, Battery Mode, Wi-Fi & Bluetooth Icon toggles, Screen Dim & Screen Off Timers |
| **Advanced** | Duplicate Scan Mode (`Smart Title` / `Title + Exact SHA-1`), Region Priority, Remove Duplicate ROMs, Export/Restore Backup (`.zip`), Reset Playtime, Restore Hidden Games, Hidden Apps Manager, Clear Thumbnail Cache, Automatic Low-RAM Tier |
| **System** | Check for Updates (live `%` progress bar), **Update Channel (`Stable` / `Beta`)**, Kid-Safe Mode, Sleep Timer & Bedtime Lock, RetroAchievements, Hardware & Compatibility Report, Version, Credits & Open Source |

---

## Controls (Default, Fully Remappable)

| Input | Home Screen | In-Game |
| --- | --- | --- |
| **D-Pad / Left Stick** | Navigate grid (hold repeat) | Game directions |
| **A** *(or `B` / `✕` / `○`)* | Play / Confirm | Confirm / Face button |
| **B** *(or `A` / `○` / `✕`)* | Back / Clear search | Cancel / Face button |
| **X** *(or `□`)* | Game Action Sheet (Resume, Fresh Boot, Core, Collections, Hide) | Face button |
| **Y** *(or `△`)* | Toggle Favorite | Face button |
| **L1 / R1** | Previous / Next platform | L / R |
| **L2** | Toggle Quick Search | L2 / Rewind |
| **R2** | Quick Letter Jump (`A–Z`) | R2 / Fast Forward |
| **START** | Open 2-Pane Settings | START |
| **SELECT / Extra Key** | Quick Search | `SELECT` (`SELECT+X` Pause Menu) |
| **START + SELECT** *(either order)* | **Always return Home** | **Always Save & Exit / Abort Launch** |
| **MODE** | Open Settings | Pause Menu (Resume, Restart, Key Mapper, Save & Exit) |

---

## Download

| Release | Package | SHA-256 | Notes |
| --- | --- | --- | --- |
| **[`v1.5.2`](https://github.com/waddey/ko/releases/tag/v1.5.2)** *(Stable · Latest)* | [**⬇ Download APK**](https://github.com/waddey/ko/releases/download/v1.5.2/ko-1.5.2-arm64.apk) · [`SHA256SUMS.txt`](https://github.com/waddey/ko/releases/download/v1.5.2/SHA256SUMS.txt) | See `SHA256SUMS.txt` | **Fixes START-only exit after SELECT+START, Apps Favorites & Hide (+ Hidden Apps manager), silent Console UI sounds, `[L1][R1] Platform` legend, and adds remappable Fast Forward / Rewind hotkeys in Key Mapper.** |

> **Arcade (FBNeo) Tip:** Use FBNeo v1.0.0.3 Non-Merged romsets with MAME shortnames (e.g., `sf2.zip`) and any required BIOS zips (`neogeo.zip`, `qsound_hle.zip`, `pgm.zip`), then run Refresh Library. You can switch between **Stable** and **Beta** anytime in **Settings -> System -> Update Channel**.

> **System Requirements:** Android 12+ (`minSdk 31`), `arm64-v8a`, OpenGL ES 2.0+. Future updates install from **Settings → System → Check for Updates**, via **Obtainium** (`https://github.com/waddey/ko`, config: [`docs/obtainium-ko.json`](docs/obtainium-ko.json)), or via the official **F-Droid / Droid-ify / Neo Store** repository:
> - **Repo URL:** `https://waddey.github.io/ko/fdroid/repo`
> - **Fingerprint:** `FE1AEB96DD669392777C7BA7ACC6A564623F85D452F5B6A14D0A6690B3EE0AD1`
> - **One-tap add:** [`fdroid.link`](https://fdroid.link/#https://waddey.github.io/ko/fdroid/repo?fingerprint=FE1AEB96DD669392777C7BA7ACC6A564623F85D452F5B6A14D0A6690B3EE0AD1)

---

## Compatible Devices

Runs on any **Android 12+ (`API 31+`) ARM64** handheld, gaming phone, tablet, or Android TV box with automatic low-RAM tiering (`2 GB` to `16 GB+`) and landscape / reverse-landscape controller support (full list at [**waddey.github.io/ko/#devices**](https://waddey.github.io/ko/#devices)):

- **AYANEO:** Pocket Air Mini, Pocket Air, Pocket S, Pocket Micro, Pocket Micro Classic, Pocket DMG, Pocket EVO, Pocket ACE
- **Retroid:** Retroid Pocket 5, Retroid Pocket Mini, Retroid Pocket Flip 2, Retroid Pocket 4, Retroid Pocket 4 Pro
- **AYN:** AYN Odin 2, AYN Odin 2 Mini, AYN Odin 2 Portal
- **Anbernic:** RG556, RG557, RG Cube, RG406V, RG406H, RG405M, RG405V, RG505
- **Other Android 12+ Handhelds & Custom ROMs:** Razer Edge, Abxylute, KT-R1, ZPG A1 Unicorn, MANGMI, GammaOS / GammaOS Next / GammaOS Core, LineageOS 19+
- **Phones, Tablets & Telescopic / Bluetooth Controllers:** Samsung Galaxy, Google Pixel, OnePlus, Xiaomi / POCO, RedMagic, ASUS ROG Phone, Lenovo Legion Tab / Y700, Backbone One, GameSir G8 Galileo / G8+ / X2s / X3 Pro, Razer Kishi V2 / Ultra, EasySMX M15, 8BitDo Pro 2 / Ultimate / SN30 Pro, Xbox Wireless, DualSense
- **Needs a Custom Android 12+ ROM (LineageOS 19+ / GammaOS):** Retroid Pocket 3+, Retroid Pocket 2S, AYN Odin Pro, AYN Odin Lite, Logitech G Cloud, GPD XP+, Powkiddy X28 *(shipped with Android 10/11 stock firmware; `ko.` requires Android 12+)*

---

## Build Notes

```bash
# 1. Build native libretro host library (Rust 1.96 + Android NDK r27c)
export SLOT_VERSION=1.0.0
cargo +1.96 build --release --target aarch64-linux-android -p slot-android
llvm-strip --strip-unneeded target/aarch64-linux-android/release/libslot_android.so

# 2. Build & test signed Kotlin APK (JDK 17 + Gradle 8.9)
cd android
gradle :app:assembleRelease :app:testDebugUnitTest \
  --tests com.ef50.ko.ConsoleKeyEngineTest \
  --tests com.ef50.ko.DuplicateRomFinderTest \
  --tests com.ef50.ko.HeadingsTest \
  --tests com.ef50.ko.PlaytimeAndCollectionsTest \
  --tests com.ef50.ko.SlotUpdatePolicyTest
```

---

## Credits & Upstream Attribution

**`ko.`** (`com.ef50.ko`) is developed and maintained by **waddey** (GPL-3.0-or-later). Huge thanks to the upstream projects and authors whose work powers this frontend:

- **[Baggio94/slot-for-android](https://github.com/Baggio94/slot-for-android):** Android native libretro runtime, RetroAchievements integration, save sync, and tooling.
- **[Brandon Kowalski](https://github.com/BrandonKowalski/slot):** original **slot.** playshell.
- **[Markus (MarkusMaribu)](https://github.com/MarkusMaribu):** original artwork.
- **[Libretro Team & Core Authors](https://www.libretro.com/):** emulation cores (mGBA, gpSP, Gambatte, SameBoy, FCEUmm, Nestopia, Snes9x, bsnes, Genesis Plus GX, PicoDrive, Gearsystem, Beetle PCE / NGP / WonderSwan / Lynx, Stella 2014, FinalBurn Neo, Geolith, PokeMini, and Fake-08).
- **[Libretro Thumbnails](https://github.com/libretro-thumbnails):** retail box art catalog (`Named_Boxarts`).
- **[RetroAchievements](https://retroachievements.org/) & [rcheevos](https://github.com/RetroAchievements/rcheevos):** achievement tracking and offline badge caching.
- **Kotlin & Android Open Source Project (AOSP):** UI framework, input routing, and vector rendering.

---

## Disclaimer & Copyright Notice

- **No Games or BIOS Included:** **`ko.`** is strictly an open-source library frontend and emulation host interface for Android handhelds. It organizes, browses, and launches user-provided files using open-source libretro cores. It **does not include, bundle, host, link to, or distribute** any games, ROMs, system BIOS files, or copyrighted firmware. Users must provide their own legally obtained backups or homebrew software.
- **Showcase Imagery & Cover Art:** All game titles, box art, and cover images visible in screenshots are used strictly for illustrative, non-commercial purposes to demonstrate the **`ko.`** user interface, layout, and card scaling. Optional cover artwork is not bundled inside the APK and is fetched on demand from third-party community catalogs (Libretro Thumbnails).
- **Trademarks & Copyrights:** All game titles, character artwork, logos, system/platform names, handheld, phone, tablet, and controller/accessory brand names shown or referenced (including Nintendo®, Game Boy®, Game Boy Color®, Game Boy Advance®, NES®, SNES®, Sega®, Mega Drive®, Sega 32X®, Master System®, Game Gear®, PC Engine®, Neo Geo®, WonderSwan®, Atari 2600®, Atari Lynx®, Pokémon®, PlayStation®, DualSense®, Xbox®, Android™, Google Pixel™, AYANEO, Retroid, AYN, Anbernic, Logitech, Razer, GameSir, Backbone, 8BitDo, EasySMX, Samsung, OnePlus, Xiaomi, RedMagic, ASUS ROG, and Lenovo) are trademarks, registered trademarks, or copyrights of their respective owners.
- **No Affiliation & Takedown Contact:** **`ko.`** is an independent, non-commercial, open-source project provided "as is" without warranty of any kind (GPL-3.0-or-later) and is not affiliated with, sponsored by, or endorsed by any hardware manufacturer, game publisher, or rights holder. Rights holders requesting removal or changes to any showcase material may open an issue on [GitHub Issues](https://github.com/waddey/ko/issues) for prompt removal.
