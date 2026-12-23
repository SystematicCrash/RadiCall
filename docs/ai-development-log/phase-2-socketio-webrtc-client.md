# Phase 2 — Socket.IO & WebRTC Client (`feat/socketio-webrtc-client`)

Related Issue: `#2` — *Socket.IO and WebRTC client-side implementation* (Merged into `main` via `ab460e8`)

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

---

### Entry 44 — Finalize Socket.IO & WebRTC Phase, Merge to `main`, and Open UI Issue

> [!NOTE] **Developer Prompt**
> Push and merge `feat/socketio-webrtc-client` into `main`, close the corresponding issue (`#2`), open a new issue for the UI layer (MVVM architecture), and create and check out the corresponding branch.

> [!TIP] **Agent Response**
> - Committed final null-check cleanup in `CallRemoteServiceImpl`, import tidy in `WebRtcClient`, and Entry 43 in `docs/ai-development-log.md` (`0e2ff19`) after verifying `./gradlew testDebugUnitTest` passed.
> - Pushed `feat/socketio-webrtc-client` to `origin`, merged it into `main` (`ab460e8`), and pushed `main`.
> - Closed GitHub Issue `#2` (*Socket.IO and WebRTC client-side implementation*) as completed.
> - Created GitHub Issue `#3` (*UI layer implementation (MVVM architecture)*) and checked out branch `feat/ui-mvvm` from `main`.

**Resulting Commits:**
- `0e2ff19` — `chore(remote): tidy null checks and update AI development log`
- `ab460e8` — `Merge feat/socketio-webrtc-client into main`
