package com.smokemeet.app.remote.service;

import com.smokemeet.app.remote.dto.calls.CallAccepted;
import com.smokemeet.app.remote.dto.calls.CallActionRequest;
import com.smokemeet.app.remote.dto.calls.CallEnded;
import com.smokemeet.app.remote.dto.calls.IncomingCall;
import com.smokemeet.app.remote.dto.calls.MakeCallRequest;
import com.smokemeet.app.remote.dto.signaling.IceCandidate;
import com.smokemeet.app.remote.dto.signaling.SessionDescription;
import com.smokemeet.app.remote.dto.signaling.SignalingAck;
import com.smokemeet.app.remote.socketio.SocketIoClient;
import com.smokemeet.app.remote.socketio.SocketIoEvent;
import com.smokemeet.app.remote.webrtc.WebRtcClient;
import com.smokemeet.app.domain.calls.CallOutcome;
import com.smokemeet.app.domain.calls.CallRemoteService;
import com.smokemeet.app.domain.calls.CallSession;
import com.smokemeet.app.domain.calls.CallSessionRepository;
import com.smokemeet.app.domain.calls.CallState;
import com.smokemeet.app.domain.calls.MediaType;
import com.smokemeet.app.domain.users.UserRemoteService;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.LongSupplier;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Socket.IO-backed {@link CallRemoteService} that persists call lifecycle transitions via
 * {@link CallSessionRepository}.
 */
@Singleton
public class CallRemoteServiceImpl implements CallRemoteService {

    private final CallSessionRepository callSessionRepository;
    private final UserRemoteService userRemoteService;
    private final SocketIoClient socketClient;
    private final WebRtcClient webRtcClient;
    private final LongSupplier currentTimeMillis;
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();

    @Inject
    public CallRemoteServiceImpl(
            @NotNull CallSessionRepository callSessionRepository,
            @NotNull UserRemoteService userRemoteService,
            @NotNull SocketIoClient socketClient,
            @NotNull WebRtcClient webRtcClient
    ) {
        this(callSessionRepository, userRemoteService, socketClient, webRtcClient, System::currentTimeMillis);
    }

    public CallRemoteServiceImpl(
            @NotNull CallSessionRepository callSessionRepository,
            @NotNull UserRemoteService userRemoteService,
            @NotNull SocketIoClient socketClient,
            @NotNull WebRtcClient webRtcClient,
            @NotNull LongSupplier currentTimeMillis
    ) {
        this.callSessionRepository = Objects.requireNonNull(
                callSessionRepository, "callSessionRepository must not be null"
        );
        this.userRemoteService = Objects.requireNonNull(
                userRemoteService, "userRemoteService must not be null"
        );
        this.socketClient = Objects.requireNonNull(socketClient, "socketClient must not be null");
        this.webRtcClient = Objects.requireNonNull(webRtcClient, "webRtcClient must not be null");
        this.currentTimeMillis = Objects.requireNonNull(
                currentTimeMillis, "currentTimeMillis must not be null"
        );
        registerSocketListeners();
    }

    @Override
    @Nullable
    public CallSession startCall(@NotNull UUID callerId, @NotNull UUID calleeId, @NotNull MediaType mediaType) {
        SignalingAck ack = socketClient.emitForAck(
                SocketIoEvent.MAKE_CALL, new MakeCallRequest(calleeId, mediaType)
        );
        if (!ack.ok() || ack.callId() == null) {
            return null;
        }
        var outgoing = CallSession.outgoing(
                ack.callId(),
                callerId,
                calleeId,
                mediaType,
                currentTimeMillis.getAsLong()
        );
        callSessionRepository.saveCallSession(outgoing);
        return outgoing;
    }

    @Override
    @Nullable
    public CallSession acceptCall(@NotNull UUID callId) {
        SignalingAck ack = socketClient.emitForAck(
                SocketIoEvent.ACCEPT_CALL, new CallActionRequest(callId)
        );
        if (!ack.ok()) {
            return null;
        }
        CallSession accepted = acceptLocally(callId);
        if (accepted != null) {
            webRtcClient.initializePeerConnection(callId, accepted.mediaType());
        } else {
            webRtcClient.initializePeerConnection(callId);
        }
        return accepted;
    }

    @Override
    @Nullable
    public CallSession rejectCall(@NotNull UUID callId) {
        return finishCall(callId, SocketIoEvent.REJECT_CALL, CallOutcome.REJECTED);
    }

    @Override
    @Nullable
    public CallSession cancelCall(@NotNull UUID callId) {
        return finishCall(callId, SocketIoEvent.CANCEL_CALL, CallOutcome.CANCELED);
    }

    @Override
    @Nullable
    public CallSession endCall(@NotNull UUID callId) {
        return finishCall(callId, SocketIoEvent.END_CALL, CallOutcome.ENDED);
    }

