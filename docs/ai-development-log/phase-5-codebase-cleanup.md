# Phase 5 — Codebase Refactoring & Cleanup (`refactor/codebase-cleanup`)

Related Issue: `#5` — *Codebase refactoring and cleanup*

---

### Entry 1 — Introduce `BaseFragment` & Migrate ViewModel-Backed Fragments

> [!NOTE] **Developer Prompt**
> Evaluate whether introducing an abstract base fragment (and base ViewModel) with convention hooks like `setupListeners` and `observeViewModel` is a good idea. Implement `BaseFragment`, then update all ViewModel-backed fragments to extend it and commit the changes.

> [!TIP] **Agent Response**
> - Implemented `BaseFragment<VB extends ViewBinding, VM extends ViewModel>` in `app/src/main/java/com/radicall/app/ui/contract/BaseFragment.java` with `inflateBinding(...)`, `viewModelClass()`, optional `viewModelStoreOwner()` (defaulting to `this`), no-op lifecycle hooks (`restoreState`, `setupViews`, `setupListeners`, `observeViewModel`), and automatic `binding = null` cleanup in `onDestroyView()`.
> - Migrated all 12 ViewModel-backed fragments (`SplashFragment`, `RegistrationFragment`, `ProfilePhotoFragment`, `SignalingServerFragment`, `StunServerFragment`, `TurnServerFragment`, `HomeFragment`, `RecentsFragment`, `SettingsFragment`, `TopBarFragment`, `IncomingCallFragment`, and `OutgoingCallFragment`) to extend `BaseFragment`, resolving the listener/observer `TODO` comments in `ProfilePhotoFragment` and `SignalingServerFragment`.
> - Left `MainTabsFragment` extending `Fragment` since it has no `ViewModel`. Verified `./gradlew testDebugUnitTest --offline` passed.

**Resulting Commit:** `839e710` — `refactor(ui): introduce BaseFragment and migrate ViewModel-backed fragments`

---

### Entry 2 — Clean Up `TextObserver` & Replace All Raw `TextWatcher` Usages

> [!NOTE] **Developer Prompt**
> Resolve the remaining `TODO` item in `TextObserver`, explain why `Consumer<CharSequence>` is used, and commit the changes.

> [!TIP] **Agent Response**
> - Replaced the `TODO` in `TextObserver.java` with Javadoc, removed unused imports (`ViewModel`, `ViewBinding`), made fields `final`, added `@NonNull`/`@Nullable` annotations, and added an `onTextChanged(Consumer<CharSequence>)` overload for callers needing the changed text.
> - Replaced all 5 remaining raw `new TextWatcher()` usages across `HomeFragment`, `RegistrationFragment`, `SettingsFragment`, `StunServerFragment`, and `TurnServerFragment` with `TextObserver.onTextChanged(...)`.
> - Verified `./gradlew testDebugUnitTest --offline` passed and zero `TODO`/`FIXME` or raw `new TextWatcher` usages remain in `app/src/`.

**Resulting Commit:** `db525c9` — `refactor(ui): clean up TextObserver and adopt it across all fragments`

---

### Entry 3 — Throw `ServerInvalidException` from `SignalingServerValidator`

> [!NOTE] **Developer Prompt**
> Resolve all `TODO` items in `SignalingServerValidator` by throwing an exception instead of returning `ValidationResult`, `null`, or error strings. Extract the exception as a standalone `ServerInvalidException` class for reuse across the app, then commit the changes.

> [!TIP] **Agent Response**
> - Created standalone `ServerInvalidException` under `app/src/main/java/com/radicall/app/remote/validation/ServerInvalidException.java`.
> - Removed `SignalingServerValidator.ValidationResult` and updated `validateServer(...)`, `normalizeUrl(...)`, `validateOpenApiSpec(...)`, `validateSocketIoExtension(...)`, and `validateRequiredKeys(...)` to throw `ServerInvalidException` on failure (returning `@NotNull String` or `void`).
> - Updated `SignalingServerViewModel`, `SettingsViewModel`, and `SignalingServerValidatorTest` to handle `ServerInvalidException`. Verified `./gradlew testDebugUnitTest --offline` passed.

**Resulting Commit:** `128df04` — `refactor(validation): throw ServerInvalidException from SignalingServerValidator`

---

### Entry 4 — Throw `InvalidServerException` from `StunServerValidator` & Remove Redundant Normalization

