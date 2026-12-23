# Phase 4 — Media Transfer Debugging, STUN/TURN Support & Screen Sharing (`feat/media-ice-screen-sharing`)

Related Issue: `#4` — *Media transfer debugging, STUN/TURN support, and screen sharing*

---

### Entry 1 — Use User-Configured STUN & TURN Servers in WebRTC

> [!NOTE] **Developer Prompt**
> Use the user-configured STUN and TURN servers for the WebRTC connection, then commit the changes.

> [!TIP] **Agent Response**
> - Added `WebRtcConfig.buildIceServers(stunUrl, turnUrl, turnUsername, turnCredential)` falling back to `DEFAULT_STUN_URLS` when no custom STUN URL is set and appending TURN server credentials without trimming the password.
> - Injected `UserPreferences` into `WebRtcClient` (plus a package-private test constructor overload) and added `refreshIceServersFromPreferences()` inside `initializePeerConnection(UUID callId)` so updated STUN/TURN settings apply immediately on the next call.
> - Added unit tests in `WebRtcClientTest` covering default fallback, custom STUN/TURN credentials, and preference refresh behavior. Verified `./gradlew testDebugUnitTest --offline` passed.

**Resulting Commit:** `9db7c54` — `feat(webrtc): use user-configured STUN and TURN servers from preferences`
