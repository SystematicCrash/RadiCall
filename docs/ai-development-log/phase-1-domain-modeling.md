# Phase 1 — Domain Modeling (`feat/domain-modeling`)

Related Issue: `#1` — *Domain modeling and core model classes* (Merged into `main` via `6cbbc78`)

---


### Entry 1 — Repository Creation & Starter Project

> [!NOTE] **Developer Prompt**
> Create a new repository named `MeetSmoke`, which will be an online meeting Android application written in Java using the Views framework, and clone it into the current directory. Commit the current changes and push once completed.

> [!TIP] **Agent Response**
> - Created the public GitHub repository `SystematicCrash/MeetSmoke`, cloned it locally, and scaffolded a minimal Android Java + Views starter app (`com.meetsmoke.app`, Gradle `8.14`, AGP `8.11.1`, Java `17`, ViewBinding, Material 3).
> - Verified the initial project structure and pushed `main` to `origin`.

**Resulting Commits:**
- `da4ee51` — `Initial commit`
- `952cc8d` — `Scaffold minimal Android Java and Views starter project`

---

### Entry 2 — Issue & Feature Branch Creation

> [!NOTE] **Developer Prompt**
> Create a new issue in the repository for domain modeling and defining the model classes in the project. Create its corresponding branch and check it out.

> [!TIP] **Agent Response**
> - Created GitHub Issue `#1` (*Domain modeling and core model classes*) and created/checked out branch `1-domain-modeling-and-core-model-classes` from `main`.

**Resulting Commit:** *No code commit (GitHub issue and branch setup).*

---

### Entry 3 — Extracting Models from Signaling Server

> [!NOTE] **Developer Prompt**
> Look at `~/Documents/Code/Projects/signaling-websocket-io`, extract the models required for this project, and create Java `record` classes based on them in the `domain` directory.

> [!TIP] **Agent Response**
> - Inspected the Node/Socket.IO signaling server contract (`constants.js`, `schemas.js`, `users.js`, `calls.js`, `signaling.js`, `openapi.js`).
> - Generated initial Java `record` models, signaling enums, and unit tests in `com.meetsmoke.app.domain`.

**Resulting Commits:** *Included in `ef64c74` and `74fec8b`.*

---

### Entry 4 — Gradle Mirror Configuration

> [!NOTE] **Developer Prompt**
> Add the `maven.myket.ir` mirror to the Gradle settings for plugins and dependencies.

> [!TIP] **Agent Response**
> - Added `https://maven.myket.ir` to both `pluginManagement` and `dependencyResolutionManagement` in `settings.gradle`.
> - Verified `./gradlew assembleDebug testDebugUnitTest` succeeded (6/6 tests passing).

**Resulting Commit:** *Included in `fc16622`.*

---

### Entry 5 — Branch Naming Convention

> [!NOTE] **Developer Prompt**
> Use prefixes for branch names—such as `feat`, `refactor`, and `fix`—instead of issue IDs. Rename the current branch to `feat/domain-modeling`, and rename the remote branch accordingly.

> [!TIP] **Agent Response**
> - Renamed the local branch from `1-domain-modeling-and-core-model-classes` to `feat/domain-modeling`, pushed it to `origin`, and deleted the old remote branch.

**Resulting Commit:** *No code commit (branch rename only).*

---

### Entry 6 — `@NotNull` Annotations on Records

> [!NOTE] **Developer Prompt**
> Use `@NotNull` annotations instead of compact constructors in the `record` classes.

> [!TIP] **Agent Response**
> - Added `org.jetbrains:annotations:23.0.0` to `gradle/libs.versions.toml` and `app/build.gradle`.
> - Removed compact constructors across all 13 records in favor of `@NotNull` / `@Nullable` annotations and removed the unused `DomainValidation` helper.

**Resulting Commits:** *Included in `ef64c74` and `74fec8b`.*

---

### Entry 7 — Feature Subpackages Under `domain`

> [!NOTE] **Developer Prompt**
> Organize the models into separate subpackages under `domain` based on their domain area (for example, separate packages for `calls`, `users`, and so on).

> [!TIP] **Agent Response**
> - Reorganized classes into `domain.users`, `domain.calls`, and `domain.signaling`, updating imports and unit tests.

