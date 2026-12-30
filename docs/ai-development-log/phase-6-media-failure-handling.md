# Phase 6 — Media Transmission Failure Handling

Branch: `fix/media-trasmission-failure`

### Entry 1 — WebRTC diagnostics, Connecting stage, and failed-call handling

> [!NOTE] **Developer Prompt**
> Something is wrong with media transmission: signaling succeeds, but an established call doesn't transfer audio and video, leaving a dark screen on `OutgoingCallFragment`. Even with two real Android phones on a mobile hotspot, the same issue appears, so we need to find the root cause, notify users when traffic cannot be transmitted, and close the fragment on failure instead of leaving a useless screen. Split the error snackbar into title and subtitle because the line break isn't rendered, and show a separate informative snackbar when the other side ends the call first. Also add a `Connecting` state to the outgoing call fragment and view model so the timer doesn't start before WebRTC connects completely, and persist failed calls as a distinct outcome so they are never treated as established calls in history. Commit the current changes.

> [!TIP] **Agent Response**
> - Added targeted WebRTC diagnostics in `WebRtcClient` and `PeerConnectionObserver` (configured ICE server URLs without credentials, SDP offer/answer lifecycle, local/remote ICE candidates, gathering state, failing candidate URL on error `701`, and remote track arrival), guarded for JVM unit tests, and replayed cached ICE/PeerConnection states to newly registered listeners.
> - Added `CallOutcome.FAILED`, `CallSession.fail()`, `CallRemoteService.failCall()`, and `RecentsAdapter` support for displaying `Failed` calls with `acceptedAtMillis` cleared.
> - Added `CallStage.Connecting()` to `OutgoingCallViewModel`, started the duration timer only after WebRTC reaches `CONNECTED`/`COMPLETED`, kept `centerStage` visible until media connects, showed title+subtitle snackbars for media failure (`Unable to connect audio/video` / `Check your network or TURN server`) and remote hangup (`Call ended` / `The other person ended the call`), and closed/failed the call on `FAILED`.
> - Verified all debug unit tests pass (`./gradlew testDebugUnitTest`).

**Resulting Commit:** `8463b49` — `fix(webrtc): handle media connection failures, add Connecting stage, and improve diagnostics`
