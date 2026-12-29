## ko. v1.5.0-beta.8 (Beta, `com.ef50.ko`)

> **Beta Notice:** Beta builds are experimental test releases. Some functions, cores, or games may be incomplete or broken. Use the **Stable** channel (`v1.4.0`) for reliable daily play.

Fixes **Restart Game (Fresh Boot)** and **Load Slot** returning to the home screen instead of relaunching the game.

### What's Fixed
- **Restart Game & Load Slot Relaunch Handoff:** Previously, `onRestartGame` and `onLoadSlot` scheduled a 450 ms relaunch timer after `nativeExitGame()`, which completed in ~85 ms and triggered `returnToConsoleUi()`, cancelling the relaunch and dropping back to Home. `returnToConsoleUi()` now consumes a `PendingRelaunch` handoff seamlessly over black with no home-screen flash.
- **Load Slot State Preservation:** Deferred `SaveSlotManager.stageSlotForLoad()` until after `nativeExitGame()` and `drainPendingSaveFlush()` complete so exiting gameplay never overwrites the staged slot state.
- **Load Slot with Auto-Resume OFF:** Added `forceLoadState` to `launchGameFromConsoleUi()` so loading a manual slot works even when Auto Save & Resume State is disabled.

### Includes All `v1.5.0-beta.7` Features
- **Check & Download Missing Cheats** (`Settings -> Library -> Check Cheats`) and Pause Menu refresh fallback.
- Exact bottom legend bar height fix, **L2 / R2** A-Z letter jumping, **SELECT** Quick Search, **Arcade** full-height default, and **Screen Dim / Off** timers.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **Libretro Database**, **FinalBurn Neo**, **FBNeo-cheats**, **Stella 2014**, **PicoDrive**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.
