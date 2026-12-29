## ko. v1.5.0-beta.11 (Beta, `com.ef50.ko`)

> **Beta Notice:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use the **Stable** channel (`v1.4.1`) for reliable daily play.

Fixes the **Scanning ROMs** and **Covers** pills clipping top-bar icons across all platform screens and fixes the **Scanning** badge staying visible after a scan finishes.

### What's Fixed
- **Clean Unclipped Top Bar:** Moved `Scanning`, `Covers`, and `Updating` progress pills out of the top bar into a compact floating status tray at the bottom-right corner of the game grid (`contentFrame`). Also added dynamic `sectionTitle` width capping so Wi-Fi, Bluetooth, Battery, Clock, Search, and Settings never get pushed off-screen.
- **No More Stuck "Scanning" / "Covers" Pills:** Always clears `scanBadge` on unchanged libraries, partial scans, cancellations, errors, OOM, and when `scansRunning` returns to `0`. Also clears `artBadge` on deferred or offline exits.

### Includes All `v1.5.0-beta.10` Features
- Seamless **Beta <-> Stable** channel switching, independent filters & procedural console frames for **Arcade**, **Atari 2600**, and **Sega 32X**, live Pause Menu **Filter / Frame** controls, global **Off** buttons, **Restart Game & Load Slot** fixes, **Check & Download Missing Cheats**, exact bottom bar height fix, **L2 / R2** A-Z letter jumping, **SELECT** Quick Search, **Arcade** full-height default, and **Screen Dim / Off** timers.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **Libretro Database**, **FinalBurn Neo**, **FBNeo-cheats**, **Stella 2014**, **PicoDrive**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.