> [!NOTE] **Developer Prompt**
> Resolve the `TODO` items in `StunServerValidator`, `SignalingServerViewModel`, and `StunServerViewModel` by throwing `InvalidServerException` instead of returning `ValidationResult` or `null`, and by eliminating redundant `normalizeUrl(...)` calls before `validateServer(...)` / `probeServer(...)`. Then commit all changes.

> [!TIP] **Agent Response**
> - Removed `StunServerValidator.ValidationResult`, updated `normalizeUrl(...)` to return `@NotNull String` (throwing `InvalidServerException` on invalid input), and updated `probeServer(...)` to return `ProbeResult(normalizedUrl, latencyMs)` (throwing `InvalidServerException` on invalid or unreachable responses) so `normalizeUrl(...)` runs only once.
> - Updated `StunServerViewModel` (`testStunServer`, `saveAndContinue`, `probeAndSave`), `SignalingServerViewModel` (`validate`), and `SettingsViewModel` (`parseInputs`, `validateStunAsync`) to catch `InvalidServerException` and removed all redundant pre-validation `normalizeUrl(...)` calls.
> - Verified `./gradlew testDebugUnitTest --offline` passed.

**Resulting Commit:** `c01e77a` — `refactor(validation): use InvalidServerException in StunServerValidator and remove redundant normalization`

---

### Entry 5 — Throw `InvalidServerException` from `TurnServerValidator` & Simplify `TurnServerFragment`

> [!NOTE] **Developer Prompt**
> Resolve the remaining `TODO` items in `TurnServerValidator` and `TurnServerViewModel` using the same `InvalidServerException` + `ProbeResult` pattern as `StunServerValidator`, and commit all changes.

> [!TIP] **Agent Response**
> - Replaced `TurnServerValidator.ValidationResult` with `ProbeResult(normalizedUrl, latencyMs)` and updated `normalizeUrl(...)` and `probeServer(...)` to throw `InvalidServerException` (calling `normalizeUrl(...)` only once).
> - Updated `TurnServerViewModel` and `SettingsViewModel` to catch `InvalidServerException` and removed redundant `normalizeUrl(...)` and `resolveTurnError(...)` calls.
> - Included the developer's cleanup in `TurnServerFragment`: inlined `renderErrorState` (dropping `resetHelperText()`) and removed the redundant `(ViewGroup)` cast on `binding.getRoot()`.
> - Verified `./gradlew testDebugUnitTest --offline` passed.

**Resulting Commit:** `c5198ca` — `refactor(validation): use InvalidServerException in TurnServerValidator and simplify TurnServerFragment`

---

### Entry 6 — UDP TURN Probing, `MainTabsFragment` Migration & Settings Cleanup

> [!NOTE] **Developer Prompt**
> Resolve the `FIXME` items in `TurnServerValidator` and `StunServerValidator` to probe TURN servers with a real UDP RFC 5389 Binding Request (without passing error message strings), migrate `MainTabsFragment` to extend `BaseFragment`, and commit all changes into separate related commits.

> [!TIP] **Agent Response**
> - Extracted package-private `StunServerValidator.probeUdpBinding(host, port)` throwing STUN-specific `InvalidServerException`s directly, and updated `TurnServerValidator` to call it and rethrow with TURN-specific messages (preserving cause).
> - Made `BaseFragment.viewModelClass()` optional (`@Nullable`, returning `null` by default) and migrated `MainTabsFragment` to extend `BaseFragment`.
> - Committed the developer's cleanup in `SettingsFragment` (removed redundant `(ViewGroup)` cast) and `SettingsViewModel` (removed unused `syntaxErrorIfInvalid` helper).
> - Verified `./gradlew testDebugUnitTest --offline` passed.

**Resulting Commits:**
- `9034586` — `fix(validation): probe TURN server via shared UDP Binding Request`
- `21aa2fd` — `refactor(ui): make BaseFragment ViewModel optional and migrate MainTabsFragment`
- `63fc54e` — `chore(settings): remove redundant ViewGroup cast and unused syntaxErrorIfInvalid helper`

---

### Entry 7 — Simplify `SettingsViewModel` & Use `Runnable` in `TextObserver`

> [!NOTE] **Developer Prompt**
> Simplify `SettingsViewModel` by removing unnecessary pre-validation URL normalization and the `ParsedInputs` record, replace the custom `TextObserver.OnChange` interface with `Runnable`, and commit the changes in separate commits.

