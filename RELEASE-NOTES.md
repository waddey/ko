## ko. v1.1.2 (Stable — `com.ef50.ko`)

### What's New
- **Depth Shadows & Clearer Platform Separation**
  - Platform filter pills now use clean borderless fills, clearly separated from game cards by a subtle hairline divider and soft top/bottom shelf edge shadows so scrolled cards glide cleanly underneath.
  - Game cards and modal dialogs now cast real elevation shadows (with a subtle accent focus halo on AMOLED Black) so focused items lift distinctly off the screen.
- **Richer, Smoother Transitions (Still 0 FPS Idle)**
  - Spring (`easeOutBack`) active platform pill glide, directional title/count/grid slides with subtle scale, and card lift + elevation transitions on focus changes.
  - Async cover art cross-fade when loading off disk, press-to-play card dip, favorite star pop, directional Settings pane slides, status toast slide-in, and smooth scale/fade open & close animations for Settings, Key Mapper, Action Sheet, and Pause Menu.
  - All animations run through the OS-independent wall-clock `Choreographer` engine (`ConsoleAnim`), working seamlessly even when `animator_duration_scale = 0`.
- **Fresh Screenshots & Project Page**
  - Updated all `1280×960` screenshots directly from hardware and launched **[waddey.github.io/ko](https://waddey.github.io/ko/)** with a clear **Download APK** button.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.

### Verification
- Package ID: `com.ef50.ko`, App Label: `ko.`, `versionCode = 8`, `versionName = 1.1.2`, ABI: `arm64-v8a`
- Signed with `CN=slot-lowram, O=community, C=US` (`305cbbe5b913172971838f48abc5c69dee0ac35b1cb8b34161671d94ad5765db`)
- APK Size: `93,796,890` bytes (**89.45 MB**)
- APK SHA-256: `46e0bfc955109fb30e3ea0947c62ec068aca143bb46fa2c5ee4e298a6ebc27f9`
