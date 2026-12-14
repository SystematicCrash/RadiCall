# SmokeMeet AI Development Log

This log documents the step-by-step development of **SmokeMeet** (originally **MeetSmoke**) using an AI coding agent. Each entry records the developer prompt (cleaned up for grammar), a summary of the agent's response and changes, and the resulting Git commit.

---

## Session 1 — Project Setup, Domain Modeling, Remote DTOs & Local Persistence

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

### Entry 24 — Project Rules, Socket.IO Client & Remote DTO Organization

> [!NOTE] **Developer Prompt**
> Only update `ai-development-log.md` after a commit, combining the related user prompts per commit, and persist the project conventions via `/learn`. Add the Socket.IO client dependency, create a `socket` subpackage under `remote`, and create a class to connect to a given server and emit a given event name with a given request. Reorganize the `data.remote` subpackages by moving all DTO and record subpackages under a `dto` package beside `socket`, apply the changes, and commit.

> [!TIP] **Agent Response**
> - Created `AGENTS.md` at the repository root capturing the post-commit `docs/ai-development-log.md` workflow, prefixed branch naming, and architecture/Java conventions.
> - Added `io.socket:socket.io-client:2.1.2` in `gradle/libs.versions.toml` and `app/build.gradle`.
> - Added `SocketClient` (`@Singleton`, `@Inject` constructor + `SocketFactory` for testing, `connect`, `disconnect`, `isConnected`, `emit`, `on`/`off`) and `SocketPayloadConverter` under `com.smokemeet.app.data.remote.socket`, preserving `JSONObject.NULL` for nullable record fields.
> - Moved `calls`, `health`, `signaling`, and `users` DTO packages (plus `RemoteDtosTest`) under `com.smokemeet.app.data.remote.dto` beside `socket`, updating all package declarations and imports.
> - Added `SocketClientTest` and verified `./gradlew testDebugUnitTest assembleDebug` passed (17/17 JVM unit tests).

**Resulting Commit:** `a119ab0` — `feat(remote): add Socket.IO client, reorganize DTOs, and add AGENTS.md`

---

### Entry 25 — `SocketEvent` Enum, `SocketPayload` Contract & API 24 Compatibility

> [!NOTE] **Developer Prompt**
> Fix the API compatibility mismatch in `SocketPayloadConverter` because `getClass().isRecord()` cannot be used below API 34. Also consider whether using enum instances for event names instead of raw strings—and a shared supertype over all event payloads to guarantee serializability—would be better, then implement and commit those changes.

> [!TIP] **Agent Response**
> - Removed API 34+ `isRecord()` / `RecordComponent` reflection so JSON serialization works cleanly down to `minSdk 24` with zero `NewApi` lint issues.
> - Added `SocketPayload` (`toJson()`) and `JsonPayloads` (`of(...)`, `empty()`, preserving `JSONObject.NULL` for nullable fields) under `com.smokemeet.app.data.remote.dto`, and implemented `SocketPayload` on `RegisterRequest`, `MakeCallRequest`, `CallActionRequest`, `SessionDescription`, and `IceCandidate`.
> - Added the `SocketEvent` enum under `com.smokemeet.app.data.remote.socket` covering lifecycle (`CONNECT`, `DISCONNECT`, `CONNECT_ERROR`) and signaling events, updated `SocketClient` (`emit`, `on`, `off`) to use `SocketEvent` and `SocketPayload`, and removed `SocketPayloadConverter`.
> - Updated `SocketClientTest` and verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (17/17 JVM unit tests, zero `NewApi` lint errors).

**Resulting Commit:** `5921f3a` — `feat(remote): add SocketEvent enum and SocketPayload serialization`

---

### Entry 26 — Socket.IO Repository Operations, Global Style Rules & `DEFAULT_OPTIONS` Cleanup

