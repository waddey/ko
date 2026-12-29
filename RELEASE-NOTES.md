## ko. v1.4.0-beta.1 (Beta, `com.ef50.ko`)

This is the first **Beta channel** pre-release for **ko.** Users on the **Stable** channel and F-Droid remain on `v1.3.0`.

### What's New
- **Seamless Stable / Beta Channel Switching**
  - Choose **Stable** or **Beta** from a clean picker in **Settings → System → Update Channel**.
  - Switching persists immediately, clears cached update metadata, and checks the selected channel right away (including queued re-checks if you switch while a check is already running).
  - When running a Beta build on the **Stable** channel, **Settings → System** clearly shows the latest Stable version with a one-tap link to view it, and auto-updates as soon as the next Stable release ships.
- **3 New Classic Platforms (Lazy-Loaded, Same Home Speed & RAM)**
  - **Arcade (FinalBurn Neo full core)**: Supports CPS1/CPS2/CPS3 and classic arcade boards via `.zip` sets in `arcade`, `fbneo`, `fba`, `mame`, `cps`, `cps1`, `cps2`, and `cps3` folders. Common arcade BIOS archives (`neogeo.zip`, `aes.zip`, `pgm.zip`, `qsound.zip`, `qsound_hle.zip`, `skns.zip`, and more) are staged to `BIOS/` and filtered out of game shelves.
  - **Atari 2600 (Stella 2014)**: Supports `.a26` and Atari 2600 `.bin` files placed inside `atari2600` or `2600` folders without affecting Mega Drive `.bin` detection.
  - **Sega 32X (PicoDrive)**: Supports `.32x` ROMs using the bundled PicoDrive core.
  - All cores stay lazy-loaded via `dlopen` only when launching a game, keeping the home screen at `0 FPS` idle and `0 KB` GLES.
- **2 New Themes**
  - **Mono**: Crisp high-contrast grayscale monochrome palette.
  - **Terminal**: Deep phosphor green CRT terminal palette with subtle green focus glow.
- **Language Switching (System Default + English Fallback)**
  - Added **Language** in **Settings → Display & UI** with instant live UI refresh (no restart needed).
  - Follows your Android system language by default and falls back cleanly to English if a language is not yet included.
  - Supports **English**, **Español**, **Français**, **Deutsch**, **Português**, **Italiano**, **日本語**, **한국어**, **中文 (简体)**, and **Русский**.
- **Cover Art & Icons**
  - Added Libretro Thumbnails box art lookup for `FBNeo_-_Arcade_Games`, `Atari_-_2600`, and `Sega_-_32X`, plus new geometric SVG icons and aspect-scaled cards.

### Notes
- The full FinalBurn Neo arcade core adds CPS1/2/3 and multi-board arcade drivers, bringing this ARM64 APK to **104.56 MB** (vs 89.59 MB for `v1.3.0`'s Neo Geo-only core). Both `v1.3.0` (`150 MB` limit) and `v1.4.0-beta.1` (`200 MB` limit) support downloading it directly in-app.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **FinalBurn Neo**, **Stella 2014**, **PicoDrive**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.

### Verification
- Package ID: `com.ef50.ko`, App Label: `ko.`, `versionCode = 12`, `versionName = 1.4.0-beta.1`, ABI: `arm64-v8a`
- Signed with `CN=slot-lowram, O=community, C=US` (`305cbbe5b913172971838f48abc5c69dee0ac35b1cb8b34161671d94ad5765db`)
- APK Size: `109,636,431` bytes (**104.56 MB**)
- APK SHA-256: `638969fe096ef139bffd5339e3b926e324dc53e23ffd06ca64431db689a7e277`
