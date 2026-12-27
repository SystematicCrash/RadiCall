# RadiCall

![Java](https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white)
![Android](https://img.shields.io/badge/Android-API%2024--36-3DDC84?logo=android&logoColor=white)
![WebRTC](https://img.shields.io/badge/WebRTC-P2P%20Audio%2FVideo-333333?logo=webrtc&logoColor=white)
![Socket.IO](https://img.shields.io/badge/Socket.IO-Signaling-010101?logo=socketdotio&logoColor=white)
![Hilt](https://img.shields.io/badge/DI-Dagger%20Hilt-2962FF)

**RadiCall** is a peer-to-peer (P2P) audio and video calling Android application written in **Java** with the **Android Views** framework and **Material Components 3**. Real-time media streaming is powered by **WebRTC**, while **Socket.IO** handles signaling, presence, and call lifecycle management.

> **Companion Signaling Server:** https://github.com/sajjadnazaridev/signaling-websocket-io

---

## Features

- **1-to-1 P2P Audio & Video Calls:** Outgoing, incoming, and active call flows with a minimizable call overlay (`MotionLayout`).
- **Live User Directory & Presence:** Automatic online/offline user updates over Socket.IO with search filtering.
- **Call History:** Local persistence of call sessions (direction, status, duration, and missed calls) with date filtering.
- **Configurable WebRTC Servers:**
  - **Signaling Server:** Verified via `/health` and `/openapi.json` contract probing.
  - **STUN Server:** Probed using an RFC 5389 UDP Binding Request (falls back to Google STUN servers when unset).
  - **TURN Server:** Optional relay configuration (URL, username, and credential) for strict NATs and firewalls, probed via UDP Binding Request.
- **In-Call Controls:** Mute/unmute microphone, toggle camera, switch front/rear camera, speakerphone routing, and synced remote camera state via a WebRTC `DataChannel`.
- **Rounded Local PiP Preview:** Hardware-accelerated `TextureView`-based WebRTC renderer (`VideoTextureViewRenderer`) clipped cleanly inside the PiP card.
- **Themes & Appearance:** Three selectable Material 3 palettes (*Twilight Berry*, *Crimson Obsidian*, *Emerald Night*) with Light, Dark, and System modes.

> **Current Limitation:** RadiCall currently supports 1-to-1 calls only. Group calls (rooms / many-to-many) are not yet supported because they require an SFU (Selective Forwarding Unit) server integrated with the signaling backend.

---

## How It Works

### Signaling & NAT Traversal
The signaling server coordinates the initial handshake before direct peer-to-peer media transfer begins, and also acts as a lightweight backend for user presence and call events.

- **Local & Remote Networks (STUN):** Users on different networks can call each other as long as they share the same signaling server. STUN discovers each peer's public-facing reflexive address and is configurable in Settings.
- **Strict NATs & Firewalls (TURN):** When direct peer-to-peer connectivity fails (e.g., behind symmetric NATs), a TURN server acts as a relay between both peers so media can still flow. Both STUN and TURN settings are configurable and tested directly in the app.

### Call Lifecycle
1. The client connects to the signaling server via **Socket.IO** and emits `register` to publish the user's profile.
2. The server broadcasts `users_update` to connected clients with the current directory of available users.
3. A caller starts a call to any online peer; the callee can accept (video or audio-only) or reject it.
4. Immediately after `accept_call`, both peers exchange **SDP offers and answers** through the signaling server. *(New to SDP negotiation? See the [WebRTC Peer Connections guide](https://webrtc.org/getting-started/peer-connections).)*
5. Once SDP negotiation completes, both peers exchange **ICE candidates** to discover the best network route and establish a direct (or TURN-relayed) WebRTC media connection.

```mermaid
sequenceDiagram
    participant Caller
    participant Server as Signaling Server (Socket.IO)
    participant Callee

    Caller->>Server: register
    Callee->>Server: register
    Server-->>Caller: users_update
    Server-->>Callee: users_update
    Caller->>Server: make_call
    Server-->>Callee: incoming_call
    Callee->>Server: accept_call
    Server-->>Caller: call_accepted
    Caller->>Server: offer (SDP)
    Server-->>Callee: offer (SDP)
    Callee->>Server: answer (SDP)
    Server-->>Caller: answer (SDP)
    Caller->>Server: ice_candidate
    Server-->>Callee: ice_candidate
    Callee->>Server: ice_candidate
    Server-->>Caller: ice_candidate
    Caller<-->Callee: WebRTC P2P Audio / Video & Media-State DataChannel
```

---

## Architecture

RadiCall follows **MVVM** with clean layered separation and **Dagger Hilt** dependency injection:

```text
app/src/main/java/com/radicall/app/
├── domain/          # Pure Java models, repository interfaces, and service contracts
├── data/
│   ├── local/       # Room database, entities, DAOs, SharedPreferences, and MapStruct mappers
│   └── repository/  # Repository implementations coordinating local storage
├── remote/
│   ├── dto/         # Network payload DTOs isolating domain models from wire formats
│   ├── probe/       # Signaling, STUN, and TURN server probers (HTTP/OpenAPI & UDP)
│   ├── service/     # Remote service implementations (call & user signaling workflows)
│   ├── socketio/    # Socket.IO client wrapper, events, emitter, and listener registry
│   └── webrtc/      # WebRtcEngine, WebRtcClient, SDP/ICE negotiators, MediaStateChannel, local media
├── di/              # Dagger Hilt modules binding database, repositories, and services
└── ui/
    ├── contract/    # Shared BaseFragment managing ViewBinding & ViewModel lifecycle
    ├── fragment/    # Single-activity fragment screens (onboarding, tabs, calls, settings)
    ├── viewmodel/   # Hilt ViewModels bridging UI and lower layers with LiveData & ExecutorService
    ├── adapter/     # RecyclerView ListAdapters for contacts and call history
    ├── navigation/  # Programmatic Jetpack Navigation graph
    ├── view/        # Custom views (VideoTextureViewRenderer)
    └── util/        # ThemeManager, AvatarUtils, CallTonePlayer, TextObserver, snackbars, animations
```

### Layer Responsibilities
- **Domain (`domain.*`):** Business models and contracts for services and repositories. Completely free of Android, Room, `data.*`, and `remote.*` dependencies.
- **Data (`data.*`):** Local persistence via Room (`RadiCallDatabase`) and `SharedPreferences` (`UserPreferences`), MapStruct entity–domain mappers, and repository implementations.
- **Remote (`remote.*`):** Networking and protocol implementations for Socket.IO and WebRTC, call/user remote service implementations, DTOs that isolate domain models from network-only or sensitive fields, and server **probers** (`SignalingServerProber`, `StunServerProber`, `TurnServerProber`) that verify external endpoints.
- **UI (`ui.*`):** Single-activity architecture (`MainActivity`) hosting reusable screen `Fragment`s. Each fragment extends `BaseFragment` for ViewBinding cleanup and lifecycle hooks, observes `LiveData` exposed by its Hilt `ViewModel`, and relies on background `ExecutorService` threads inside ViewModels to keep the main thread responsive.

---

## Tech Stack & Libraries

| Category | Technology / Library | Version | Purpose |
| :--- | :--- | :--- | :--- |
| **Language & Build** | Java | 17 | Application and test source compatibility |
| | Android Gradle Plugin (AGP) | 8.11.1 | Android build system (`minSdk 24`, `targetSdk 36`, `compileSdk 36`) |
| **Real-Time & Networking** | `io.getstream:stream-webrtc-android` | 1.3.10 | WebRTC peer connections, audio/video capture, SDP/ICE, DataChannel |
| | `io.socket:socket.io-client` | 2.1.2 | Signaling server WebSocket/Socket.IO client |
| | `com.fasterxml.jackson.core:jackson-databind` | 2.13.5 | JSON serialization/deserialization for DTOs and OpenAPI validation |
| **Architecture & UI** | Android Views + ViewBinding | — | XML layouts and type-safe view binding |
| | `com.google.android.material:material` | 1.12.0 | Material Components 3 theming and UI widgets |
| | `androidx.appcompat:appcompat` | 1.7.0 | Backwards-compatible Android UI support |
| | `androidx.activity:activity` | 1.10.1 | Activity result APIs and back press dispatcher |
| | `androidx.constraintlayout:constraintlayout` | 2.2.1 | Flexible layouts and `MotionLayout` call overlay |
| | `androidx.navigation:navigation-fragment` / `navigation-ui` | 2.10.2 | Programmatic single-activity & tab navigation |
| | `androidx.swiperefreshlayout:swiperefreshlayout` | 1.1.0 | Pull-to-refresh on contacts and call history |
| **Persistence** | `androidx.room:room-runtime` / `room-compiler` | 2.8.4 | Local SQLite database for users and call history |
| | Android `SharedPreferences` | — | Local profile, theme, and server endpoint storage |
| **DI & Code Generation** | `com.google.dagger:hilt-android` / `hilt-compiler` | 2.57.2 | Dependency injection across app components and ViewModels |
| | `org.projectlombok:lombok` | 1.18.36 | Boilerplate reduction on entities, DTOs, and helpers |
| | `org.mapstruct:mapstruct` / `mapstruct-processor` | 1.6.3 | Compile-time entity–domain mapping |
| | `org.projectlombok:lombok-mapstruct-binding` | 0.2.0 | Interoperability between Lombok and MapStruct processors |
| | `org.jetbrains:annotations` | 23.0.0 | `@NotNull` / `@Nullable` nullability contracts |
| **Testing** | `junit:junit` | 4.13.2 | Local JVM unit testing |
| | `org.mockito:mockito-core` | 5.14.2 | Mocking framework for unit tests |
| | `androidx.test.ext:junit` | 1.2.1 | Instrumented JUnit runner |
| | `androidx.test.espresso:espresso-core` | 3.6.1 | Android UI testing |
| | `androidx.room:room-testing` | 2.8.4 | Room database migration and query testing |

---

## Building & Testing

```bash
# Build debug APK
./gradlew assembleDebug

# Run local JVM unit tests
./gradlew testDebugUnitTest

# Run Android lint checks
./gradlew lintDebug
```

---

## Development Log

This repository tracks phase-by-phase development notes in [docs/ai-development-log.md](docs/ai-development-log.md):
- **Phase 1:** Domain Modeling & Local Persistence
- **Phase 2:** Socket.IO & WebRTC Client
- **Phase 3:** UI Layer (MVVM)
- **Phase 4:** Media Transfer Debugging & STUN/TURN Support
- **Phase 5:** Codebase Refactoring & Cleanup

---

## Screen Overview

![RadiCall main screens — People, Recents, Active Call, and Settings](docs/screenshots/app-overview.png)
