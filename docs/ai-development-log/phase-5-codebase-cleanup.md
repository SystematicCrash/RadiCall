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
