# Changelog — ko.

Standalone pure-Kotlin console frontend for Android handhelds (`com.ef50.ko`), engineered for ultra-low RAM, ultra-low CPU usage, and zero idle battery drain.

## v1.1.0 — 27 December 2026
- Added retail **Box Covers** support (`BoxCoverFetcher` / `BoxCoverMatcher` powered by **Libretro Thumbnails** `Named_Boxarts`) across all 14 non-PICO-8 classic platforms with cached per-repo indexes, smart title/region matching, 480 px downscaling, and live progress reporting.
- Added **Cover Art Style** picker (**Box Covers** default / **Cartridge Labels**) in **Settings → Display & UI**, keeping `BoxCovers/` and `Labels/` stored separately so switching is instant with graceful fallback.

## v1.0.2 — 27 December 2026
- Added OS-independent wall-clock `Choreographer` animator (`ConsoleAnim`, 0 CPU / 0 FPS idle) so animations run smoothly even when handheld firmware (e.g. GammaOS Lite) sets Android's global `animator_duration_scale` to `0`.
- Added **UI Animations** speed picker (`Smooth` / `Fast` / `Off`) in **Settings → Display & UI**.

## v1.0.1 — 27 December 2026
- Added sliding platform pill animation (interpolating position, width, and centered scroll) across the platform strip.
- Added smooth hardware-composited transitions for platform grid/header switches, search bar, `R2` Letter-Jump HUD pill, focused card scale/lift, Settings categories, Key Mapper tabs, and overlay fade/pop-ins.
- Replaced blind click-to-cycle toggling in **Settings → Display & UI** with selectable option-picker modals (including live color swatches for **Accent Color**).

## v1.0.0 — 27 December 2026
- First stable standalone release of **`ko.`** (`com.ef50.ko`, 15 built-in classic platforms, lean ~89.4 MB APK).
- Fixed double A/B swap in Settings and Game Options menus.
- Fixed live cover art progress badge (`Covers X/Y` / `✓ N covers added`) so interrupted passes and retry pauses clear cleanly instead of sticking.
- Fixed Extra / Quick Key (AyaSpace) Kid-Safe Mode guard, menu toggling, and multi-trigger matching in modal dialogs.
- Fixed Key Mapper D-Pad Up/Down navigation on row 0 and swapped-Back exit on the Test Buttons tab.
- Updated modal dialog bottom legends to reflect the active controller profile (`A`/`B` or `✕`/`○`) and A/B swap state.
- Added **Stable / Beta** update channel selector in **Settings → System**.
- Fixed the `"All"` platform header to display **`All Games`**.

## Credits & Upstream Foundations
Built by **waddey** (GPL-3.0-or-later). Built upon upstream work by **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.` playshell), **Markus (MarkusMaribu)** (original artwork), **Libretro Team & Core Authors**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.
