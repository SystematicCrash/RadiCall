package com.smokemeet.app.data.service;

import com.smokemeet.app.data.remote.dto.calls.CallAccepted;
import com.smokemeet.app.data.remote.dto.calls.CallActionRequest;
import com.smokemeet.app.data.remote.dto.calls.CallEnded;
import com.smokemeet.app.data.remote.dto.calls.IncomingCall;
import com.smokemeet.app.data.remote.dto.calls.MakeCallRequest;
import com.smokemeet.app.data.remote.dto.signaling.SignalingAck;
import com.smokemeet.app.data.remote.socket.SocketClient;
import com.smokemeet.app.data.remote.socket.SocketEvent;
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
    private final SocketClient socketClient;
    private final LongSupplier currentTimeMillis;
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();

    @Inject
    public CallRemoteServiceImpl(
            @NotNull CallSessionRepository callSessionRepository,
            @NotNull UserRemoteService userRemoteService,
            @NotNull SocketClient socketClient
    ) {
        this(callSessionRepository, userRemoteService, socketClient, System::currentTimeMillis);
    }

    public CallRemoteServiceImpl(
            @NotNull CallSessionRepository callSessionRepository,
            @NotNull UserRemoteService userRemoteService,
            @NotNull SocketClient socketClient,
            @NotNull LongSupplier currentTimeMillis
    ) {
        this.callSessionRepository = Objects.requireNonNull(
                callSessionRepository, "callSessionRepository must not be null"
        );
        this.userRemoteService = Objects.requireNonNull(
                userRemoteService, "userRemoteService must not be null"
        );
        this.socketClient = Objects.requireNonNull(socketClient, "socketClient must not be null");
        this.currentTimeMillis = Objects.requireNonNull(
                currentTimeMillis, "currentTimeMillis must not be null"
        );
        registerSocketListeners();
    }

    @Override
    @Nullable
    public CallSession startCall(@NotNull UUID callerId, @NotNull UUID calleeId, @NotNull MediaType mediaType) {
        SignalingAck ack = socketClient.emitForAck(
                SocketEvent.MAKE_CALL, new MakeCallRequest(calleeId, mediaType)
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
                SocketEvent.ACCEPT_CALL, new CallActionRequest(callId)
        );
        if (!ack.ok()) {
            return null;
        }
        return acceptLocally(callId);
    }

    @Override
    @Nullable
    public CallSession rejectCall(@NotNull UUID callId) {
        return finishCall(callId, SocketEvent.REJECT_CALL, CallOutcome.REJECTED);
    }

    @Override
    @Nullable
    public CallSession cancelCall(@NotNull UUID callId) {
        return finishCall(callId, SocketEvent.CANCEL_CALL, CallOutcome.CANCELED);
    }

    @Override
    @Nullable
    public CallSession endCall(@NotNull UUID callId) {
        return finishCall(callId, SocketEvent.END_CALL, CallOutcome.ENDED);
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
    private CallSession finishCall(@NotNull UUID callId, @NotNull SocketEvent event, @NotNull CallOutcome outcome) {
        SignalingAck ack = socketClient.emitForAck(event, new CallActionRequest(callId));
        if (!ack.ok()) {
            return null;
        }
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
        socketClient.on(SocketEvent.INCOMING_CALL, this::onIncomingCall);
        socketClient.on(SocketEvent.CALL_ACCEPTED, this::onCallAccepted);
        socketClient.on(SocketEvent.CALL_ENDED, this::onCallEnded);
    }

    private void onIncomingCall(Object... args) {
        var incoming = IncomingCall.fromJson(args);
        if (incoming == null) {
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
        if (accepted == null) {
            return;
        }
        acceptLocally(accepted.callId());
        for (var listener : listeners) {
            listener.onCallAccepted(accepted.callId());
        }
    }

    private void onCallEnded(Object... args) {
        var ended = CallEnded.fromJson(args);
        if (ended == null) {
            return;
        }
        endLocally(ended.callId(), ended.reason());
        for (var listener : listeners) {
            listener.onCallEnded(ended.callId(), ended.reason());
        }
    }
}