> [!NOTE] **Developer Prompt**
> Implement the unimplemented remote methods in `UserRepositoryImpl` and `CallSessionRepositoryImpl` using the new Socket.IO APIs. Also persist my global coding conventions via `/learn` (keep function parameters inline unless too long for the screen, keep short call arguments on one line or wrap <= 3 moderately long arguments together on one indented line, and use `var` for simple/obvious local variable types while keeping explicit types for complex or non-obvious ones). Resolve the remaining `TODO` items and commit.

> [!TIP] **Agent Response**
> - Added `SocketJsonParser`, `SocketClient.emitForAck(...)`, and persistent listener attachment across `connect(...)` calls in `com.smokemeet.app.data.remote.socket`.
> - Implemented `registerUser` and `fetchOnlineUsers` (plus `USERS_UPDATE` / `DISCONNECT` sync) in `UserRepositoryImpl`, and `startCall`, `acceptCall`, `rejectCall`, `cancelCall`, and `endCall` (plus `CALL_ACCEPTED` / `CALL_ENDED` sync) in `CallSessionRepositoryImpl`.
> - Saved the global formatting and `var` conventions to `~/.gemini/GEMINI.md` after proposal review.
> - Resolved the `SocketClient` `TODO` by replacing `defaultOptions()` per-call allocation with a static `DEFAULT_OPTIONS` field built via `IO.Options.builder()`, and applied the new style rules across the modified files.
> - Updated `SocketClientTest`, `UserRepositoryImplTest`, and `CallSessionRepositoryImplTest`; verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (22/22 JVM unit tests).

**Resulting Commit:** `298a87e` — `feat(data): implement Socket.IO repository operations and resolve TODOs`

---

### Entry 27 — Project-Wide Code Style Alignment

> [!NOTE] **Developer Prompt**
> Update the project based on the coding conventions we discussed, then commit.

> [!TIP] **Agent Response**
> - Updated main sources (`MainActivity`, `DatabaseModule`, `RepositoryModule`, `CallSessionRepository`, `RoomTypeConverters`, `MakeCallRequest`, `JsonPayloads`, `SocketJsonParser`) and test sources (`ExampleInstrumentedTest`, `DomainModelsTest`, `RemoteDtosTest`, `LocalMappersAndConvertersTest`, `SocketClientTest`, `UserRepositoryImplTest`, `CallSessionRepositoryImplTest`) to follow the `var`, single-line parameter, and call-argument wrapping rules.
> - Verified `./gradlew testDebugUnitTest compileDebugAndroidTestJavaWithJavac lintDebug assembleDebug` passed (22/22 JVM unit tests, `androidTest` compilation, and lint green).

**Resulting Commit:** `556a8d0` — `style: apply var and parameter/argument formatting conventions across project`

---

### Entry 28 — Remote Services Separation & Single-Click Unit Test Suite

> [!NOTE] **Developer Prompt**
> Add a single-click test runner in the `tests` package that works directly from Android Studio without manual class maintenance. Define domain-layer service interfaces for call server communication (start, stop/end, reject, accept, and socket event listener registration) and user registration/listener registration. Remove those server-facing methods from the repositories, implement the service interfaces in the data layer so services persist server results and lifecycle updates through the repositories, and commit.

> [!TIP] **Agent Response**
> - Added `AllUnitTests` with an auto-discovering JUnit 4 `@RunWith` `AutoDiscoverSuite` runner (and excluded it from unfiltered Gradle runs in `app/build.gradle` to avoid duplicate test execution) so Android Studio shows the gutter run button and runs all discovered unit tests in one click.
> - Defined `CallRemoteService` and `UserRemoteService` (with nested `Listener` contracts and `registerListener`/`unregisterListener`) in `domain`.
> - Removed server/socket methods from `UserRepository`/`UserRepositoryImpl` and `CallSessionRepository`/`CallSessionRepositoryImpl` so repositories handle only local persistence.
> - Implemented `CallRemoteServiceImpl` and `UserRemoteServiceImpl` in `data.service` (calling `CallSessionRepository` and `UserRepository` to persist command results and incoming server events), bound them in Hilt via `ServiceModule`, and added `UserRemoteServiceImplTest` and `CallRemoteServiceImplTest`.
> - Verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (22/22 JVM unit tests across 9 test classes).

