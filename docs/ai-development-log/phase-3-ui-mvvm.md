# Phase 3 — UI Layer (MVVM) (`feat/ui-mvvm`)

Related Issue: `#3` — *UI layer implementation (MVVM architecture)*

---

### Entry 1 — App Launcher Icons, Splash Logo & Manifest Permissions

> [!NOTE] **Developer Prompt**
> Import the provided launcher icon (JPEG) and splash screen logo (PNG), set the application icon, and configure `AndroidManifest.xml` with all required permissions for the application, then commit the changes.

> [!TIP] **Agent Response**
> - Generated density-aware PNG assets from the provided artwork (preserving translucent multi-stop smoke & glow gradients): `drawable-xxxhdpi/ic_splash_logo.png` (`512x512`), adaptive `drawable-xxxhdpi/ic_launcher_foreground.png` (`432x432`), gradient `drawable/ic_launcher_background.xml`, and legacy/round `ic_launcher.png` & `ic_launcher_round.png` across `mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}`.
> - Removed the placeholder `drawable/ic_launcher_foreground.xml`.
> - Configured `AndroidManifest.xml` with `ACCESS_WIFI_STATE`, `BLUETOOTH` (`maxSdkVersion="30"`), `BLUETOOTH_CONNECT`, `WAKE_LOCK`, optional `android.hardware.microphone`, and `android:usesCleartextTraffic="true"` alongside existing network, audio, and camera permissions.
> - Verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (41/41 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `c1f0dae` — `feat(ui): add app launcher icons, splash logo, and manifest permissions`

---

### Entry 2 — Material 3 Selectable Light/Dark Themes & Fragment Splash Screen

> [!NOTE] **Developer Prompt**
> Configure Material Design 3 colors for 3 selectable Light/Dark themes (Cyberpunk Violet, Crimson Obsidian, Arctic Slate), implement the fragment-based splash screen matching the provided design inside a single `MainActivity` host, organize Fragments under `ui.fragment` and ViewModels under `ui.viewmodel`, and commit the changes.

> [!TIP] **Agent Response**
> - Defined exact Light and Dark hex color tokens for Cyberpunk Violet, Crimson Obsidian, and Arctic Slate in `res/values/colors.xml`, and configured `Theme.SmokeMeet.CyberpunkViolet`, `Theme.SmokeMeet.CrimsonObsidian`, and `Theme.SmokeMeet.ArcticSlate` in `res/values/themes.xml` and `res/values-night/themes.xml`.
> - Converted `activity_main.xml` and `MainActivity` into a single-activity `FragmentContainerView` host loading `SplashFragment` and listening for `splash_completed`.
> - Implemented `fragment_splash.xml`, `ic_verified_user.xml`, `SplashFragment` (under `ui.fragment` with ViewBinding and entrance animations), and `SplashViewModel` (under `ui.viewmodel` warming up `WebRtcClient.initialize()` with a 1,400 ms minimum display).
> - Verified `./gradlew lintDebug assembleDebug` passed.

**Resulting Commit:** `5e87f0e` — `feat(ui): configure 3 Material 3 light/dark themes and implement SplashFragment`

