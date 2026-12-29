## ko. v1.5.0-beta.1 (Beta, `com.ef50.ko`)

Fixes the `v1.4.0-beta.1` black-screen bug on game launch and ships **Arcade (FBNeo full core)**, **Atari 2600 (Stella 2014)**, and **Sega 32X (PicoDrive)** cleanly on top of `v1.4.0`.

### Bug Fix
- **Fixed Game Launch Black Screen (`themes.rs`):** In `v1.4.0-beta.1`, adding `ARCADE`, `ATARI2600`, and `SEGA32X` to `MOSAIC_KEYS` without adding matching fallbacks in `crates/slot-ui/src/themes.rs` caused built-in themes to fail parsing and panic on the first GL frame. All 5 built-in themes now parse cleanly with 22/22 shelves and fallback mapping (`ARCADE -> NEOGEO`, `ATARI2600 -> LYNX`, `SEGA32X -> MD`).

### Included Features
- **3 New Classic Platforms (Lazy-Loaded on Launch)**
  - **Arcade (FinalBurn Neo full core)**: CPS1/CPS2/CPS3 and classic arcade boards via `.zip` sets in `arcade`, `fbneo`, `fba`, `mame`, `cps`, `cps1`, `cps2`, and `cps3` folders. Common arcade BIOS archives are staged to `BIOS/` and filtered out of game shelves.
  - **Atari 2600 (Stella 2014)**: `.a26` and Atari 2600 `.bin` ROMs inside `atari2600` or `2600` folders without affecting Mega Drive `.bin` detection.
  - **Sega 32X (PicoDrive)**: `.32x` ROMs using the bundled PicoDrive core.
- **All `v1.4.0` Improvements:** **Mono** & **Terminal** themes, **Language** switcher (System Default + English fallback + 10 languages), and upgraded **Stable / Beta** channel switching.

### Notes
- The full FinalBurn Neo arcade core adds CPS1/2/3 and multi-board arcade drivers, bringing this ARM64 APK to **~104.6 MB**. Both `v1.4.0` and `v1.5.0-beta.1` support downloading it directly in-app.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **FinalBurn Neo**, **Stella 2014**, **PicoDrive**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.