**Resulting Commit:** `1585305` — `feat(remote): separate remote services from repositories and add test suite`


---

### Entry 29 — Jackson `SocketPayload` Codec & Per-DTO `fromJson`/`toJson`

> [!NOTE] **Developer Prompt**
> Integrate a JSON parser library for parsing JSON payloads instead of manual parsing in `SocketJsonParser`. Instead of Moshi with verbose custom adapters, use Jackson with reflection, and avoid redundant field validators for `@NotNull` DTO fields. Move all JSON serialization and deserialization into `SocketPayload` exposing generic `toJson()` and `fromJson`, extend `SocketPayload` across all DTO classes passing the DTO class as the generic type, remove `JsonPayloads` and `EmptyPayload` (using raw `JSONObject` for empty payloads), and expose `fromJson(args)` directly on each DTO class (e.g., `CallEnded.fromJson(args)`). Then commit the changes.

> [!TIP] **Agent Response**
> - Added `com.fasterxml.jackson.core:jackson-databind:2.13.5` (compatible with `minSdk 24`) in `gradle/libs.versions.toml` and `app/build.gradle`, and added `-keep class com.smokemeet.app.data.remote.dto.** { *; }` to `app/proguard-rules.pro`.
> - Converted all 12 remote DTOs from Java `record`s to Lombok `final` classes extending `SocketPayload<DtoClass>` with `@EqualsAndHashCode(callSuper = false)` and a static `fromJson(Object... args)` method on each DTO (plus `SignalingAck.fromAck(Object... args)`).
> - Moved the shared Jackson `ObjectMapper` (`PropertyAccessor.FIELD`/`CREATOR`, `FAIL_ON_UNKNOWN_PROPERTIES = false`, `FAIL_ON_NULL_FOR_PRIMITIVES = true`), `toJson()`, and `fromJson(Class<T>, Object...)` into `SocketPayload<T>`, and removed `SocketJsonParser`, `JsonPayloads`, and `EmptyPayload`.
> - Added raw `JSONObject` overloads on `SocketClient` (`emit` and `emitForAck`) and updated `UserRemoteServiceImpl`, `CallRemoteServiceImpl`, `SocketClientTest`, `UserRemoteServiceImplTest`, and `CallRemoteServiceImplTest` to use DTO `toJson()` / `fromJson(...)` and `new JSONObject()`.
> - Verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (22/22 JVM unit tests, 0 lint errors).

**Resulting Commit:** `627fbab` — `refactor(remote): replace manual JSON parsing with Jackson on SocketPayload DTOs`

---

### Entry 30 — Extract `CallRemoteServiceImpl` Socket Listeners to Method References

> [!NOTE] **Developer Prompt**
> Complete the TODO left in `CallRemoteServiceImpl` to extract all Socket.IO event listeners into separate methods in the class and reference them using method references, then commit the current changes.

> [!TIP] **Agent Response**
> - Extracted the inline Socket.IO listeners in `CallRemoteServiceImpl.registerSocketListeners()` into private methods `onIncomingCall(Object... args)`, `onCallAccepted(Object... args)`, and `onCallEnded(Object... args)`, and wired them via `this::onIncomingCall`, `this::onCallAccepted`, and `this::onCallEnded`.
> - Included the inline `requireSocket()` cleanup in `SocketClient.emit` and the `Entry 29` log update in `docs/ai-development-log.md`.
> - Verified `./gradlew testDebugUnitTest` passed (22/22 JVM unit tests, 0 failures, 0 ignored).

**Resulting Commit:** `584a423` — `refactor(remote): extract CallRemoteServiceImpl socket listeners to method references`

---

### Entry 31 — Add GetStream WebRTC Dependency & Promote `remote` Package

