## ko. v1.5.0-beta.3 (Beta, `com.ef50.ko`)

> **Beta Notice:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use the **Stable** channel (`v1.4.0`) for reliable daily play.

Fixes **Save State Slot 1** clipping in the pause menu and restores live **Cheats** inside the modern in-game pause menu.

### What's New
- **Fixed Save State Slot 1 Clipping:** The pause menu `ScrollView` now resets to the top when opening Save States, Cheats, or the main pause menu, and only scrolls when the focused row leaves view. Slot 1 is always visible.
- **Live Pause Menu Cheats:** Added **Cheats** right below **Save States** in the modern in-game pause menu, wired to the native Rust cheat engine via JNI (`nativeListCheatsJson`, `nativeToggleCheat`, `nativeClearCheats`).
  - Supports built-in libretro-database `.cht.z` packs, FinalBurn Neo `.ini` option cheats, and user `CustomCheats/<system>/*.cht` files.
  - Switch cheat files with `L1`/`R1` (or tap), jump 6 rows with `L2`/`R2`, toggle with `A`/tap, and turn all cheats off with `Y` or **Disable All Cheats**.
  - Added `pause_cheats` translations across all 10 supported languages.
- **Includes All `v1.5.0-beta.2` Features:** Live pause menu **Screen Size** (`INTEGER` / `ORIGINAL` / `STRETCH`), scrollable pause menu, lowercase FBNeo ROM aliases, expanded Arcade BIOS staging, and clearer Beta channel warnings.

### Arcade (FBNeo) Missing Files Note
If FBNeo shows `"This game is known but one of your romsets is missing files for THIS VERSION of FBNeo"`:
- Place required BIOS archives in your ROM folder (most commonly `qsound_hle.zip` for CPS1/CPS2 games like Street Fighter / Marvel vs Capcom / Cadillacs & Dinosaurs, and `neogeo.zip` for Neo Geo), then run **Settings -> Library -> Refresh Library** so they are staged into `BIOS/`.
- Use **FBNeo v1.0.0.3 Non-Merged** romsets rather than older MAME 2003 / FBA / Split sets.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **FinalBurn Neo**, **Stella 2014**, **PicoDrive**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.
