## ko. v1.1.3 (Stable, `com.ef50.ko`)

### What's New
- **Submit GitHub Issues (In-App & Web)**
  - Added **Settings → System → Report Bug / Feature Request** with a Bug Report / Feature Request selector, title and details fields, and automatic non-personal device diagnostics (`ko.` version, Android/API level, device model, SoC, GPU/OpenGL ES, RAM tier, theme, cover style, and controller profile).
  - Opens a pre-filled GitHub issue directly on `waddey/ko` using proper percent-encoding and safe URL length truncation, with a **Copy Report & Link** fallback if no browser is installed.
  - Added a matching **Report a bug or request a feature** form on **[waddey.github.io/ko](https://waddey.github.io/ko/#issues)**.
- **Tests**
  - Added `IssueReportHelperTest` covering bug/feature labels, percent-encoding, diagnostics formatting, and safe truncation.

### Credits
Built by **waddey** (GPL-3.0-or-later). Credits to **Baggio94** (`slot-for-android`), **Brandon Kowalski** (original `slot.`), **Markus (MarkusMaribu)** (original artwork), **Libretro Team**, **Libretro Thumbnails**, **RetroAchievements / rcheevos**, and **Kotlin / AOSP**.

### Verification
- Package ID: `com.ef50.ko`, App Label: `ko.`, `versionCode = 9`, `versionName = 1.1.3`, ABI: `arm64-v8a`
- Signed with `CN=slot-lowram, O=community, C=US` (`305cbbe5b913172971838f48abc5c69dee0ac35b1cb8b34161671d94ad5765db`)
- APK Size: `93,813,274` bytes (**89.47 MB**)
- APK SHA-256: `dd2340f642631abc3396862b4232bb357397ff740f39dcc38f58849885a03837`
