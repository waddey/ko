## ko. v1.1.0 (Stable — `com.ef50.ko`)

### What's New
- **Full Retail Box Covers (Default) + Choice (`Box Covers` / `Cartridge Labels`)**
  - Added **`BoxCoverFetcher`** & pure-JVM **`BoxCoverMatcher`** powered by **Libretro Thumbnails** (`Named_Boxarts`) across all 14 non-PICO-8 classic platforms (`GBA`, `GB`, `GBC`, `NES`, `SNES`, `MD`, `SMS`, `GG`, `NGP`, `WS`, `LYNX`, `POKEMINI`, `PCE`, `NEOGEO`).
  - Uses cached single-call GitHub tree indexes (`cacheDir/box-art-index/`, 14-day TTL) with direct raw fallback, smart region/title/Neo Geo matching, 480 px PNG downscaling, persistent miss caching (`.misses.tsv`), and live top-bar `Covers X/Y` progress.
  - Stored separately in `BoxCovers/` so switching between **`Box Covers`** and **`Cartridge Labels`** in **Settings → Display & UI → Cover Art Style** is instant, with seamless fallback to existing cartridge labels while box covers download.
- **Repository Cleanup**
  - Removed legacy unused `branding/slot-for-android/`, `docs/`, and `AGENTS.md`, and updated GitHub issue templates for **`ko.`**.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.

### Verification
- Package ID: `com.ef50.ko`, App Label: `ko.`, `versionCode = 6`, `versionName = 1.1.0`, ABI: `arm64-v8a`
- Signed with `CN=slot-lowram, O=community, C=US` (`305cbbe5b913172971838f48abc5c69dee0ac35b1cb8b34161671d94ad5765db`)
- APK Size: `93,780,506` bytes (**89.44 MB**)
- APK SHA-256: `d6aad9204e5553baee5994e041fa6d6e7d15fcf2eb727cf49c122604fa47daf4`