> [!TIP] **Agent Response**
> - Simplified `SettingsViewModel` by removing `ParsedInputs`, `parseInputs(...)`, `SignalingOutcome`, `resolveSignalingError(...)`, and redundant pre-validation `normalizeUrl(...)` calls in favor of a shared `ValidationOutcome` record and `validateAsync(Supplier<String>)` helper.
> - Included the developer's removal of `resetSaveEvent()` in `SettingsViewModel` and its call in `SettingsFragment.renderSavedState()`.
> - Replaced `TextObserver.OnChange` with `java.lang.Runnable` in `TextObserver.java`.
> - Verified `./gradlew testDebugUnitTest --offline` passed.

**Resulting Commits:**
- `5c15862` — `refactor(settings): simplify parallel server validation and remove resetSaveEvent call`
- `972681d` — `refactor(ui): replace custom TextObserver.OnChange interface with Runnable`

---

### Entry 8 — Deduplicate ICE Probing & Rename `remote.validation` to `remote.probe`

> [!NOTE] **Developer Prompt**
> Extract all duplicated logic between the STUN and TURN validators into the STUN class so TURN reuses it cleanly, rename the `validation` package to `probe`, rename `*ServerValidator` classes to `*ServerProber` and `InvalidServerException` to `ServerProbeException`, and commit the changes.

> [!TIP] **Agent Response**
> - Extracted package-private `normalizeIceUrl(...)`, `Endpoint(host, port)`, and `parseEndpoint(...)` into `StunServerProber`, and updated `TurnServerProber` to reuse them along with `StunServerProber.ProbeResult`.
> - Renamed `remote.validation` → `remote.probe`, `SignalingServerValidator` → `SignalingServerProber`, `StunServerValidator` → `StunServerProber`, `TurnServerValidator` → `TurnServerProber`, `InvalidServerException` → `ServerProbeException`, and `SignalingServerValidatorTest` → `SignalingServerProberTest`, updating all ViewModel callers.
> - Verified zero old references remain and `./gradlew testDebugUnitTest --offline` passed.

**Resulting Commit:** `369eed0` — `refactor(probe): deduplicate ICE probing and rename validation package to probe`

---

### Entry 9 — Simplify `UserDirectoryAdapter`, `HomeFragment` & `HomeViewModel`

> [!NOTE] **Developer Prompt**
> Resolve or answer the `TODO` and `FIXME` items across `UserDirectoryAdapter`, `HomeFragment`, and `HomeViewModel`, then commit the changes separately.

> [!TIP] **Agent Response**
> - Replaced `UserDirectoryAdapter.OnCallClickListener` with `java.util.function.Consumer<User>` and tightened `bindAvailability(...)` to single-line `if/else`.
> - In `HomeFragment`, answered that `SwipeRefreshLayout` has no XML attributes for spinner/progress background colors (removed the `TODO`), extracted `onConnectionErrorChanged(...)`, `shouldDelayEmptyState(...)`, and `updateEmptyState(...)` (deduplicating `adapter.submitList(...)`), updated `viewModel.startSession()`, and removed the unused `Bundle` import.
> - In `HomeViewModel`, removed the `fallbackServerUrl` argument from `startSession()`, removed `publishFilteredState()`, made `filterAndSort(...)` and `buildUiState(...)` instance methods, and included the developer's `connectionError` → `hasConnectionError` rename and removal of unused `getSelfDisplayName()` / `getSelfImage()` methods.
> - Updated `HomeViewModelTest` to test the instance methods with mocked dependencies. Verified `./gradlew testDebugUnitTest --offline` passed.

**Resulting Commits:**
- `9f70411` — `refactor(ui): replace UserDirectoryAdapter.OnCallClickListener with Consumer<User>`
- `dfb1b7f` — `refactor(home): simplify HomeViewModel and HomeFragment state/error handling`

---

### Entry 10 — Refactor `RecentsFragment` & Simplify `RecentsViewModel`

> [!NOTE] **Developer Prompt**
> Resolve the new `TODO` items in `RecentsFragment` and `RecentsViewModel`, then commit the changes.

> [!TIP] **Agent Response**
> - Split `RecentsFragment.renderUiState(...)` into `updateCallCount(...)`, `shouldDelayEmptyState(...)`, `updateEmptyState(...)`, and `updateClearButton(...)`, deduplicating `adapter.submitList(state.items())`.
> - Updated `RecentsViewModel.loadSessionsForFilter(...)` to compute `System.currentTimeMillis()` internally instead of taking a `nowMillis` argument.
> - Included the developer's removal of the unused `UserPreferences` dependency and unused `getSelfDisplayName()` / `getSelfImage()` methods in `RecentsViewModel`.
> - Verified `./gradlew testDebugUnitTest --offline` passed.