**Resulting Commits:** *Included in `ef64c74` and `74fec8b`.*

---

### Entry 8 — Local Storage Architecture Discussion

> [!NOTE] **Developer Prompt**
> Do you think we need a database for this project, or is using `SharedPreferences` enough?

> [!TIP] **Agent Response**
> - Explained that `SharedPreferences` is sufficient for ephemeral settings (`userId`, `displayName`, server URL), whereas **Room (SQLite)** is needed if the app persists relational/append-only history such as call recents (since the signaling server discards ended calls) or saved contacts.

**Resulting Commit:** *No commit (architecture discussion).*

---

### Entry 9 — Separating `domain` Models and `remote` DTOs

> [!NOTE] **Developer Prompt**
> Right now you have mixed up the DTOs and domain classes inside the `domain` package—separate them. Keep the domain classes that will be used as database models in the `domain` package, create a separate top-level package named `remote`, and put the DTO record classes under it while preserving subpackaging by feature.

> [!TIP] **Agent Response**
> - Kept persistence/domain models in `domain.{users,calls}` and moved wire DTOs to `remote.{users,calls,signaling,health}`, adding `UserDto` with `toDomain()` mapping.

**Resulting Commits:** *Included in `ef64c74` and `74fec8b`.*

---

### Entry 10 — Moving `CallEndReason` to `remote`

> [!NOTE] **Developer Prompt**
> The `CallEndReason` enum is not used at the domain level; move it to the `remote` package as well. You should notice straightforward details like this on your own.

> [!TIP] **Agent Response**
> - Moved `CallEndReason` to `com.meetsmoke.app.remote.calls`, cleaned up imports, and verified `assembleDebug` and `testDebugUnitTest` (6/6 tests passing).

**Resulting Commit:** *Included in `74fec8b` (later replaced by `CallOutcome` in Entry 12).*

---

### Entry 11 — Complete Call History Domain Modeling

> [!NOTE] **Developer Prompt**
> We need a complete history of performed, ended, and rejected calls as well as call requests. Even though notification DTOs live in the `remote` package, we also need enough information in the `domain` layer to store a call in the database for call history (whether it was rejected, ended normally, timed out, and so on). The current `CallSession` model does not cover this, so update it to represent the full lifecycle of a call.

> [!TIP] **Agent Response**
> - Added `CallDirection` (`OUTGOING`, `INCOMING`) and `CallOutcome` (`REJECTED`, `CANCELED`, `TIMEOUT`, `ENDED`, `PEER_DISCONNECTED`).
> - Expanded `CallSession` with `direction`, `outcome`, `endedAtMillis`, `outgoing(...)` / `incoming(...)` factories, `accept(...)` / `end(...)` transitions, `wasAnswered()`, and `durationMillis()`, plus `toDomain(...)` mappers on `MakeCallRequest` and `IncomingCall`.

**Resulting Commits:** *Included in `ef64c74` and `74fec8b`.*

---

### Entry 12 — Removing Duplicate `CallEndReason`

> [!NOTE] **Developer Prompt**
> `CallEndReason` is completely duplicated; replace its usage with `CallOutcome`.

> [!TIP] **Agent Response**
> - Deleted `CallEndReason` and updated `CallEnded` and `RemoteDtosTest` to use `CallOutcome`.
> - Verified `assembleDebug` and `testDebugUnitTest` (7/7 tests passing).

**Resulting Commit:** *Included in `74fec8b`.*

---

### Entry 13 — Committing `domain` and `remote` Layers

> [!NOTE] **Developer Prompt**
> Commit the changes in two separate commits: one for the `domain` layer and one for the `remote` layer.

> [!TIP] **Agent Response**
> - Created two cleanly scoped commits on `feat/domain-modeling`.

**Resulting Commits:**
- `ef64c74` — `feat(domain): add user and call domain models with call history support`
- `74fec8b` — `feat(remote): add signaling, user, call, and health DTOs`

---

### Entry 14 — Adding Room & Migration Schema Export

> [!NOTE] **Developer Prompt**
> Add the Room dependency and configure it to migrate tables.

> [!TIP] **Agent Response**
> - Added Room `2.8.4` (`room-runtime`, `room-compiler`, `room-testing`) and the `androidx.room` Gradle plugin with `schemaDirectory "$projectDir/schemas"` for migration schema exports.
> - Verified `assembleDebug` and `testDebugUnitTest` (7/7 tests passing).

