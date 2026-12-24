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