**Resulting Commit:** `bd00e45` — `refactor(recents): split RecentsFragment.renderUiState and simplify RecentsViewModel`

---

### Entry 11 — Require TURN Credentials & Guard Incomplete ICE Servers

> [!NOTE] **Developer Prompt**
> Diagnose why `PeerConnectionFactory.createPeerConnection(...)` returned `null` (TURN URLs without username/credential cause native libwebrtc to reject the config). Add guards requiring TURN username and credential with inline field errors, skip incomplete TURN entries in `WebRtcConfig`, and commit only those changes.

> [!TIP] **Agent Response**
> - Updated `WebRtcConfig.buildIceServers(...)` to append a `turn:` / `turns:` `IceServer` only when URL, username, and credential are all non-blank.
> - Added `turn_username_error_required` and `turn_credential_error_required` strings and wired inline error display and text-change clearing on `tilTurnUsername` / `tilTurnCredential` across `TurnServerViewModel`, `TurnServerFragment`, `SettingsViewModel`, and `SettingsFragment`.
> - Added a unit test in `WebRtcClientTest` verifying incomplete TURN entries are skipped. Verified `./gradlew testDebugUnitTest --offline` passed.

**Resulting Commit:** `4e017f1` — `fix(webrtc): require TURN credentials and skip incomplete TURN ICE servers`

---

### Entry 12 — Refactor `IncomingCallFragment` & `IncomingCallViewModel`

> [!NOTE] **Developer Prompt**
> Resolve all `TODO` items in `IncomingCallFragment` and `IncomingCallViewModel`, then commit the changes.

> [!TIP] **Agent Response**
> - In `IncomingCallFragment`, renamed `setActionsEnabled(boolean)` to `disableActions()`, extracted `onPermissionsGranted()` from the `permissionLauncher` callback, renamed `requestPermissionsAndAccept(boolean)` to `acceptCall(boolean)`, and extracted `getMissingPermissions(boolean)`.
> - In `IncomingCallViewModel`, explained why keeping the initial `updateState(new Stage.Ringing(), "", null, mediaType)` prevents showing stale `VIDEO` defaults while the caller lookup runs asynchronously, and replaced `implements CallRemoteService.Listener` with a private `callListener` field.
> - Verified `./gradlew testDebugUnitTest --offline` and `./gradlew compileDebugJavaWithJavac --offline` passed.

**Resulting Commit:** `bf2c8d4` — `refactor(incoming-call): extract permission/listener helpers and disableActions()`

---

### Entry 13 — Align Settings Theme View IDs & Comments

> [!NOTE] **Developer Prompt**
> Check whether the Settings theme item names and texts match the actual themes, fix mismatches, and commit the changes.

> [!TIP] **Agent Response**
> - Renamed outdated `Cyberpunk`, `Crimson`, and `Arctic` view IDs in `fragment_settings.xml` and all 12 binding references in `SettingsFragment.java` to `Nordic`, `Ocean`, and `Orchid` to match `UserPreferences` / `ThemeManager`.
> - Updated XML comments to `Twilight Berry`, `Crimson Obsidian`, and `Emerald Night`, and verified the displayed strings in `strings.xml` already match the actual palette colors in `colors.xml`.
> - Verified `./gradlew compileDebugJavaWithJavac --offline` passed.

**Resulting Commit:** `5b30d30` — `refactor(settings): align theme card view IDs and comments with UserPreferences`

---

### Entry 14 — Refactor `OutgoingCallFragment` & `OutgoingCallViewModel`

> [!NOTE] **Developer Prompt**
> Resolve all `TODO` items in `OutgoingCallFragment` and `OutgoingCallViewModel`, then commit the changes.

> [!TIP] **Agent Response**
> - Moved the 4 hardcoded call control toggle colors from `OutgoingCallFragment` into `colors.xml` (`call_control_active_bg`, `call_control_active_fg`, `call_control_inactive_bg`, `call_control_inactive_fg`).
> - In `OutgoingCallFragment`, extracted `onPermissionsGranted()` and `getMissingPermissions()`, renamed `requestPermissionsAndStartCall(UUID)` to `startCall(UUID)`, and included the developer's simplification of `observeConnectionError()` to an `onConnectionError(Boolean)` method reference.
> - In `OutgoingCallViewModel`, replaced `implements CallRemoteService.Listener` with a private `callListener` field and replaced `final long[] elapsed = {0L}` with `AtomicLong`.
> - Verified `./gradlew testDebugUnitTest --offline` passed.