**Resulting Commit:** *Included in `fc16622`.*

---

### Entry 15 — Adding the `local` Layer with Room & MapStruct

> [!NOTE] **Developer Prompt**
> Add a top-level `local` package to define DAOs, database classes, and entities under it. Also use mappers (using the MapStruct library) to map entities to domain objects and back.

> [!TIP] **Agent Response**
> - Added MapStruct `1.6.3` (`mapstruct`, `mapstruct-processor`) and created `local.database` (`MeetSmokeDatabase`, `RoomTypeConverters`), `local.users` (`UserEntity`, `UserDao`, `UserEntityMapper`), and `local.calls` (`CallSessionEntity`, `CallSessionDao`, `CallSessionEntityMapper`), plus `LocalMappersAndConvertersTest`.

**Resulting Commit:** *Included in `fc16622`.*

---

### Entry 16 — Adding Lombok for Local Layer Boilerplate

> [!NOTE] **Developer Prompt**
> Use Lombok for getters, setters, and constructors instead of boilerplate code.

> [!TIP] **Agent Response**
> - Added Lombok `1.18.36` and `lombok-mapstruct-binding` `0.2.0` with proper annotation processor ordering before MapStruct and Room.
> - Refactored `UserEntity`, `CallSessionEntity`, and `RoomTypeConverters` to use `@Getter`, `@Setter`, `@AllArgsConstructor`, `@EqualsAndHashCode`, and `@NoArgsConstructor`.

**Resulting Commit:** *Included in `fc16622`.*

---

### Entry 17 — Project Naming & Renaming to `SmokeMeet`

> [!NOTE] **Developer Prompt**
> Suggest a cool name for this project. What about `SmokeMeet` instead of `MeetSmoke`? Yes—first commit the current changes, then update every `MeetSmoke` occurrence to `SmokeMeet` without breaking the code, and rename the GitHub repository as well.

> [!TIP] **Agent Response**
> - Committed the `local` layer (`fc16622`).
> - Renamed the project, package (`com.smokemeet.app`), database (`SmokeMeetDatabase`), resources, tests, and README from `MeetSmoke` to `SmokeMeet`, and renamed the GitHub repository to `SystematicCrash/SmokeMeet`.

**Resulting Commits:**
- `fc16622` — `feat(local): add Room database, entities, DAOs, MapStruct mappers, and Lombok setup`
- `e459827` — `refactor: rename project and package from MeetSmoke to SmokeMeet`

---

### Entry 18 — Ignoring Module Build Directories & Pushing

> [!NOTE] **Developer Prompt**
> Done. Also add `app/build` to `.gitignore`.

> [!TIP] **Agent Response**
> - Updated `.gitignore` (`/build` → `build/`), pointed the `origin` remote to `git@github.com:SystematicCrash/SmokeMeet.git`, committed, and pushed `feat/domain-modeling`.

**Resulting Commit:** `0d7a6a8` — `chore: ignore module build directories in gitignore`

---

## Session 2 — Data Layer Refactor, Repositories, Hilt DI & Documentation

### Entry 19 — Data Package Restructure & Repository Layer

> [!NOTE] **Developer Prompt**
> Move the `remote` and `local` packages under a new package called `data`. Add domain model repository interfaces in the `domain` package, and implement these repositories in the `data/repository` package. Some of the repository functionalities are related to the server and network—leave them unimplemented for now by adding a `TODO` comment in the method implementation and returning `null` if needed, while using DAOs for local database actions in the repositories. Note that we are going to add Dependency Injection to this project later, so inject the repository dependencies through their constructors for now; we will configure DI later.

> [!TIP] **Agent Response**
> - Moved `com.smokemeet.app.remote` and `com.smokemeet.app.local` (along with their unit tests and Room schema directory) under `com.smokemeet.app.data`, updating all package declarations and imports.
> - Added domain repository contracts `UserRepository` (`domain/users`) and `CallSessionRepository` (`domain/calls`).
> - Implemented `UserRepositoryImpl` and `CallSessionRepositoryImpl` in `data/repository` with constructor-injected DAOs and MapStruct mappers for local operations, and `TODO` stubs returning `null` for remote signaling operations.
> - Added `UserRepositoryImplTest` and `CallSessionRepositoryImplTest` using in-memory fake DAOs; verified `./gradlew testDebugUnitTest assembleDebug` passed (14/14 unit tests).

