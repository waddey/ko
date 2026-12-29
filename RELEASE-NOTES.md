## ko. v1.5.0-beta.2 (Beta, `com.ef50.ko`)

> **Beta Notice:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use the **Stable** channel (`v1.4.0`) for reliable daily play.

Adds live **Screen Size** (`INTEGER` / `ORIGINAL` / `STRETCH`) to the in-game pause menu, wraps the pause menu in a scrollable container, and improves Arcade (FBNeo) filename and BIOS handling.

### What's New
- **Pause Menu Screen Size:** Switch between `INTEGER`, `ORIGINAL` (Original Ratio), and `STRETCH` live from the in-game pause menu using Left/Right or tap/A (including GBA Stretch). Selection applies immediately and persists per game in `Config/video_mode.ini`.
- **Pause Menu Scroll Support:** Wrapped the pause menu list in a bounded `ScrollView` with auto-scroll to the focused row so nothing clips on smaller screens.
- **All 10 Languages:** Added `pause_screen_size` translations across English, Spanish, French, German, Portuguese, Italian, Japanese, Korean, Chinese, and Russian.
- **Clearer Beta Channel Notice:** Updated **Settings -> System -> Update Channel** text to note that Beta pre-releases are experimental and some functions or games may be broken.

### Arcade (FBNeo) Fixes & Notes
- **Lowercase ROM Alias:** FBNeo ROM aliases are now lowercased on Android's case-sensitive filesystem so uppercase or mixed-case zips (e.g., `SF2.zip`) match driver names.
- **Expanded BIOS Staging & Mirroring:** Added common FBNeo BIOS/device zips (`namco50`-`namco62`, `taitocchip`, `nmk004`, `acpsx`, `stvbios`, `neocd`, `neocdz`, `coleco`, `msx`, `channelf`, `spec128k`, `fdsbios`, `playch10`, `vsbios`, `nss`, `megaplay`, `megatech`, and more) to both `Systems.kt` and `BiosLibrary.kt`, and mirrored staged `.zip` BIOS files into `BIOS/fbneo/` with lowercase symlinks.
- **Safer Arcade Core Options:** Keeps `fbneo-neogeo-mode` at `DIPSWITCH` for general Arcade sets (so Neo Geo BIOS overrides do not break Arcade games) and sets `fbneo-samplerate = 48000`.
- **Known Romset Limitations:** FBNeo still requires **Non-Merged FBNeo romsets** with MAME shortnames (like `sf2.zip`). MAME-only 3D/CHD games, human-readable filenames, or Split clones missing parent files inside the archive will still report `Romset is unknown` or `Failed initializing driver`.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **FinalBurn Neo**, **Stella 2014**, **PicoDrive**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.