**Resulting Commit:** `9075dc8` — `refactor(outgoing-call): extract helpers, move toggle colors to resources, and use AtomicLong`

---

### Entry 15 — Replace `RecentsAdapter.OnCallBackListener` with `Consumer<CallHistoryItem>`

> [!NOTE] **Developer Prompt**
> Resolve the `TODO` in `RecentsAdapter` by replacing `OnCallBackListener` with `Consumer`, then commit the changes.

> [!TIP] **Agent Response**
> - Removed `RecentsAdapter.OnCallBackListener` and replaced it with `java.util.function.Consumer<CallHistoryItem>` (`listener.accept(item)`).
> - Verified `./gradlew compileDebugJavaWithJavac --offline` passed.

**Resulting Commit:** `d1d2463` — `refactor(ui): replace RecentsAdapter.OnCallBackListener with Consumer<CallHistoryItem>`

---

### Entry 16 — Local Video State Listener, Javadocs & `README.md` Update

> [!NOTE] **Developer Prompt**
> Resolve all new `TODO` items (add Javadocs in `OutgoingCallFragment` / `OutgoingCallViewModel`, add a local video state listener matching remote video, remove redundant renderer/visibility calls), and commit all current changes.

> [!TIP] **Agent Response**
> - Added Javadoc comments to video/call helper methods in `OutgoingCallFragment` and `OutgoingCallViewModel`.
> - Added `WebRtcListener.onLocalVideoEnabledChanged(boolean)`, emitted/replayed it from `WebRtcClient` (`setCameraEnabled`, `registerListener`, `startLocalMedia`), and removed redundant `initializeVideoRenderers()` and `updateLocalVideoVisibility(...)` calls in `OutgoingCallFragment` (keeping `updateRemoteVideoVisibility(...)` in `attachRemoteVideoTrack` to handle ordering).
> - Included the developer's rewrite of `README.md` describing the P2P architecture, signaling server role, STUN/TURN support, and current limitations.
> - Verified `./gradlew testDebugUnitTest --offline` passed.

**Resulting Commit:** `3538a50` — `refactor(webrtc): add local video state listener, Javadocs, and update README`

---

### Entry 17 — WebRTC Javadocs & Extract `MediaStateChannel` and `WebRtcEngine`

> [!NOTE] **Developer Prompt**
> Resolve all Javadoc `TODO` items in the WebRTC package, extract `MediaStateChannel` and `WebRtcEngine` to make `WebRtcClient` shorter and clearer, and commit the changes into separate commits.

> [!TIP] **Agent Response**
> - Added Javadoc comments across `IceNegotiator`, `SdpNegotiator`, `LocalMediaSession`, and `WebRtcClient`.
> - Extracted `MediaStateChannel` (camera-state `"media-state"` `DataChannel` sync, notifications, replay, and cleanup) and `WebRtcEngine` (`PeerConnectionFactory`, `JavaAudioDeviceModule`, and `EglBase` lifecycle), reducing `WebRtcClient` from 545 to 396 lines.
> - Verified `./gradlew testDebugUnitTest --offline` passed.

**Resulting Commits:**
- `8f3aae0` — `docs(webrtc): add Javadoc comments to ICE, SDP, and local media helpers`
- `d8b98ae` — `refactor(webrtc): extract MediaStateChannel and WebRtcEngine from WebRtcClient`

---

### Entry 18 — Fix Local PiP Rounded Corners with `VideoTextureViewRenderer`

> [!NOTE] **Developer Prompt**
> Fix the local video PiP corners so they are clipped cleanly inside `pipCard`'s rounded corners and stroke, then commit all changes, push to remote, merge into `main`, and close issue `#5`.

> [!TIP] **Agent Response**
> - Added `VideoTextureViewRenderer` (`TextureView` + `org.webrtc.EglRenderer`) so the local PiP video renders inside the normal view hierarchy and is clipped cleanly by `pipCard`'s `24dp` radius and `1dp` stroke on all Android versions.
> - Switched `localVideoView` in `fragment_outgoing_call.xml` to `VideoTextureViewRenderer` and simplified its setup in `OutgoingCallFragment` (removing the `ViewOutlineProvider` workaround).
> - Included the developer's `README.md` addition documenting the Socket.IO `register` and `users_update` flow. Verified `./gradlew compileDebugJavaWithJavac --offline` passed.

**Resulting Commit:** `a5fcf1f` — `fix(ui): render local PiP video with TextureView and update README`
