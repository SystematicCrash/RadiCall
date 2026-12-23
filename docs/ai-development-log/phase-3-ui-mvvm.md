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

---

### Entry 3 — Deduplicate Camera Capturer Lookup & Clean Up `CallRemoteServiceImpl` Null Checks

> [!NOTE] **Developer Prompt**
> Keep the removal of unnecessary null checks on `@NotNull` DTO fields in `CallRemoteServiceImpl`, resolve the `TODO` items in `NativeLocalMediaSession` to deduplicate the front/back camera capturer loops, and commit the changes.

> [!TIP] **Agent Response**
> - Extracted `findCameraCapturer(CameraEnumerator, String[], boolean frontFacing)` in `NativeLocalMediaSession` to remove the duplicated front/back camera loops and resolved the `TODO` comments.
> - Updated `onOffer` and `onAnswer` in `CallRemoteServiceImpl` to compare via `activeCallId.equals(dto.callId())` after checking `activeCallId == null`, preserving clean DTO handling without redundant `@NotNull` field checks while still guarding against malformed `{}` payloads.
> - Verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (41/41 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `c91ec1a` — `refactor(remote): deduplicate camera capturer lookup and clean up CallRemoteServiceImpl null checks`

---

### Entry 4 — Lombok Boilerplate Cleanup & Inline `WebRtcMediaManager`

> [!NOTE] **Developer Prompt**
> Scan the codebase for remaining getter, setter, and constructor boilerplate and replace it with Lombok annotations, inline the `WebRtcMediaManager` pass-through wrapper into `WebRtcClient`, and commit all working tree changes (including `SplashViewModel` updates).

> [!TIP] **Agent Response**
> - Applied Lombok annotations (`@Getter`, `@Setter`, `@Accessors(chain = true)`, `@AllArgsConstructor`, `@RequiredArgsConstructor`, `@NonNull`) across `WebRtcConfig`, `NativeLocalMediaSession`, `NativeRtcPeerConnection`, `IceNegotiator`, `SdpNegotiator`, and `PeerConnectionObserver`.
> - Inlined `LocalMediaSession` management (`startLocalMedia`, `stopLocalMedia`, `setMicrophoneEnabled`, `setCameraEnabled`, `switchCamera`) directly into `WebRtcClient` and deleted `WebRtcMediaManager`.
> - Included the working-tree updates to `SplashViewModel` and `Entry 3` in `docs/ai-development-log/phase-3-ui-mvvm.md`.
> - Verified `./gradlew clean testDebugUnitTest lintDebug assembleDebug` passed (41/41 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `9c5fbd9` — `refactor(webrtc): adopt Lombok annotations, inline WebRtcMediaManager, and update SplashViewModel`

---

### Entry 5 — Direct `org.webrtc.PeerConnection` Usage, Mockito Tests & WebRTC TODO Cleanup

> [!NOTE] **Developer Prompt**
> Remove the custom `RtcPeerConnection` and `WebRtcBackend` wrappers by using `org.webrtc.PeerConnection` directly with Mockito in unit tests, and resolve all remaining `TODO` items (extract `WebRtcListener`, convert `SdpObserverAdapter` to an interface with `default` methods, decompose `LocalMediaSession.create`, and adopt `forEach`/streams and single-line `if` statements), then commit the changes.

> [!TIP] **Agent Response**
> - Added `org.mockito:mockito-core:5.14.2` (`testImplementation`) in `gradle/libs.versions.toml` and `app/build.gradle`, and rewrote `WebRtcClientTest` to mock `PeerConnectionFactory`, `PeerConnection`, and `LocalMediaSession`.
> - Deleted `RtcPeerConnection`, `NativeRtcPeerConnection`, `WebRtcBackend`, `NativeWebRtcBackend`, and `NativeLocalMediaSession`, updating `WebRtcClient`, `SdpNegotiator`, `IceNegotiator`, and `LocalMediaSession` to use `org.webrtc.PeerConnection` directly.
> - Extracted `WebRtcClient.Listener` to `WebRtcListener`, converted `SdpObserverAdapter` to an interface with `default` no-op methods, decomposed `LocalMediaSession.create` into `createAudio` and `createVideo`, and updated listener/candidate loops and short conditionals in `IceNegotiator`, `SdpNegotiator`, `PeerConnectionObserver`, and `LocalMediaSession` to use `forEach` and single-line `if` statements.
> - Verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (41/41 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `ea19c0d` — `refactor(webrtc): use org.webrtc.PeerConnection directly with Mockito tests and resolve TODOs`

---

### Entry 6 — Registration Flow & SharedPreferences Routing

> [!NOTE] **Developer Prompt**
> Check if the user is registered in `SharedPreferences` before replacing the splash screen with the next fragment, redirect to a registration fragment matching the provided HTML/Material 3 design if unregistered, and save the registered user in `SharedPreferences`.

> [!TIP] **Agent Response**
> - Added `UserPreferences` (`data.local.preferences`) as a `@Singleton` Hilt-managed `SharedPreferences` wrapper (`smokemeet_user_prefs`) storing `user_id` and `display_name`, with `isRegistered()`, `getUserId()`, `getDisplayName()`, `saveUser(UUID, String)`, and `clear()`.
> - Created `RegistrationFragment`, `RegistrationViewModel`, and `fragment_registration.xml` matching the provided Material 3 design (brand header, display name validation up to 40 characters, full-width pill CTA, and encrypted footer), plus a placeholder `HomeFragment` (`fragment_home.xml`).
> - Updated `SplashViewModel`, `SplashFragment`, and `MainActivity` to check `UserPreferences.isRegistered()` on splash completion and route to `HomeFragment` when registered or `RegistrationFragment` when unregistered.
> - Added unit tests in `UserPreferencesTest` and verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (43/43 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `5cc29a2` — `feat(ui): add UserPreferences, RegistrationFragment, and splash registration routing`

---

### Entry 7 — Rename Project & Package from `SmokeMeet` to `ChemiCall`

> [!NOTE] **Developer Prompt**
> Completely replace `SmokeMeet` with `ChemiCall` across the codebase, package structure, resources, and configuration (leaving repository renaming to the developer), after committing the previous registration changes first.

> [!TIP] **Agent Response**
> - Committed the prior registration flow and `UserPreferences` changes as `5cc29a2` before starting the rename.
> - Moved Java `main`, `test`, and `androidTest` sources from `com.smokemeet.app` to `com.chemicall.app`, renamed `SmokeMeetApplication` to `ChemiCallApplication` and `SmokeMeetDatabase` to `ChemiCallDatabase` (including `chemicall.db` and `app/schemas/`), and updated `UserPreferences` (`chemicall_user_prefs`), themes (`Theme.ChemiCall`), `strings.xml`, `AndroidManifest.xml`, `app/build.gradle`, `settings.gradle`, `app/proguard-rules.pro`, `README.md`, and `AGENTS.md`.
> - Fixed a stray syntax typo in `RegistrationFragment.java` and verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (43/43 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `bafc8ed` — `refactor: rename project and package from SmokeMeet to ChemiCall`

---

### Entry 8 — Fragment Transitions, Rename to `RadiCall` & Branding Assets

> [!NOTE] **Developer Prompt**
> Add smooth fragment transition animations between `SplashFragment` and the next screen, rename the project and codebase from `ChemiCall` to `RadiCall`, update the splash banner and launcher icons with the provided assets, and commit the changes.

> [!TIP] **Agent Response**
> - Added custom Material-style fragment transition animations (`fragment_enter.xml`, `fragment_exit.xml`, `fragment_pop_enter.xml`, `fragment_pop_exit.xml`) and updated `MainActivity.navigateTo` to use `setReorderingAllowed(true)` and `setCustomAnimations(...)`.
> - Renamed packages and sources from `com.chemicall.app` to `com.radicall.app`, `ChemiCallApplication` to `RadiCallApplication`, `ChemiCallDatabase` to `RadiCallDatabase` (`radicall.db` and `app/schemas/`), `UserPreferences` (`radicall_user_prefs`), themes (`Theme.RadiCall`), `strings.xml`, `AndroidManifest.xml`, `app/build.gradle`, `settings.gradle`, `app/proguard-rules.pro`, `README.md`, and `AGENTS.md`.
> - Updated `ic_splash_logo.png`, `ic_launcher_background.xml` (`#090E22`), `ic_launcher_foreground.png`, and `mipmap-*` `ic_launcher.png` / `ic_launcher_round.png` from the uploaded banner and icon assets, and verified `./gradlew clean testDebugUnitTest lintDebug assembleDebug` passed (43/43 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `cd5d55b` — `refactor: rename project to RadiCall, update branding assets, and add fragment transitions`

---

### Entry 9 — `RegistrationFragment` TODO Cleanup

> [!NOTE] **Developer Prompt**
> Resolve remaining `TODO` items in the codebase and commit them separately.

> [!TIP] **Agent Response**
> - Extracted `onContinueClicked`, `onDisplayNameEditorAction`, and `renderValidationError` in `RegistrationFragment.java`, replacing inline lambdas with method references (`this::onContinueClicked`, `this::onDisplayNameEditorAction`, `this::renderValidationError`).
> - Verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (43/43 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `8317c63` — `refactor(ui): resolve TODOs in RegistrationFragment with method references`

---

### Entry 10 — Profile Photo Screen, User `image` Field & TODO Cleanup

> [!NOTE] **Developer Prompt**
> Implement the profile photo selection screen after registration, add the `image` field to `User`, `UserEntity`, `RegisterRequest`, `UserDto`, `UserRemoteService`, and `UserPreferences`, resolve remaining `TODO` items in `MainActivity` and `ProfilePhotoFragment`, and commit the changes.

> [!TIP] **Agent Response**
> - Added `@Nullable String image` to `User`, `UserEntity` (`RadiCallDatabase` bumped to `version = 2`), `RegisterRequest`, `UserDto`, `UserRemoteService`/`UserRemoteServiceImpl`, and `UserPreferences`.
> - Created `ProfilePhotoFragment`, `ProfilePhotoViewModel`, `fragment_profile_photo.xml`, and vector icons supporting Gallery (`PickVisualMedia`), Camera (`TakePicturePreview` with runtime `CAMERA` permission check), Skip, and Back navigation (`RegistrationFragment` → `ProfilePhotoFragment` → `HomeFragment`).
> - Resolved `TODO`s by extracting `registerFragmentResultListener` in `MainActivity` and replacing the deprecated `MediaStore.Images.Media.getBitmap` fallback in `ProfilePhotoFragment` with `BitmapFactory.decodeStream`.
> - Updated unit tests (`RemoteDtosTest`, `LocalMappersAndConvertersTest`, `UserPreferencesTest`, `UserRepositoryImplTest`, `CallRemoteServiceImplTest`) and verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (43/43 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `5e9a178` — `feat(ui): add ProfilePhotoFragment, user image field, and resolve TODOs`

---

### Entry 11 — Home People Directory & Window Insets Fix

> [!NOTE] **Developer Prompt**
> Implement the `HomeFragment` People directory screen matching the provided Material 3 design, wire Socket.IO connection and `REGISTER` emission on launch/refresh, and fix the extra bottom padding below `BottomNavigationView` on real Android devices.

> [!TIP] **Agent Response**
> - Implemented `HomeFragment`, `HomeViewModel`, `UserDirectoryAdapter`, `AvatarUtils`, `fragment_home.xml`, `item_user.xml`, and `menu_home_nav.xml` with top app bar, live search filtering, online-first sorting, cached Room directory fallback, and `UserRemoteService.registerUser(...)` on session start/refresh.
> - Fixed double bottom window insets on `BottomNavigationView` by returning `WindowInsetsCompat.CONSUMED` in `MainActivity.java`.
> - Added `AvatarUtilsTest` and `HomeViewModelTest` and verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (46/46 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `08873ec` — `feat(ui): implement HomeFragment people directory and fix bottom bar insets`

---

### Entry 12 — Signaling Server Configuration & OpenAPI Compatibility Validation

> [!NOTE] **Developer Prompt**
> Commit the previous changes and add a signaling server URL configuration screen after `ProfilePhotoFragment` that guides the user to enter a compatible RadiCall signaling server URL and validates the server's `/health` and `/openapi.json` documentation against the RadiCall signaling protocol.

> [!TIP] **Agent Response**
> - Implemented `SignalingServerValidator` (`remote.validation`) to normalize `http`/`https`/`ws`/`wss` URLs, check `GET /health` (`status == "OK"`), and validate `GET /openapi.json` against the RadiCall signaling OpenAPI contract (required paths, 15 component schemas, `/socket.io` endpoint, and all 14 Socket.IO events).
> - Extended `UserPreferences` with `getSignalingUrl()` / `saveSignalingUrl(String)` and updated `HomeViewModel` to connect to the saved signaling URL.
> - Created `SignalingServerFragment`, `SignalingServerViewModel`, and `fragment_signaling_server.xml` with **Test connection** and **Connect & continue** actions, and wired `ProfilePhotoFragment` → `SignalingServerFragment` → `HomeFragment` in `MainActivity` (plus returning-user fallback in `SplashViewModel`/`SplashFragment`).
> - Added `SignalingServerValidatorTest` and updated `UserPreferencesTest`, verifying `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (50/50 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `d8a6903` — `feat(ui): add SignalingServerFragment with OpenAPI compatibility validation`

---

### Entry 13 — Signaling Server UI Polish & Empty-Input Guard

> [!NOTE] **Developer Prompt**
> Fix the layout jump caused by `helperText` conflicting with error messages on `SignalingServerFragment`, render `signaling_verified_status` in green, avoid showing `signaling_testing_status` when the input is empty, and commit the changes.

> [!TIP] **Agent Response**
> - Cleared `tilSignalingUrl.setHelperText(null)` while showing an error in `SignalingServerFragment` and changed `tvValidationStatus` to `View.INVISIBLE` when idle/error to eliminate vertical layout shifts.
> - Added `status_success` in `values/colors.xml` (`#15803D`) and `values-night/colors.xml` (`#4ADE80`) and applied it to `tvValidationStatus` on `Status.VERIFIED`.
> - Updated `SignalingServerViewModel.validate` to reject empty/invalid URLs synchronously before entering `Status.VALIDATING`, and verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (50/50 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `134c4d4` — `fix(ui): prevent layout jump, style verified status green, and skip validating empty URLs`

---

### Entry 14 — Call History Date-Range Filtering

> [!NOTE] **Developer Prompt**
> Add date-range filtering support to call history persistence and repository layers.

> [!TIP] **Agent Response**
> - Added `findByDateRange(long fromMillis, long toMillis)` in `CallSessionDao` and `getCallHistoryByDateRange(long fromMillis, long toMillis)` in `CallSessionRepository` / `CallSessionRepositoryImpl` with `fromMillis <= toMillis` validation.
> - Added `dateRangeFilteringRespectsInclusiveBoundsAndValidation` in `CallSessionRepositoryImplTest` and updated `CallRemoteServiceImplTest`, verifying `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (51/51 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `3a8d0f5` — `feat(calls): add date-range filtering to CallSessionDao and CallSessionRepository`

---

### Entry 15 — Programmatic Jetpack Navigation

> [!NOTE] **Developer Prompt**
> I realized that using fragment transactions for navigation is error-prone and boilerplate, and it is a better idea to use Jetpack Navigation for fragments. Add the required dependencies for Jetpack Navigation, define the navigation graph programmatically, and define nodes and their connections correctly to ensure smooth navigation with the desired transition animations. Commit the changes.

> [!TIP] **Agent Response**
> - Added Jetpack Navigation dependencies (`navigation-fragment` and `navigation-ui` `2.10.2`) in `gradle/libs.versions.toml` and `app/build.gradle`.
> - Defined stable destination and action IDs in `app/src/main/res/values/ids.xml`, switched `activity_main.xml` to host `NavHostFragment` (`app:defaultNavHost="true"`), and created `AppNavGraph` to programmatically build the `NavGraph` with `fragment_enter`, `fragment_exit`, `fragment_pop_enter`, and `fragment_pop_exit` animations and back-stack/single-top rules.
> - Updated `MainActivity` and all six fragments (`SplashFragment`, `RegistrationFragment`, `ProfilePhotoFragment`, `SignalingServerFragment`, `HomeFragment`, `RecentsFragment`) to navigate via `NavController`, removing manual fragment transactions and result listeners, and verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `bff2157` — `feat(ui): add Recents screen and migrate to programmatic Jetpack Navigation`

---

### Entry 16 — Shared Bottom Navigation Shell & Avatar Helper

> [!NOTE] **Developer Prompt**
> Extract the `BottomNavigationView` into a separate fragment so it acts as a single source of truth and is easier to manage, resolve the `TODO` comment about duplicated self-profile binding between `HomeFragment` and `RecentsFragment`, and commit the changes.

> [!TIP] **Agent Response**
> - Added `MainTabsFragment` and `fragment_main_tabs.xml` hosting a nested `NavHostFragment` and a single shared `BottomNavigationView`, synced with `OnDestinationChangedListener`.
> - Updated `AppNavGraph` and `ids.xml` to route onboarding (`SplashFragment` and `SignalingServerFragment`) to `dest_main_tabs` and define `AppNavGraph.createTabsGraph(...)` for `dest_home` and `dest_recents`.
> - Removed the duplicated `BottomNavigationView`, divider, and tab-selection logic from `HomeFragment`, `fragment_home.xml`, `RecentsFragment`, and `fragment_recents.xml`.
> - Extracted `AvatarUtils.bindSelfProfile(...)` and replaced the duplicated `bindSelfProfile()` methods (and `TODO`) in `HomeFragment` and `RecentsFragment`, verifying `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `242925a` — `refactor(ui): extract MainTabsFragment shell and shared AvatarUtils.bindSelfProfile`

---

### Entry 17 — Shared Top App Bar Fragment

> [!NOTE] **Developer Prompt**
> Extract the top bar into a separate fragment containing the profile image, application name, logo, and refresh button that are shared across the main tabs, and commit the changes.

> [!TIP] **Agent Response**
> - Added `TopBarFragment`, `fragment_top_bar.xml`, and `TopBarViewModel` (`@HiltViewModel`) to render the app logo, title, refresh button, and self-profile avatar via `AvatarUtils.bindSelfProfile(...)` and emit consumed refresh events.
> - Hosted `TopBarFragment` above `tabsNavHost` in `fragment_main_tabs.xml` so the top bar stays pinned across tab switches.
> - Removed the duplicated `topAppBar` XML and binding code from `HomeFragment`, `fragment_home.xml`, `RecentsFragment`, and `fragment_recents.xml`, wiring both tabs to observe `TopBarViewModel.refreshRequested()`, and verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `3f65df5` — `refactor(ui): extract shared TopBarFragment and TopBarViewModel across main tabs`

---

### Entry 18 — Signaling Screen Smooth Transitions & Layout Stability

> [!NOTE] **Developer Prompt**
> Investigate why `TextInputLayout` helper text and `tvValidationStatus` switches on the signaling server screen cause layout jumps, fix the root causes, and commit the changes.

> [!TIP] **Agent Response**
> - Enabled `app:helperTextEnabled="true"` on `tilSignalingUrl` and removed `setHelperText(null)` toggling in `SignalingServerFragment` so `TextInputLayout` manages helper vs. error text without collapsing during `Validating`.
> - Reserved `android:minLines="2"` on `tvValidationStatus` in `fragment_signaling_server.xml` and added `TransitionManager.beginDelayedTransition(...)` plus `setValidationStatusVisible(...)` fade-in/fade-out animations in `SignalingServerFragment`.
> - Verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `de604fd` — `fix(ui): eliminate layout jump and animate validation status on SignalingServerFragment`

---

### Entry 19 — Settings Screen, Live Theme Switching & Signaling Validation

> [!NOTE] **Developer Prompt**
> Implement the Settings screen matching the provided design, with immediate theme and appearance mode switching, smooth in-place color crossfade without hiding the screen, a pill-shaped signaling status badge, and a verification status view with the same helper text and animations as the signaling server screen, then commit the changes.

> [!TIP] **Agent Response**
> - Added theme palette (`cyberpunk`, `crimson`, `arctic`) and appearance mode (`light`, `dark`, `system`) persistence in `UserPreferences`, explicit `.Light` and `.Dark` theme styles in `values/themes.xml`, and `ThemeManager` with window-snapshot crossfade (`prepareThemeTransition` / `playPendingTransition`) wired into `RadiCallApplication` and `MainActivity`.
> - Added `SettingsFragment`, `fragment_settings.xml`, and `SettingsViewModel` with profile photo/name editing (synced via `TopBarViewModel.profileVersion()`), immediate theme/mode switching, pill-shaped `bg_pill_container` status badge, and `SignalingServerValidator` verification with `ViewUtils.setStatusVisible(...)` and `TransitionManager` animations.
> - Extracted `AvatarUtils.encodeBitmapToBase64(...)` and `ViewUtils.setStatusVisible(...)` to share across `ProfilePhotoViewModel`, `SignalingServerFragment`, and `SettingsFragment`, registered `dest_settings` in `AppNavGraph` and `MainTabsFragment` (fixing tab back-transition via `popUpTo(R.id.tabs_nav_graph, true)`), and verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `2574cc5` — `feat(ui): implement SettingsFragment with live theme switching and signaling validation`

---

### Entry 20 — Avatar Picker & `ThemeManager` TODO Cleanup

> [!NOTE] **Developer Prompt**
> Resolve all remaining `TODO` items and commit the changes.

> [!TIP] **Agent Response**
> - Removed the unused `Context` parameter from `ThemeManager.applyAppearanceMode(String mode)` and updated its callers in `RadiCallApplication` and `SettingsFragment`.
> - Moved `decodeUri(Context, Uri)` into `AvatarUtils` and extracted shared gallery/camera `ActivityResultLauncher` registration and camera permission handling into `AvatarPicker`.
> - Updated `ProfilePhotoFragment` and `SettingsFragment` to use `AvatarPicker`, and verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `5ae8447` — `refactor(ui): extract AvatarPicker and AvatarUtils.decodeUri, clean up ThemeManager TODOs`

---

### Entry 21 — Outgoing Call Screen & Motional Background

> [!NOTE] **Developer Prompt**
> Implement the outgoing call screen matching the provided design, with a motional moving-colors background, and commit the changes.

> [!TIP] **Agent Response**
> - Added radial gradient orb drawables (`bg_orb_violet`, `bg_orb_magenta`, `bg_orb_cyan`), pulsing voice-ring drawables (`bg_call_ring_primary`, `bg_call_ring_secondary`), call control icons, and `fragment_outgoing_call.xml` with top header, peer stage, self-view PiP, and 4-button floating call control dock.
> - Implemented `OutgoingCallViewModel` (`@HiltViewModel`) integrating `CallRemoteService`, `WebRtcClient` media controls, and a 1-second active call duration timer, plus `OutgoingCallFragment` with hardware-accelerated infinite orb and voice-ring animations.
> - Registered `dest_outgoing_call` in `ids.xml` and `AppNavGraph`, wired call actions in `HomeFragment` and `RecentsFragment`, and verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `01d7875` — `feat(ui): implement OutgoingCallFragment with motional background and call controls`

---

### Entry 22 — Reconnect User Directory Sync & `register` Payload Fix

> [!NOTE] **Developer Prompt**
> Ensure the local user directory stays synced with the `signaling-websocket-io` server when registrations or broadcasts are missed while offline, and fix the `INVALID_PAYLOAD` error on `registerUser` by omitting the unsupported `image` field from the server payload, then commit the changes.

> [!TIP] **Agent Response**
> - Updated `UserRemoteServiceImpl` to cache the last registered user profile and automatically re-emit `register` on `SocketIoEvent.CONNECT` when reconnecting (`currentUserId == null`), triggering the server's `users_update` broadcast to resync Room.
> - Annotated `RegisterRequest.image` with `@JsonInclude(JsonInclude.Include.NON_NULL)` and updated `UserRemoteServiceImpl.registerUser(...)` to send `new RegisterRequest(userId, normalizedName)` without `image` (matching the server's `z.strictObject` schema) while preserving the local avatar in `UserRepository`.
> - Added `reconnectReRegistersLastProfileAndTriggersDirectorySync` in `UserRemoteServiceImplTest` and verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `f563625` — `fix(remote): auto re-register on socket reconnect and omit image from RegisterRequest`

---

### Entry 23 — Initial-Connect Registration Race Fix & `OutgoingCallViewModel` TODO Cleanup

> [!NOTE] **Developer Prompt**
> Fix the issue where only one of two registered users could see the other, resolve remaining `TODO` items, and commit the changes.

> [!TIP] **Agent Response**
> - Identified that `socketIoClient.connect(url)` is asynchronous, causing immediate `registerUser(...)` calls in `HomeViewModel.connectAndRegister(...)` to throw `IllegalStateException` before `lastRegisteredUser` was stored. Added `registerWhenConnected(...)` in `UserRemoteService` / `UserRemoteServiceImpl` and updated `HomeViewModel` to queue registration before connecting so `SocketIoEvent.CONNECT` reliably registers both clients.
> - Added `registerWhenConnectedQueuesProfileAndRegistersOnInitialConnect` in `UserRemoteServiceImplTest`.
> - Resolved the `TODO` in `OutgoingCallViewModel` by removing redundant `webRtcClient.closePeerConnection()` calls already handled by `CallRemoteServiceImpl`, and verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `09d516d` — `fix(ui): queue registration until socket connects and resolve OutgoingCallViewModel TODO`

---

### Entry 24 — Incoming Call Screen & Shared Call Animations

> [!NOTE] **Developer Prompt**
> Implement the incoming call screen matching the provided design and commit the changes.

> [!TIP] **Agent Response**
> - Extracted `startMotionalBackground(...)`, `startPulseRings(...)`, and `cancelAll(...)` into `CallAnimations` and reused them across both `OutgoingCallFragment` and `IncomingCallFragment`.
> - Added `ic_call.xml`, incoming call strings, `fragment_incoming_call.xml`, `IncomingCallFragment`, and `IncomingCallViewModel` (`@HiltViewModel`) with caller lookup, video/audio-only accept, decline, and remote cancellation handling.
> - Added `OutgoingCallViewModel.attachActiveCall(...)` and `OutgoingCallFragment.createActiveArgs(...)`, registered `dest_incoming_call`, `action_global_incoming_call`, and `action_incoming_call_to_outgoing_call` in `ids.xml` and `AppNavGraph`, wired `CallRemoteService.Listener.onIncomingCall(...)` in `MainActivity`, and verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `35c785c` — `feat(ui): implement IncomingCallFragment with CallAnimations and global routing`

---

### Entry 25 — Faster Motional Call Background Animations

> [!NOTE] **Developer Prompt**
> Make the outgoing and incoming call screens' background animations a little faster to be more visually noticeable, and commit the changes.

> [!TIP] **Agent Response**
> - Increased drift range and shortened cycle durations in `CallAnimations.startMotionalBackground(...)` (`orbViolet`: `14s` → `6s`, `orbMagenta`: `11s` → `4.8s`, `orbCyan`: `16s` → `7s`) for both `OutgoingCallFragment` and `IncomingCallFragment`.
> - Verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `9e92fdc` — `improve(ui): speed up motional call background animations`

---

### Entry 26 — Recents Clear History Button

> [!NOTE] **Developer Prompt**
> Add a Clear history button to the Recents screen matching the provided design, and commit the changes.

> [!TIP] **Agent Response**
> - Added `ic_delete_sweep.xml`, `recents_clear_history` / `recents_clear_history_cd` strings, and the outlined pill `btnClearHistory` button next to `tvCallCount` in `fragment_recents.xml`.
> - Added `clearHistory()` in `RecentsViewModel` calling `callSessionRepository.clearCallHistory()`.
> - Wired `btnClearHistory` clicks and empty-state disabled/dimmed (`alpha = 0.4f`) styling in `RecentsFragment`, and verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `e2c4173` — `feat(ui): add Clear history button to Recents screen`

---

### Entry 27 — Smooth `RecyclerView` Item Animations & Empty-State Transitions

> [!NOTE] **Developer Prompt**
> Add smooth animations for adding and removing items in the `Recents` and `People` `RecyclerView`s, fix the remove animation being cut off when clearing/emptying both lists, and commit the changes.

> [!TIP] **Agent Response**
> - Added `SmoothItemAnimator` extending `DefaultItemAnimator` with fade, vertical slide (`16dp`), and scale (`0.96 → 1.0`) transitions (`280ms` add, `220ms` remove, `260ms` move) and attached it to `rvUsers` in `HomeFragment` and `rvRecents` in `RecentsFragment`.
> - Fixed both `RecentsFragment` and `HomeFragment` hiding their `RecyclerView` immediately on the same frame as `submitList(empty)`, delaying `View.GONE` by `240ms` so remove animations complete before fading in `emptyState` (`180ms`), with pending callbacks cancelled in `onDestroyView()`.
> - Verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `637011d` — `feat(ui): add SmoothItemAnimator and delayed empty-state fade on Home and Recents`

---

### Entry 28 — Incoming Ringtone & Outgoing Ringback Tones

> [!NOTE] **Developer Prompt**
> Add a ringing sound for incoming calls and a waiting/ringback beep for outgoing calls, persist the global rule against AI-style inline comments inside methods/functions, and commit the changes.

> [!TIP] **Agent Response**
> - Added `CallTonePlayer` using `RingtoneManager` + `MediaPlayer` (`USAGE_NOTIFICATION_RINGTONE`, respecting `RINGER_MODE_NORMAL`) for incoming ringtones and `ToneGenerator` (`STREAM_VOICE_CALL`, `TONE_SUP_RINGTONE`) for outgoing ringback tones, with safe cleanup in `stop()`.
> - Wired `CallTonePlayer` into `IncomingCallFragment` (start on `Ringing`, stop on `Connecting`/`Accepted`/`Declined`/`onDestroyView`) and `OutgoingCallFragment` (start on `Calling`/`Ringing`, stop on `Active`/`Ended`/`onDestroyView`).
> - Verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `179ac2f` — `feat(ui): add CallTonePlayer for incoming ringtone and outgoing ringback tones`

---

### Entry 29 — Themed `ServerSnackbar` & Single-Shot Error Notifications

> [!NOTE] **Developer Prompt**
> Show a custom themed snackbar (matching the active color palette and light/dark mode, anchored above the bottom navigation bar) when server connection fails after registration or call attempts. Show it only once for automatic background reconnect retries, but show it again on manual refresh/retry taps, then commit the changes.

> [!TIP] **Agent Response**
> - Added `ServerSnackbar`, `view_server_snackbar.xml`, `ic_cloud_off.xml`, and `ic_close.xml` using the palettes' overridden theme attributes (`colorSurface`, `colorOnSurface`, `colorOnSurfaceVariant`, `colorPrimary`, `colorErrorContainer`, `colorOnErrorContainer`) and `snackbar.setAnchorView(R.id.bottomNavigation)`.
> - Wired `connectionError()` / `consumeConnectionError()` into `HomeViewModel` / `HomeFragment` (with server URL subtitle and **Retry** action) and `OutgoingCallViewModel` / `OutgoingCallFragment` (anchored to `R.id.fragmentContainer`).
> - Guarded `HomeViewModel` with `AtomicBoolean connectionErrorShown` so background `CONNECT_ERROR` retries notify once per offline incident, resetting on `SocketIoEvent.CONNECT` and manual `refresh()`, and verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `d137c96` — `feat(ui): add themed ServerSnackbar for connection and call failures`

---

### Entry 30 — Block Calling Offline Peers from Recents

> [!NOTE] **Developer Prompt**
> Prevent calling offline users from the Recents screen without coupling `RecentsViewModel` to `SocketIoClient`, populate `peerOnline` on each `CallHistoryItem` from `userRepository`, and commit the changes.

> [!TIP] **Agent Response**
> - Added `boolean peerOnline` to `RecentsViewModel.CallHistoryItem`, populated in `toHistoryItem(...)` via `peer != null && peer.online()`, and registered a `UserRemoteService.Listener` (unregistered in `onCleared()`) to refresh presence live on `onUsersUpdated` / `onDisconnected`.
> - Dimmed `btnCallBack` (`alpha = 0.4f`) for offline peers in `RecentsAdapter` and blocked navigation in `RecentsFragment` by showing `ServerSnackbar` (`"%1$s is offline"`) anchored above `R.id.bottomNavigation`.
> - Verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `8ba66ca` — `fix(ui): block calling offline peers from Recents with live presence`

---

### Entry 31 — Pull-to-Refresh (`SwipeRefreshLayout`)

> [!NOTE] **Developer Prompt**
> Replace the refresh button in `TopBarFragment` with `SwipeRefreshLayout` on the Home and Recents screens, and commit the changes.

> [!TIP] **Agent Response**
> - Added `androidx.swiperefreshlayout:swiperefreshlayout:1.1.0` to `gradle/libs.versions.toml` and `app/build.gradle`.
> - Removed `btnRefresh` from `fragment_top_bar.xml` and `TopBarFragment`, and removed the unused `refreshRequested` event from `TopBarViewModel`.
> - Wrapped both `RecyclerView` and `emptyState` in `SwipeRefreshLayout` in `fragment_home.xml` and `fragment_recents.xml`, styled with the active theme's `colorPrimary` and `colorSurface` in `HomeFragment` and `RecentsFragment`, and verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `d9632f4` — `refactor(ui): replace TopBar refresh button with SwipeRefreshLayout on Home and Recents`

---

### Entry 32 — Color Palette Replacement, Empty URL Fix & TODO Cleanups

> [!NOTE] **Developer Prompt**
> Replace the previous RadiCall color palettes (Cyberpunk Violet, Crimson Obsidian, and Arctic Slate) with Nordic Cobalt (default), Ocean Signal, and Soft Orchid in both light and dark modes, fix `SettingsViewModel` so submitting an empty signaling server URL shows an error instead of keeping the previous URL and reporting success, resolve remaining TODO items, and commit the changes.

> [!TIP] **Agent Response**
> - Replaced color tokens, `themes.xml` (`DayNight`, `.Light`, `.Dark`), swatch drawables (`bg_swatch_nordic.xml`, `bg_swatch_ocean.xml`, `bg_swatch_orchid.xml`), string labels, `UserPreferences` theme constants, `ThemeManager`, and `SettingsFragment` bindings with Nordic Cobalt, Ocean Signal, and Soft Orchid.
> - Updated `SettingsViewModel.saveSettings(...)` to reject empty or invalid URLs synchronously using `SignalingServerValidator.INVALID_URL_MESSAGE` instead of emitting `SaveState.Saved()` against the stale saved URL.
> - Resolved TODO cleanups: removed redundant `super.onCleared()` calls in `IncomingCallViewModel`, `RecentsViewModel`, `SignalingServerViewModel`, and `SplashViewModel`; renamed `consume*` event reset methods to `reset*` across ViewModels and Fragments; and reused `SignalingServerValidator.INVALID_URL_MESSAGE`.
> - Verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `1b5f631` — `feat(ui): replace palettes with Nordic Cobalt, Ocean Signal, Soft Orchid and resolve TODOs`

---

### Entry 33 — Remove Profile Photo in Settings

> [!NOTE] **Developer Prompt**
> Commit the current changes, then add the ability to remove (unset) the profile image in the Settings screen matching the updated design with a Change photo and Remove button row.

> [!TIP] **Agent Response**
> - Added `ic_delete.xml` vector icon and updated `strings.xml` with `settings_profile_photo_empty`, `settings_change_photo` (`Change photo`), `settings_remove_photo`, and `settings_remove_photo_cd`.
> - Added `removeAvatar()` to `SettingsViewModel` calling `userPreferences.saveUserImage(null)`.
> - Updated `fragment_settings.xml` Profile card with a horizontal button row below the avatar/name row containing `btnChangePhoto` and outlined error-tinted `btnRemovePhoto`, plus `tvProfilePhotoStatus`.
> - Wired `btnRemovePhoto` in `SettingsFragment` to clear the image, refresh `TopBarFragment`, update the status text (`Profile photo` / `No photo set`), and disable/dim `btnRemovePhoto` when no image is set. Verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `6141d22` — `feat(ui): add remove profile photo button to Settings screen`

---

### Entry 34 — Stitch Design Alignment (Splash & Registration) & Button Heights

> [!NOTE] **Developer Prompt**
> Double-check the Splash and Registration screens against the Google Stitch designs (`screens/splash/Splash.html` and `screens/registration/Registration.html`), fix all offsets, sizes, colors, and animations, fix the undersized button visual heights caused by Material3 vertical insets, and commit the changes.

> [!TIP] **Agent Response**
> - **Splash (`fragment_splash.xml`, `SplashFragment.java`):** Centered `brandLockup` in the full viewport, resized `ivSplashLogo` from `176dp` to `160dp`, switched track color to `?attr/colorSurfaceContainerHigh` and muted text to `?attr/colorOnSurfaceVariant`, aligned typography (`letterSpacing`, `lineHeight`), and fixed entrance animations (`320ms`, `0.96f` scale, `4dp` offset, `0ms` delay).
> - **Registration (`fragment_registration.xml`, `strings.xml`):** Updated placeholder to `e.g. Alex Rivera`, tightened label→input gap to `4dp`, aligned colors/stroke/padding/typography with Stitch tokens (`?attr/colorSurface`, `?attr/colorOutlineVariant`, `?attr/colorOutline`, `?attr/colorOnSurfaceVariant`).
> - **Button visual height fix:** Added `android:insetTop="0dp"` and `android:insetBottom="0dp"` (removing Material3's default `6dp` top/bottom insets that shrank `48dp` pills to `36dp` visually) and bumped primary/secondary pill buttons to `minHeight="52dp"`, `cornerRadius="26dp"`, and `15sp` text across `fragment_registration.xml`, `fragment_profile_photo.xml`, `fragment_signaling_server.xml`, and `fragment_settings.xml`, plus `etDisplayName` to `minHeight="52dp"`.
> - Verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `8eaa2a7` — `fix(ui): align Splash and Registration with Stitch and fix button visual heights`

---

### Entry 35 — Main Screen Stitch Alignment, Share Button UI & Recents Call Navigation Fix

> [!NOTE] **Developer Prompt**
> Align Settings, Recents, and People (Home) screens with their Google Stitch designs (including button/chip sizing for visual parity), add the screen-sharing button UI to the Outgoing Call screen (deferring logic to the next phase), fix the crash when calling an online user from Recents (`action_main_tabs_to_outgoing_call` not found from `NavGraph`), and commit the changes.

> [!TIP] **Agent Response**
> - **Settings (`fragment_settings.xml`):** Aligned heading typography (`letterSpacing="-0.0089"`, `lineHeight="34sp"`), bumped `btnChangePhoto`/`btnRemovePhoto` to `40dp` (`13sp`) and appearance mode buttons to `38dp` (`13sp`) while keeping the Nordic Cobalt / Ocean Signal / Soft Orchid palettes.
> - **Recents (`fragment_recents.xml`, `item_call_history.xml`):** Aligned heading typography, bumped `btnClearHistory` to `36dp`, filter chips to `wrap_content`/`minHeight="40dp"` (`13sp`), and `btnCallBack` to `44dp` (`22dp` icon).
> - **People / Home (`fragment_home.xml`, `item_user.xml`):** Aligned heading typography, bumped search input to `52dp` (`26dp` corner radius, `15sp`), and `btnCall` to `minHeight="44dp"` (`22dp` corner radius, `18dp` horizontal padding).
> - **Outgoing Call (`fragment_outgoing_call.xml`, `ic_screen_share.xml`, `strings.xml`):** Added `btnScreenShare` UI button to a 5-column control dock matching `Call.html` (`8dp` dock padding, `4dp` gaps, `11sp` single-line labels), without implementing screen-sharing logic.
> - **Navigation crash fix (`AppNavGraph.java`, `RecentsFragment.java`, `HomeFragment.java`):** Registered `R.id.action_main_tabs_to_outgoing_call` on the root `graph` so it resolves from `NavGraph` or any child destination after activity recreation, and added a guard against duplicate navigation to `dest_outgoing_call`.
> - Verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `d750e0f` — `feat(ui): align main screens with Stitch, add share button UI, and fix Recents call navigation crash`

---

### Entry 36 — Lock Layout Direction to Static LTR

> [!NOTE] **Developer Prompt**
> Prevent the application layout direction from flipping dynamically when the device language is RTL (e.g., Persian), and commit the changes.

> [!TIP] **Agent Response**
> - Changed `android:supportsRtl` to `false` in `AndroidManifest.xml`.
> - Added `<item name="android:layoutDirection">ltr</item>` to `Base.Theme.RadiCall`, `Base.Theme.RadiCall.Light`, and `Base.Theme.RadiCall.Dark` in `themes.xml`.
> - Forced `getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_LTR)` in `MainActivity.onCreate(...)` and verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `52e7e18` — `fix(ui): lock application layout direction to static LTR`

---

### Entry 37 — `MotionLayout` Floating Call Overlay (Minimize / Maximize)

> [!NOTE] **Developer Prompt**
> Replace `btnMinimize` popping `OutgoingCallFragment` off the back stack with a `MotionLayout`-driven floating element that stays alive when minimized and maximizes again when tapped, then commit the changes.

> [!TIP] **Agent Response**
> - Added `scene_call_overlay.xml` (`@id/expanded` full screen ↔ `@id/minimized` `148dp × 196dp` floating bottom-end card above the bottom nav bar, `320ms` `easeInOut`) and wrapped `activity_main.xml` in `MotionLayout` (`mainMotionLayout`) with a dedicated `callOverlayContainer`.
> - Added `CallOverlayHost` and implemented it in `MainActivity` to present/minimize/maximize/close `OutgoingCallFragment`, animate corner radius (`0dp` → `20dp`) via `ViewOutlineProvider`, and forward transition progress.
> - Added compact `minimizedCallCard` to `fragment_outgoing_call.xml`, crossfaded expanded vs. minimized views in `OutgoingCallFragment.onOverlayMinimizedProgress(...)`, wired `btnMinimize`/Back to minimize and `minimizedCallCard` to maximize, and updated `HomeFragment`, `RecentsFragment`, and `IncomingCallFragment` to launch calls via `CallOverlayHost.showOutgoingCall(args)`.
> - Verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `a22fc37` — `feat(ui): replace call minimize popBackStack with MotionLayout floating overlay`

---

### Entry 38 — Fix Home Refresh Double Emission & Dropped Offline Peers

> [!NOTE] **Developer Prompt**
> Fix the Home screen swipe-refresh issue where `renderUiState` fired twice (once with cached offline users and once with an empty list) by updating the database from the server first and then rendering the database-fetched list, and commit the changes.

> [!TIP] **Agent Response**
> - Updated `UserRemoteServiceImpl` so the `USERS_UPDATE` handler persists the online users (`markAllOffline()` + `saveUsers(users)`) and then emits `userRepository.getAllUsers()` to listeners instead of the raw online-only payload.
> - Updated `HomeViewModel.refresh()` to call `connectAndRegister(targetUrl)` first and only read `userRepository.getAllUsers()` directly when `!socketIoClient.isConnected()`.
> - Updated `UserRemoteServiceImplTest.usersUpdateAndDisconnectSyncRepositoryAndNotifyRegisteredListeners` to assert `onUsersUpdated` receives `userRepository.getAllUsers()` (preserving offline Alice alongside online Bob). Verified `./gradlew testDebugUnitTest --tests com.radicall.app.remote.service.UserRemoteServiceImplTest` passed.

**Resulting Commit:** `88c2b0c` — `fix(ui): emit persisted user list on refresh to keep offline peers visible`

---

### Entry 39 — Fix Gray Frame Around Fragments from `MotionLayout` Overlay

> [!NOTE] **Developer Prompt**
> Diagnose and remove the translucent gray frame around fragments caused by adding `MotionLayout` to `MainActivity`, and commit the fix.

> [!TIP] **Agent Response**
> - Set `callOverlayContainer` elevation to `0dp` in `activity_main.xml` and in the `@id/expanded` state of `scene_call_overlay.xml` (keeping `10dp` only when `@id/minimized`).
> - Added explicit full-screen `<Constraint>` entries for `@id/fragmentContainer` in both `@id/expanded` and `@id/minimized` and restored `android:background="?android:attr/colorBackground"` on `fragmentContainer`.
> - Moved `WindowInsetsCompat.Type.systemBars()` padding back onto `binding.fragmentContainer` in `MainActivity.onCreate(...)` and verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `7eeae3e` — `fix(ui): remove gray frame around fragments by fixing MotionLayout elevation and insets`

---

### Entry 40 — Replace Theme Palettes (Twilight Berry, Crimson Obsidian & Emerald Night)

> [!NOTE] **Developer Prompt**
> Replace the current theme colors with the three uploaded color palettes without breaking application functionality, and commit the changes.

> [!TIP] **Agent Response**
> - Sampled exact hex colors from the three uploaded palette images (`#1D356D` / `#52366F` / `#86396E` / `#C23E73`, `#000000` / `#830000` / `#BC0202` / `#FF0000`, and `#000000` / `#222222` / `#1DCD9F` / `#169976`).
> - Updated Light and Dark tokens in `colors.xml`, gradient drawables (`bg_swatch_nordic.xml`, `bg_swatch_ocean.xml`, `bg_swatch_orchid.xml`), and display labels in `strings.xml` (`Twilight Berry`, `Crimson Obsidian`, `Emerald Night`) while keeping all resource IDs and preference constants unchanged.
> - Also reverted an attempted theme-matching change on the Outgoing Call screen back to its original dark-stage styling per developer preference. Verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `3310e1c` — `feat(ui): replace theme palettes with Twilight Berry, Crimson Obsidian, and Emerald Night`

---

### Entry 41 — Resolve `RecentsAdapter` TODO Using String Resources

> [!NOTE] **Developer Prompt**
> Resolve remaining TODO items and commit all changes.

> [!TIP] **Agent Response**
> - Found one TODO in `RecentsAdapter.java:146` (`// TODO Use string resources`).
> - Added `recents_meta_format`, `recents_today_time_format`, and `recents_duration_format` in `strings.xml`, updated `RecentsAdapter` to use them, and verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `12ccd11` — `refactor(ui): replace hardcoded RecentsAdapter strings with string resources`

---

### Entry 42 — STUN Server Configuration Screen

> [!NOTE] **Developer Prompt**
> Add a STUN server configuration screen after the signaling server screen matching the Google Stitch design (`screens/stun-server/StunServer.html`), and commit the changes.

> [!TIP] **Agent Response**
> - Added `KEY_STUN_URL`, `getStunUrl()`, and `saveStunUrl(...)` in `UserPreferences` (also cleared in `clear()`).
> - Added `StunServerValidator` supporting `stun:`/`stuns:` URL normalization and a lightweight RFC 5389 UDP Binding Request probe returning round-trip latency (defaulting to `stun:stun.l.google.com:19302` when blank).
> - Added `StunServerViewModel`, `StunServerFragment`, `fragment_stun_server.xml`, `ic_public.xml`, `stun_*` strings, and `ids.xml` entries, and wired `SignalingServerFragment` → `StunServerFragment` → `MainTabsFragment` in `AppNavGraph`. Verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `5ce7d26` — `feat(ui): add STUN server configuration screen after signaling server`

---

### Entry 43 — TURN Server Configuration Screen

> [!NOTE] **Developer Prompt**
> Add a TURN server configuration screen after the STUN server screen matching the Google Stitch design (`screens/turn-server/TurnServer.html`), and commit the changes.

> [!TIP] **Agent Response**
> - Added `KEY_TURN_URL`, `KEY_TURN_USERNAME`, `KEY_TURN_CREDENTIAL`, getters, and `saveTurnServer(...)` in `UserPreferences` (cleared in `clear()`).
> - Added `TurnServerValidator` validating `turn:`/`turns:` URLs and probing TCP/TLS socket reachability with round-trip latency.
> - Added `TurnServerViewModel`, `TurnServerFragment`, `fragment_turn_server.xml`, vector icons (`ic_swap_horiz`, `ic_person`, `ic_key`), `turn_*` strings, and `ids.xml` entries, and wired `StunServerFragment` → `TurnServerFragment` → `MainTabsFragment` in `AppNavGraph`. Verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `cda4a55` — `feat(ui): add TURN server configuration screen after STUN server`

---

### Entry 44 — Fix `ServerSnackbar` Cross-Tab Leak & Retry Crash

> [!NOTE] **Developer Prompt**
> Fix the bug where a `ServerSnackbar` shown on the People tab stays visible after navigating to Recents, crashing the app when Retry calls `HomeViewModel.refresh()` on a shut-down executor, and commit the changes.

> [!TIP] **Agent Response**
> - Updated `ServerSnackbar.show(...)` to return the created `Snackbar`.
> - Stored `activeSnackbar` in `HomeFragment` and `RecentsFragment` and dismissed it in `onDestroyView()`.
> - Guarded `HomeViewModel.startSession(...)` and `refresh()` with `if (executor.isShutdown()) return;` and verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `de49fd5` — `fix(ui): dismiss ServerSnackbar on fragment destroy and guard shutdown executor`

---

### Entry 45 — Settings STUN/TURN Configuration & Remove Signaling Badge

> [!NOTE] **Developer Prompt**
> Update the Settings screen to configure STUN and TURN servers matching the updated Google Stitch design (`screens/settings/Settings.html`), remove `tvSignalingBadge`, and commit all changes.

> [!TIP] **Agent Response**
> - Added optional STUN server URL, TURN server URL, and a 2-column TURN username / credential row inside the WebRTC card in `fragment_settings.xml` along with corresponding `strings.xml` entries.
> - Extended `SettingsViewModel` with `getStunUrl()`, `getTurnUrl()`, `getTurnUsername()`, `getTurnCredential()`, `SaveState.StunError`, `SaveState.TurnError`, and validation/persistence in `saveSettings(...)`.
> - Updated `SettingsFragment` to bind STUN/TURN inputs, wire error-clear watchers, display STUN/TURN errors, and remove `tvSignalingBadge` (matching the plain `WebRTC` section label in `Settings.html`). Verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `197bea8` — `feat(ui): add STUN/TURN configuration to Settings and remove signaling badge`

---

### Entry 46 — Parallel WebRTC Server Validation & Unified Status Feedback

> [!NOTE] **Developer Prompt**
> Remove the extra blank gap left by `tvValidationStatus` (`minLines="2"`), verify reachability (not just URL scheme) for non-empty STUN and TURN servers on save, fix the signaling server error being overwritten immediately, validate all three servers in parallel showing all errors at once under a single progress `TextView` in Settings, and commit the changes.

> [!TIP] **Agent Response**
> - Removed `tvValidationStatus` from Signaling, STUN, and TURN onboarding screens and moved status updates into each input's `helperText`.
> - Updated `StunServerViewModel.saveAndContinue(...)` and `TurnServerViewModel.saveAndContinue(...)` to probe reachability before persisting non-empty URLs.
> - Updated `SettingsViewModel` to validate display name, Signaling, STUN, and TURN in parallel using a 3-thread pool with `CompletableFuture.allOf(...)` and emit all errors together via `SaveState.ValidationErrors`.
> - Added a single `tvValidationStatus` (`visibility="gone"` when idle) below the WebRTC inputs in `fragment_settings.xml` and kept each input's error text cleanly separated from its helper text. Verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `a62f8b5` — `feat(ui): validate Signaling/STUN/TURN in parallel and unify status feedback`

---

### Entry 47 — Entrance & Exit Transition Animations for Call Screens

> [!NOTE] **Developer Prompt**
> Add entrance and exit transition animations for both the incoming and outgoing call screens, and commit the changes.

> [!TIP] **Agent Response**
> - Added `call_enter.xml` (`18%` → `0%` slide + fade in, `320ms`) and `call_exit.xml` (`0%` → `18%` slide + fade out, `220ms`) and wired them in `AppNavGraph.connectCall(...)` for `action_global_incoming_call`.
> - Updated `MainActivity.showOutgoingCall(...)` to slide and fade in `callOverlayContainer`, and `closeCallOverlay()` to slide/fade out when expanded or scale/fade out when minimized before removing the fragment and resetting view state. Verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `757aa0e` — `feat(ui): add entrance and exit transition animations for call screens`

---

### Entry 48 — Volume Button Ringtone Silencing & Code Cleanup TODOs

> [!NOTE] **Developer Prompt**
> Pressing the volume button should silence the ringtone for incoming calls like normal phone calls. Review and resolve the codebase `TODO` items (or explain why existing checks should remain), and commit the changes.

> [!TIP] **Agent Response**
> - Added `isPlayingIncoming()` in `CallTonePlayer`, `ringtoneSilenced` / `silenceRingtone()` in `IncomingCallFragment`, and `onKeyDown` handling for `KEYCODE_VOLUME_UP` / `KEYCODE_VOLUME_DOWN` in `MainActivity` to silence incoming call ringtones.
> - Resolved `TODO` items by extracting cohesive helper methods across `SettingsViewModel`, `SignalingServerViewModel`, `OutgoingCallViewModel`, `StunServerViewModel`, `TurnServerViewModel`, `ThemeManager`, `CallTonePlayer`, and `ServerSnackbar`, reusing `updateState(...)` in `IncomingCallViewModel`, adding Javadoc comments in `AvatarUtils` and `SmoothItemAnimator`, and removing unused `ViewUtils`.
> - Verified why `IceCandidate` null checks, `registerWhenConnected(...)` ordering, and `IncomingCallViewModel.currentState()` should remain. Verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `d892033` — `feat(ui): silence ringtone with volume keys and resolve TODOs`

---

### Entry 49 — Fix Call Overlay Close Race & Stale Online Users on Startup

> [!NOTE] **Developer Prompt**
> Fix the bug where calling a cached offline peer on first launch shows the error snackbar but leaves the outgoing call fragment stuck open (and unresponsive to the End button), and commit the fix.

> [!TIP] **Agent Response**
> - Added `overlayGeneration` and `pendingEnterAnimation` with `cancelPendingEnterAnimation(...)` in `MainActivity` so `closeCallOverlay()` cancels any queued entrance animation runnable from `showOutgoingCall(...)` and guards both entrance and exit callbacks against stale generations.
> - Updated `HomeViewModel.startSession(...)` to call `userRepository.markAllOffline()` before reading cached users when `!socketIoClient.isConnected()`, ensuring stale `online = true` rows from a prior session display as offline until `USERS_UPDATE` arrives. Verified `./gradlew compileDebugJavaWithJavac testDebugUnitTest` passed.

**Resulting Commit:** `3d144cc` — `fix(ui): cancel pending call overlay enter animation and reset stale online state`

---

### Entry 50 — Refactor Long Methods & Resolve Remaining TODOs

> [!NOTE] **Developer Prompt**
> Search the codebase and refactor long methods into separate methods for more clarity and clean code. Also resolve TODO items, then commit the changes.

> [!TIP] **Agent Response**
> - Resolved the two `// TODO JavaDoc` comments in `OutgoingCallFragment` (`renderCallControls`, `applyToggleStyle`).
> - Extracted focused private helper methods across `AppNavGraph`, `SettingsFragment`, `HomeFragment`, `OutgoingCallFragment`, `SettingsViewModel`, `UserDirectoryAdapter`, `MainActivity`, `SignalingServerValidator`, `RegistrationFragment`, `UserRemoteServiceImpl`, and `TurnServerFragment`.
> - Committed alongside the in-progress Javadoc, extraction, and `.codegraph/.gitignore` changes. Verified `./gradlew testDebugUnitTest --offline` passed.

**Resulting Commit:** `e92b1cb` — `refactor: extract long methods into helper methods and resolve TODOs`