> [!NOTE] **Developer Prompt**
> Add the GetStream Android WebRTC dependency, evaluate moving `local` and `remote` out of `data` (keeping WebRTC beside Socket.IO in `remote`), apply the package restructure so `remote` sits at the top level alongside `data` and `domain`, and commit the changes.

> [!TIP] **Agent Response**
> - Added `io.getstream:stream-webrtc-android:1.3.10` in `gradle/libs.versions.toml` and `app/build.gradle`.
> - Moved `com.smokemeet.app.data.remote.*` to `com.smokemeet.app.remote.*` (`dto/`, `socket/`) and `com.smokemeet.app.data.service.*` to `com.smokemeet.app.remote.service.*` across main and unit test sources, keeping `data.local` and `data.repository` inside `data`.
> - Updated `di/ServiceModule.java`, `app/proguard-rules.pro` (`-keep class com.smokemeet.app.remote.dto.** { *; }`), and `AGENTS.md` layering rules to document `remote.*` (including future `remote.webrtc.*`).
> - Verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (22/22 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `db6a9a9` — `refactor(remote): add GetStream WebRTC dependency and move remote/service out of data`

---

### Entry 32 — WebRTC Connection Initialization, STUN Configuration, SDP Offering & ICE Candidates

> [!NOTE] **Developer Prompt**
> Start developing WebRTC connection initialization, SDP offering, and ICE candidate signaling using STUN servers to discover candidates outside the local network, move `RtcPeerConnection` and `WebRtcBackend` into separate files, and commit the changes.

> [!TIP] **Agent Response**
> - Added `WebRtcConfig` with default public STUN servers (`stun:stun.l.google.com:19302`, `stun:stun1.l.google.com:19302`), `SdpSemantics.UNIFIED_PLAN`, `IceTransportsType.ALL`, `ContinualGatheringPolicy.GATHER_CONTINUALLY`, and default offer `MediaConstraints`.
> - Implemented `WebRtcClient` (`@Singleton`, Hilt `@Inject`) with idempotent `initialize()`, `initializePeerConnection(UUID)`, `createOffer()`, local SDP application and `SocketEvent.OFFER` emission, `PeerConnection.Observer.onIceCandidate` mapping and `SocketEvent.ICE_CANDIDATE` emission over `SocketClient`, and `closePeerConnection()` / `dispose()`.
> - Added `NativeWebRtcBackend` (GetStream `PeerConnectionFactory`, `DefaultVideoEncoderFactory`, `DefaultVideoDecoderFactory`, `EglBase`), `SdpObserverAdapter`, and separate `WebRtcBackend` and `RtcPeerConnection` interfaces for JVM unit testability.
> - Added `android.permission.ACCESS_NETWORK_STATE` to `app/src/main/AndroidManifest.xml` and added 6 unit tests in `WebRtcClientTest`.
> - Verified `./gradlew clean testDebugUnitTest` passed (28/28 JVM unit tests, 0 failures, 0 ignored).

**Resulting Commit:** `d2d44ba` — `feat(webrtc): initialize PeerConnection with STUN servers, SDP offer, and ICE candidate signaling`

---

### Entry 33 — Rename `remote.socket` to `remote.socketio`

> [!NOTE] **Developer Prompt**
> Rename the `remote.socket` package and its classes to make the Socket.IO protocol explicit (`remote.socketio`, `SocketIoClient`, `SocketIoEvent`), and commit the changes.

> [!TIP] **Agent Response**
> - Moved `com.smokemeet.app.remote.socket` to `com.smokemeet.app.remote.socketio` in both main and test sources.
> - Renamed `SocketClient` → `SocketIoClient`, `SocketEvent` → `SocketIoEvent`, and `SocketClientTest` → `SocketIoClientTest`, and updated all references across `remote.service`, `remote.webrtc`, unit tests, and `AGENTS.md`.
> - Verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (28/28 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `52398e3` — `refactor(remote): rename remote.socket to remote.socketio and SocketClient/SocketEvent`

---

### Entry 34 — Extract `PeerConnectionObserver` and `NativeRtcPeerConnection`

> [!NOTE] **Developer Prompt**
> Extract `PeerConnectionObserver` and `NativeRtcPeerConnection` from inner classes into separate files for better readability, and commit the changes.

> [!TIP] **Agent Response**
> - Extracted `PeerConnectionObserver` into `app/src/main/java/com/smokemeet/app/remote/webrtc/PeerConnectionObserver.java` and `NativeRtcPeerConnection` into `app/src/main/java/com/smokemeet/app/remote/webrtc/NativeRtcPeerConnection.java`.
> - Updated `WebRtcClient` and `NativeWebRtcBackend` to use the extracted package-private classes and removed unused imports.
> - Verified `./gradlew clean testDebugUnitTest lintDebug assembleDebug` passed (28/28 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `5126860` — `refactor(webrtc): extract PeerConnectionObserver and NativeRtcPeerConnection into separate files`

---

### Entry 35 — Caller-Side WebRTC Offer Trigger & Cleanup in `CallRemoteServiceImpl`

> [!NOTE] **Developer Prompt**
> Wire caller-side WebRTC connection initialization, SDP offering, and cleanup into `CallRemoteServiceImpl`, remove `NoOpWebRtcBackend` from `WebRtcClient` so no test-only class remains in production code, and commit the changes.

> [!TIP] **Agent Response**
> - Injected `WebRtcClient` into `CallRemoteServiceImpl` (`@Inject` and test constructors) so `onCallAccepted` calls `initializePeerConnection(callId)` and `createOffer()`, and `finishCall` / `onCallEnded` close the active peer connection when its `activeCallId` matches.
> - Removed `NoOpWebRtcBackend` from `WebRtcClient`, making `backend` `@Nullable` for the `protected WebRtcClient(SocketIoClient)` test constructor with a `requireBackend()` guard.
> - Updated `CallRemoteServiceImplTest` with a `FakeWebRtcClient` subclass verifying `initializePeerConnection`, `createOffer`, and `closePeerConnection` calls.
> - Verified `./gradlew testDebugUnitTest` passed (28/28 JVM unit tests, 0 failures, 0 ignored).

**Resulting Commit:** `206a227` — `feat(calls): trigger caller WebRTC peer connection, SDP offer, and cleanup from CallRemoteServiceImpl`

---

### Entry 36 — Callee-Side SDP Answer & Remote ICE Candidate Handling

> [!NOTE] **Developer Prompt**
> Implement the callee-side offering/answering flow and commit the changes.

> [!TIP] **Agent Response**
> - Extended `RtcPeerConnection` and `NativeRtcPeerConnection` with `createAnswer`, `setRemoteDescription`, and `addIceCandidate`.
> - Added `handleRemoteOffer(String)` (applying `SessionDescription.Type.OFFER`, creating an SDP answer, setting local SDP, emitting `SocketIoEvent.ANSWER`, and notifying `Listener.onAnswerCreated`) and `addIceCandidate(IceCandidate)` to `WebRtcClient`, sharing `setLocalDescriptionAndEmit(...)` across offers and answers.
> - Updated `CallRemoteServiceImpl` so `acceptCall(UUID)` initializes the `PeerConnection` on ack success, and registered `SocketIoEvent.OFFER` and `SocketIoEvent.ICE_CANDIDATE` listeners guarded by `activeCallId`.
> - Added unit tests in `WebRtcClientTest` and `CallRemoteServiceImplTest`, and verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (31/31 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `cb8920c` — `feat(webrtc): implement callee SDP offer handling, answer emission, and remote ICE candidate application`

---

### Entry 37 — Caller-Side Remote SDP Answer Handling

> [!NOTE] **Developer Prompt**
> Implement caller-side remote SDP answer handling (`handleRemoteAnswer` and `SocketIoEvent.ANSWER` listener) and commit the changes.

> [!TIP] **Agent Response**
> - Added `handleRemoteAnswer(String answerSdp)` and `Listener.onRemoteAnswerApplied(UUID callId)` to `WebRtcClient`.
> - Registered `SocketIoEvent.ANSWER` (`this::onAnswer`) in `CallRemoteServiceImpl` to forward matching `activeCallId` answers to `webRtcClient.handleRemoteAnswer(...)`.
> - Added unit tests in `WebRtcClientTest` and `CallRemoteServiceImplTest`, and verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (32/32 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `1aa15ee` — `feat(webrtc): handle remote SDP answer on caller side`

---

### Entry 38 — Extract `SdpNegotiator` from `WebRtcClient`

> [!NOTE] **Developer Prompt**
> Commit the current changes, then extract SDP negotiation into a separate `SdpNegotiator` class.

> [!TIP] **Agent Response**
> - Created `SdpNegotiator` in `com.smokemeet.app.remote.webrtc` to encapsulate SDP offer/answer creation, local/remote description application, and `OFFER` / `ANSWER` signaling over `SocketIoClient`.
> - Updated `WebRtcClient` to delegate `createOffer`, `handleRemoteOffer`, and `handleRemoteAnswer` to `SdpNegotiator`.
> - Verified `./gradlew clean testDebugUnitTest lintDebug assembleDebug` passed (32/32 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `073b6c3` — `refactor(webrtc): extract SDP negotiation into SdpNegotiator`

---

### Entry 39 — Extract `IceNegotiator` with Remote ICE Candidate Buffering

> [!NOTE] **Developer Prompt**
> Extract ICE negotiation into a separate `IceNegotiator` class, resolve the `TODO` to rename its remote-candidate readiness method to an ICE-focused name, and commit the changes.

> [!TIP] **Agent Response**
> - Created `IceNegotiator` in `com.smokemeet.app.remote.webrtc` to handle local ICE candidate emission (`onLocalIceCandidate`), buffer early remote candidates (`addRemoteIceCandidate`), flush buffered candidates via `flushPendingCandidates(RtcPeerConnection)`, and reset state on teardown (`reset()`).
> - Wired `IceNegotiator` into `PeerConnectionObserver`, `SdpNegotiator`, and `WebRtcClient`.
> - Updated `WebRtcClientTest` to verify early ICE candidate buffering before remote SDP application and flushing afterward.
> - Verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (32/32 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `9bb9845` — `refactor(webrtc): extract IceNegotiator with remote ICE candidate buffering`

---

### Entry 40 — Declarative `WebRtcConfig` with Fluent Setters

> [!NOTE] **Developer Prompt**
> Make `WebRtcConfig` configurable with fluent setter methods so callers can declaratively configure audio-only (VoIP), video-only, or audio+video, and commit the changes.

> [!TIP] **Agent Response**
> - Converted `WebRtcConfig` into a declarative configuration object with fluent setters (`setReceiveAudio(boolean)`, `setReceiveVideo(boolean)`, `setMediaType(MediaType)`, `setIceServers(List<PeerConnection.IceServer>)`), `toMediaConstraints()`, and `toRtcConfiguration()`, while keeping `defaultIceServers()`, `createRtcConfiguration(...)`, and `defaultOfferMediaConstraints()` helpers.
> - Updated `WebRtcClient` to hold a `WebRtcConfig` instance (with `setConfig(WebRtcConfig)` and `config()`) used for peer connection creation, `createOffer()`, and `handleRemoteOffer(...)`.
> - Added unit tests in `WebRtcClientTest` covering audio-only, video-only, `MediaType`, and `WebRtcClient.setConfig(...)`.
> - Verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (33/33 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `e56e3e9` — `refactor(webrtc): make WebRtcConfig declaratively configurable with fluent setters`

---

### Entry 41 — Edge-Case & Failure-Path Unit Tests + Malformed Payload Guards

> [!NOTE] **Developer Prompt**
> Write new test cases for any coverage gaps to ensure the current WebRTC and call signaling implementation works reliably across edge cases.

> [!TIP] **Agent Response**
> - Added 5 edge-case/failure-path unit tests in `WebRtcClientTest` covering `setRemoteDescription` / `createAnswer` / `setLocalDescription` failures, resetting buffered ICE candidates across calls, `PeerConnectionObserver` state/error/null callbacks, and `unregisterListener` / uninitialized guards.
> - Added 2 edge-case tests in `CallRemoteServiceImplTest` covering failed `acceptCall` / `endCall` acks and stale/malformed signaling payloads.
> - Fixed a `NullPointerException` discovered by the new tests in `CallRemoteServiceImpl` by adding null-field guards for deserialized DTOs in `onIncomingCall`, `onCallAccepted`, `onCallEnded`, `onOffer`, `onAnswer`, and `onIceCandidate`.
> - Verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (40/40 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `0efa749` — `test(webrtc): add failure/edge-case tests and guard malformed signaling payloads`

---

### Entry 42 — Extract `SocketIoListenerRegistry` and `SocketIoEmitter`

> [!NOTE] **Developer Prompt**
> Extract event-driven listener registration and event emission/acknowledgement logic out of `SocketIoClient` into separate package-private classes inside `remote.socketio`, and commit the changes.

> [!TIP] **Agent Response**
> - Created `SocketIoListenerRegistry` to manage `SocketIoEvent` listener registration, unregistration, and re-attachment across Socket.IO connects/reconnects.
> - Created `SocketIoEmitter` to handle Socket.IO event emission and `CompletableFuture`-backed `SignalingAck` parsing and timeouts.
> - Updated `SocketIoClient` to delegate to `SocketIoListenerRegistry` and `SocketIoEmitter` while preserving its public API for all callers.
> - Verified `./gradlew clean testDebugUnitTest lintDebug assembleDebug` passed (40/40 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `503265d` — `refactor(socketio): extract SocketIoListenerRegistry and SocketIoEmitter from SocketIoClient`

---

### Entry 43 — WebRTC Media Layer (Audio/Video Capture, Track Attachment & Controls)

> [!NOTE] **Developer Prompt**
> Implement the WebRTC media layer (permissions, audio/video capture, track attachment, remote track callbacks, and media controls) and commit the changes.

> [!TIP] **Agent Response**
> - Added `RECORD_AUDIO`, `CAMERA`, `MODIFY_AUDIO_SETTINGS`, and optional `android.hardware.camera` feature declaration to `app/src/main/AndroidManifest.xml`.
> - Configured `JavaAudioDeviceModule` (hardware AEC/noise suppression) in `NativeWebRtcBackend` and added `LocalMediaSession`, `NativeLocalMediaSession` (`AudioSource`/`AudioTrack`, `Camera2Enumerator`/`Camera1Enumerator`, `SurfaceTextureHelper`, `VideoSource`/`VideoTrack`), and `WebRtcMediaManager`.
> - Extended `RtcPeerConnection`/`NativeRtcPeerConnection` with `addTrack(...)` and `PeerConnectionObserver` with `onTrack(RtpTransceiver)` to forward remote `VideoTrack`s to `WebRtcClient.Listener.onRemoteVideoTrack(...)`.
> - Added `initializePeerConnection(UUID, MediaType)`, `setMicrophoneEnabled`, `setCameraEnabled`, `switchCamera`, and `onLocalVideoTrack` on `WebRtcClient`, and wired `CallSession.mediaType()` from `CallRemoteServiceImpl`.
> - Added unit tests in `WebRtcClientTest` and verified `./gradlew testDebugUnitTest lintDebug assembleDebug` passed (41/41 JVM unit tests, 0 failures, 0 ignored; lint and debug APK build passed).

**Resulting Commit:** `fdb8f9f` — `feat(webrtc): implement local audio/video capture, track attachment, and remote video track callbacks`













