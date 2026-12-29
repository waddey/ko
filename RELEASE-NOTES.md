## ko. v1.5.0-beta.9 (Beta, `com.ef50.ko`)

> **Beta Notice:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use the **Stable** channel (`v1.4.0`) for reliable daily play.

Adds independent **CRT/LCD Filters (Shaders)**, **Console Frames (Bezels)**, and **Frame Blending** for **Arcade**, **Atari 2600**, and **Sega 32X**, plus effortless **Off** controls both live in the In-Game Pause Menu and globally in Settings.

### What's New
- **Independent Filters & Blending:** Fixed **Arcade**, **Atari 2600**, and **Sega 32X** ignoring Platform Display changes because Rust previously aliased them to Neo Geo, NES, and Mega Drive. All 18 platforms now store independent shader, bezel, and blending settings (with `serde` defaults so existing configs stay intact).
- **Procedural Console Frames (Zero Extra PNG Bloat):**
  - **Arcade:** Dark cabinet bezel with cyan/magenta accent stripes, amber LED, and `ARCADE` badge (also shown beside vertical Arcade games on 4:3 screens like `1280x960`), plus optional **Neo Geo** frame.
  - **Atari 2600:** Classic dark chassis with walnut woodgrain bands, orange accent trim, and `2600` badge.
  - **Sega 32X:** Matte charcoal with Sega grid, crimson/silver trim, power bar, and `32X` badge, plus optional **Genesis Classic**, **Genesis**, and **Mega Drive** frames.
- **Live Pause Menu Controls:** Added **Filter (Shader)** and **Frame (Bezel)** directly under **Screen Size** in the Pause Menu (all 10 UI languages), updating live without restarting the game via `nativeReloadDisplay()`. `Off` is always the first option.
- **Global Off & Reset Actions:** **Settings -> Platform Display** now displays both Filter and Frame per console and adds one-tap **Turn All Filters Off**, **Turn All Frames Off**, and **Reset All Display Defaults** buttons.

### Includes All `v1.5.0-beta.8` Fixes
- **Restart Game (Fresh Boot)** & **Load Slot** seamless relaunch handoff, **Check & Download Missing Cheats**, exact bottom legend bar height fix, **L2 / R2** A-Z letter jumping, **SELECT** Quick Search, **Arcade** full-height default, and **Screen Dim / Off** timers.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **Libretro Database**, **FinalBurn Neo**, **FBNeo-cheats**, **Stella 2014**, **PicoDrive**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.