    @Override
    public void registerListener(@NotNull Listener listener) {
        Objects.requireNonNull(listener, "listener must not be null");
        if (!listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    @Override
    public void unregisterListener(@NotNull Listener listener) {
        Objects.requireNonNull(listener, "listener must not be null");
        listeners.remove(listener);
    }

    @Nullable
    private CallSession finishCall(@NotNull UUID callId, @NotNull SocketIoEvent event, @NotNull CallOutcome outcome) {
        SignalingAck ack = socketClient.emitForAck(event, new CallActionRequest(callId));
        if (!ack.ok()) {
            return null;
        }
        closeWebRtcIfActive(callId);
        return endLocally(callId, outcome);
    }

    @Nullable
    private CallSession acceptLocally(@NotNull UUID callId) {
        CallSession existing = callSessionRepository.getCallSessionById(callId);
        if (existing == null || existing.state() != CallState.RINGING) {
            return existing;
        }
        var accepted = existing.accept(currentTimeMillis.getAsLong());
        callSessionRepository.saveCallSession(accepted);
        return accepted;
    }

    @Nullable
    private CallSession endLocally(@NotNull UUID callId, @NotNull CallOutcome outcome) {
        CallSession existing = callSessionRepository.getCallSessionById(callId);
        if (existing == null || existing.state() == CallState.ENDED) {
            return existing;
        }
        var ended = existing.end(outcome, currentTimeMillis.getAsLong());
        callSessionRepository.saveCallSession(ended);
        return ended;
    }

    private void registerSocketListeners() {
        socketClient.on(SocketIoEvent.INCOMING_CALL, this::onIncomingCall);
        socketClient.on(SocketIoEvent.CALL_ACCEPTED, this::onCallAccepted);
        socketClient.on(SocketIoEvent.CALL_ENDED, this::onCallEnded);
        socketClient.on(SocketIoEvent.OFFER, this::onOffer);
        socketClient.on(SocketIoEvent.ANSWER, this::onAnswer);
        socketClient.on(SocketIoEvent.ICE_CANDIDATE, this::onIceCandidate);
    }

    private void onIncomingCall(Object... args) {
        var incoming = IncomingCall.fromJson(args);
        if (incoming == null || incoming.callId() == null || incoming.from() == null || incoming.mediaType() == null) {
            return;
        }
        UUID localUserId = userRemoteService.currentUserId();
        if (localUserId != null) {
            var session = incoming.toDomain(localUserId, currentTimeMillis.getAsLong());
            callSessionRepository.saveCallSession(session);
        }
        for (var listener : listeners) {
            listener.onIncomingCall(incoming.callId(), incoming.from(), incoming.mediaType());
        }
    }

    private void onCallAccepted(Object... args) {
        var accepted = CallAccepted.fromJson(args);
        if (accepted == null || accepted.callId() == null) {
            return;
        }
        CallSession acceptedSession = acceptLocally(accepted.callId());
        if (acceptedSession != null) {
            webRtcClient.initializePeerConnection(accepted.callId(), acceptedSession.mediaType());
        } else {
            webRtcClient.initializePeerConnection(accepted.callId());
        }
        webRtcClient.createOffer();
        for (var listener : listeners) {
            listener.onCallAccepted(accepted.callId());
        }
    }

    private void onCallEnded(Object... args) {
        var ended = CallEnded.fromJson(args);
        if (ended == null || ended.callId() == null || ended.reason() == null) {
            return;
        }
        closeWebRtcIfActive(ended.callId());
        endLocally(ended.callId(), ended.reason());
        for (var listener : listeners) {
            listener.onCallEnded(ended.callId(), ended.reason());
        }
    }

    private void onOffer(Object... args) {
        var offer = SessionDescription.fromJson(args);
        if (offer == null
                || offer.callId() == null
                || offer.sdp() == null
                || !offer.callId().equals(webRtcClient.activeCallId())) {
            return;
        }
        webRtcClient.handleRemoteOffer(offer.sdp());
    }

    private void onAnswer(Object... args) {
        var answer = SessionDescription.fromJson(args);
        if (answer == null
                || answer.callId() == null
                || answer.sdp() == null
                || !answer.callId().equals(webRtcClient.activeCallId())) {
            return;
        }
        webRtcClient.handleRemoteAnswer(answer.sdp());
    }

    private void onIceCandidate(Object... args) {
        var candidate = IceCandidate.fromJson(args);
        if (candidate == null
                || candidate.callId() == null
                || candidate.candidate() == null
                || !candidate.callId().equals(webRtcClient.activeCallId())) {
            return;
        }
        webRtcClient.addIceCandidate(candidate);
    }

    private void closeWebRtcIfActive(@NotNull UUID callId) {
        if (callId.equals(webRtcClient.activeCallId())) {
            webRtcClient.closePeerConnection();
        }
    }
}
