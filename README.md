<p align="center"><img src=".github/resources/ko-dark.png" alt="ko. — Ultra-Lightweight Kotlin Console Frontend (1280×960)" width="100%"></p>

# ko. — Ultra-Lightweight Console Frontend

**A fast, pure-Kotlin console frontend for Android handhelds (`com.ef50.ko`), engineered from the ground up for ultra-low RAM, ultra-low CPU usage, and zero idle battery drain — with built-in libretro cores for 15 classic platforms.**

[![Download ko. v1.1.1](https://img.shields.io/badge/Stable-ko.%20v1.1.1%20(com.ef50.ko)-22C55E?style=for-the-badge&logo=android&logoColor=white)](https://github.com/waddey/ko/releases/download/v1.1.1/ko-1.1.1-arm64.apk)
[![Releases](https://img.shields.io/badge/Releases-GitHub-161920?style=for-the-badge&logo=github&logoColor=white)](https://github.com/waddey/ko/releases)

---

## Engineered for Ultra-Low RAM & Low CPU

Most Android console frontends keep an OpenGL scene running continuously in the background, eating hundreds of megabytes of RAM and draining battery even while you are just picking a game. **`ko.` takes the opposite approach:**

- **0 FPS Idle · 0 KB GLES on the Home Screen:** OpenGL ES stays completely shut off while you browse your library, search, or tweak settings. The native graphics pipeline wakes lazily *only* the moment you launch a game and shuts right back down on exit.
- **Zero Background Polling Loops:** Clock, battery, Wi-Fi, Bluetooth, and cover art progress indicators are 100% event-driven — no 100 ms ticker, no idle rumble thread, and all home monitors pause cleanly during gameplay.
- **Tiny Memory Footprint:** Built with pure Android/Kotlin Views (no Jetpack Compose overhead, no heavy animation frameworks) and a hard-capped **12 MB `RGB_565` thumbnail LRU cache** (≤ 280 px). On a 3 GB handheld with **3,537 games**, `ko.` idles at **~22.5 MB native heap** and **~123 MB total PSS**.
- **Automatic RAM Tiering:** Reads `/proc/meminfo` `MemTotal` at launch and tunes texture density automatically — **Ultra (`1.0×`)** ≤ 2.2 GiB, **Balanced (`4/3×`)** ≤ 3.5 GiB, and **Full** > 3.5 GiB — so 2–3 GB handhelds stay snappy without manual tweaking.
- **Leaner APK & Fast Pre-Warming:** Focused purely on fast, rock-solid 2D/classic cores (~15 MB smaller APK without heavy 3D assets), 900 ms debounced hover ROM pre-warming, and immediate cache release via `onTrimMemory()` / `onLowMemory()`.

| Metric (3,537 Games, 2.8 GiB RAM Handheld) | Heavy GL Frontend Baseline | **`ko.` Pure-Kotlin UI** | Reduction |
| --- | ---: | ---: | ---: |
| **Native Heap Allocation (Idle)** | 550.8 MB | **22.5 MB** | **−96%** |
| **Total PSS (Idle)** | 578.6 MB | **123.4 MB** | **−79%** |
| **Active GLES Memory (Home Screen)** | Active FBOs & Atlas | **0 KB (Off)** | **−100%** |
| **Idle Frame Rate / Polling** | Continuous / Timers | **0 FPS (Event-Driven)** | **Zero drain** |

---

## Screenshots

| Light Mode | AMOLED Black | 2-Pane Settings |
| :---: | :---: | :---: |
| <img src=".github/resources/ko-light.png" alt="ko. Light Mode" width="100%"> | <img src=".github/resources/ko-amoled.png" alt="ko. AMOLED Black" width="100%"> | <img src=".github/resources/ko-settings.png" alt="ko. 2-Pane Settings" width="100%"> |

---

## What's New in `ko. v1.1.1`

- **Search in Settings:** Press **`L2`**, **`SELECT`**, or tap the search icon in Settings to filter across all 7 categories (`Library`, `Platforms`, `Emulation`, `Controls & Keys`, `Display & UI`, `Advanced`, `System`) with instant category tags and full D-pad/controller navigation.
- **Per-Platform Cover Art Card Scaling:** Game card artwork stages now scale dynamically to each platform's natural cover aspect ratio — keeping **NES, Game Gear, and Mega Drive** at their crisp tall-box scale, tightening **GB / GBC / GBA / PCE / NGP / Pokémon mini** to balanced squares, fitting **SNES** to wide landscape boxes, and adapting cleanly to **Cartridge Labels** mode too.
- **Cleaner Platform Shelves:** Hides redundant platform labels beneath game titles while browsing a single platform tab, while keeping platform tags visible in **All Games**, **Recents**, **Favorites**, custom **Collections**, and **Search**.
- **Includes All `v1.1.0` & `v1.0.x` Highlights:** Retail **Box Covers** (default) with instant switch to **Cartridge Labels**, OS-independent `Choreographer` animations, sliding platform pill glide, Display & UI option pickers, Stable/Beta update channel, and live cover art progress.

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
| **Display & UI** | Theme (`Dark` / `AMOLED Black` / `Light`), Accent Color, Display & Icon Size (`85%–130%`), Grid Columns (`Auto` / `2–6`), Show Card Titles, Playtime Badges, Clock Format (`24h`/`12h`), Bottom Hints, Battery Mode, Wi-Fi & Bluetooth Icon toggles |
| **Advanced** | Duplicate Scan Mode (`Smart Title` / `Title + Exact SHA-1`), Region Priority, Remove Duplicate ROMs, Export/Restore Backup (`.zip`), Reset Playtime, Restore Hidden Games, Clear Thumbnail Cache, Automatic Low-RAM Tier |
| **System** | Check for Updates (live `%` progress bar), **Update Channel (`Stable` / `Beta`)**, Kid-Safe Mode, Sleep Timer & Bedtime Lock, RetroAchievements, Hardware & Compatibility Report, Version, Credits & Open Source |

---

## Controls (Default — Fully Remappable)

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
| **[`v1.1.1`](https://github.com/waddey/ko/releases/tag/v1.1.1)** *(Stable · Latest)* | [`ko-1.1.1-arm64.apk`](https://github.com/waddey/ko/releases/download/v1.1.1/ko-1.1.1-arm64.apk) · [`SHA256SUMS.txt`](https://github.com/waddey/ko/releases/download/v1.1.1/SHA256SUMS.txt) | See `SHA256SUMS.txt` | **Settings Search** (`L2`/`SELECT`), **per-platform cover card height scaling**, and cleaner platform-tab cards. |

> **System Requirements:** Android 12+ (`minSdk 31`), `arm64-v8a`, OpenGL ES 2.0+. Updates install seamlessly via **Settings → System → Check for Updates**.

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

- **[Baggio94/slot-for-android](https://github.com/Baggio94/slot-for-android)** — Android native libretro runtime, RetroAchievements integration, save sync, and tooling.
- **[Brandon Kowalski](https://github.com/BrandonKowalski/slot)** — original **slot.** playshell.
- **[Markus (MarkusMaribu)](https://github.com/MarkusMaribu)** — original artwork.
- **[Libretro Team & Core Authors](https://www.libretro.com/)** — emulation cores: mGBA, gpSP, Gambatte, SameBoy, FCEUmm, Nestopia, Snes9x, bsnes, Genesis Plus GX, PicoDrive, Gearsystem, Beetle PCE / NGP / WonderSwan / Lynx, FinalBurn Neo, Geolith, PokeMini, and Fake-08.
- **[Libretro Thumbnails](https://github.com/libretro-thumbnails)** — retail box art catalog (`Named_Boxarts`).
- **[RetroAchievements](https://retroachievements.org/) & [rcheevos](https://github.com/RetroAchievements/rcheevos)** — achievement tracking and offline badge caching.
- **Kotlin & Android Open Source Project (AOSP)** — UI framework, input routing, and vector rendering.
