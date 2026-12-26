## ko. v1.0.2 (Minor Fix — `com.ef50.ko`)

### What's Fixed
- **Animations Now Work With OS Animation Scale = `0`:** Custom handheld firmware (such as GammaOS Next Lite) sets Android's global `animator_duration_scale`, `transition_animation_scale`, and `window_animation_scale` to `0`, causing standard `ValueAnimator` / `view.animate()` calls to complete in `0 ms`.
- Added **`ConsoleAnim`**, a lightweight wall-clock `Choreographer` animator (`0 CPU / 0 FPS` idle) that powers:
  - Sliding platform pill glide (position, width & centered scroll)
  - Directional platform grid & header transitions
  - Collapsible Search bar slide/fade & `R2` Letter-Jump HUD pop-in
  - Focused card scale & lift (`1.035×`, `-3 dp`)
  - Settings category transitions, Key Mapper tab transitions, and overlay fade/pop-ins
- **New `UI Animations` Setting:** Pick **Smooth** (`1.0×`), **Fast** (`0.55×`), or **Off** (`Instant`) under **Settings → Display & UI**.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.

### Verification
- Package ID: `com.ef50.ko`, App Label: `ko.`, `versionCode = 5`, `versionName = 1.0.2`, ABI: `arm64-v8a`
- Signed with `CN=slot-lowram, O=community, C=US` (`305cbbe5b913172971838f48abc5c69dee0ac35b1cb8b34161671d94ad5765db`)
- APK Size: `93,751,834` bytes (**89.41 MB**)
- APK SHA-256: `14009ed57a576244178beecf81ae279e66e0d24a30156397b6993d9174c30691`