**Resulting Commit:** `0a62c69` — `feat(data): move remote and local under data and add repository layer`

---

### Entry 20 — Dagger Hilt Dependency Injection Setup

> [!NOTE] **Developer Prompt**
> Commit the current changes, add the Hilt dependency, and configure it so it is ready to use.

> [!TIP] **Agent Response**
> - Committed the repository layer changes (`0a62c69`).
> - Added Dagger Hilt `2.57.2` (`hilt-android`, `hilt-compiler`, and `com.google.dagger.hilt.android` plugin) in `gradle/libs.versions.toml`, root `build.gradle`, and `app/build.gradle`.
> - Created `SmokeMeetApplication` (`@HiltAndroidApp`), registered it in `AndroidManifest.xml`, and annotated `MainActivity` with `@AndroidEntryPoint`.
> - Added `@Singleton` and explicit `@Inject` constructors on `UserRepositoryImpl` and `CallSessionRepositoryImpl`.
> - Created `DatabaseModule` (providing `SmokeMeetDatabase`, `UserDao`, `CallSessionDao`, `UserEntityMapper`, and `CallSessionEntityMapper`) and `RepositoryModule` (binding `UserRepository` and `CallSessionRepository`) under `com.smokemeet.app.di`.
> - Verified `./gradlew testDebugUnitTest assembleDebug` passed with Hilt annotation processing and all 14 JVM unit tests green.

**Resulting Commit:** `5484149` — `feat(di): configure Dagger Hilt for application, database, and repositories`

---

### Entry 21 — AI Development Log Setup

> [!NOTE] **Developer Prompt**
> Commit the current changes. Add a `docs` directory to the project and create a Markdown file inside it. I want to record all the requests and responses we have had—and will have in the future—inside this file to show readers how I developed this project using an AI agent. Format each of my prompts as a well-structured Markdown dialog component (with grammatical issues fixed), and add the resulting commit message underneath each entry to show which commit the prompt produced. Choose a good name for this file. From now on, every prompt and every change will be logged there in the same format.

> [!TIP] **Agent Response**
> - Committed the Hilt dependency injection setup (`5484149`).
> - Created `docs/ai-development-log.md` to track all developer prompts, agent response summaries, and resulting commits going forward.

**Resulting Commit:** *Combined with Entry 22.*

---

### Entry 22 — Backfilling Session 1 History

> [!NOTE] **Developer Prompt**
> Can you access the previous sessions? Previously I had another session named `MeetSmoke` where I had a conversation with you—it would be great to access those messages and add them to `ai-development-log.md` as well.

> [!TIP] **Agent Response**
> - Retrieved the full transcript of the earlier `MeetSmoke` session (`324395a3-aa27-4dcc-813d-3581d0afae18`) via `ConversationService` and the local session logs.
> - Backfilled all 18 entries from Session 1 (repository scaffolding, signaling model extraction, `domain`/`remote`/`local` layers, Room + MapStruct + Lombok setup, and renaming `MeetSmoke` to `SmokeMeet`) into `docs/ai-development-log.md` alongside Session 2.

**Resulting Commit:** *Included in `docs: add AI development log and ignore .openidea`.*

---

### Entry 23 — Merging Domain Modeling & Opening Socket.IO + WebRTC Issue

> [!NOTE] **Developer Prompt**
> Commit, push, and merge the branch, then close the issue. Open a new issue for the Socket.IO and WebRTC client-side implementations, create its corresponding branch, and check it out.

> [!TIP] **Agent Response**
> - Committed `.gitignore` (`.openidea`) and `docs/ai-development-log.md` on `feat/domain-modeling`.
> - Pushed `feat/domain-modeling` to `origin`, merged it into `main`, and pushed `main`.
> - Closed Issue `#1` (*Domain modeling and core model classes*) as completed.
> - Opened a new GitHub issue for the Socket.IO and WebRTC client-side implementation and checked out the new branch `feat/socketio-webrtc-client` from `main`.

**Resulting Commit:** `docs: add AI development log and ignore .openidea` (followed by merge into `main`)

---
