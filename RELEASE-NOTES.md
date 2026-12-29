## ko. v1.5.0-beta.5 (Beta, `com.ef50.ko`)

> **Beta Notice:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use the **Stable** channel (`v1.4.0`) for reliable daily play.

Fixes a critical regression in `v1.5.0-beta.4` where every Arcade (FBNeo) game was falsely unlisted on launch.

### What's Fixed
- **Fixed False Arcade Unlisting:** FinalBurn Neo calls libretro `log_cb(level, "%s", msg)`, so checking the raw format pointer never matched `"[FBNeo] Driver successfully started"`. `ko.` now checks `retro_serialize_size() == 0` directly (FBNeo returns `0` whenever `nBurnDrvActive == -1` on unknown romsets, missing ROM/CRC mismatches, failed driver init, or not-working failures, and `> 0` for every working driver).
- **Cleared Stale Unlist Signals:** Cleared pending `UNLIST_GAME` state at the start of every `DirectLaunch` and matched the payload URI against `glLaunchUri` in Kotlin before unlisting.
- **Restoring Games Hidden by `v1.5.0-beta.4`:** Open **Settings -> Advanced -> Restore Hidden Games** once after updating to restore working Arcade titles that `v1.5.0-beta.4` mistakenly hid.

### Includes All `v1.5.0-beta.4` Features
- Fixed **Language** row truncation (`System (EN)`, capped single-line value pill).
- **Check Cheats** (`Settings -> Library`) and **Refresh Cheats** (Pause Menu row and `X` shortcut).
- Live Pause Menu **Cheats**, **Screen Size** (`INTEGER` / `ORIGINAL` / `STRETCH`), Save State **Slot 1** clipping fix, and expanded Arcade BIOS staging.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **FinalBurn Neo**, **Stella 2014**, **PicoDrive**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.
