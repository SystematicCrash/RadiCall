package com.radicall.app.remote.webrtc;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.webrtc.DataChannel;
import org.webrtc.PeerConnection;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;

/**
 * Syncs local and remote camera enabled state over a reliable WebRTC {@link DataChannel}
 * without requiring signaling server changes.
 */
@RequiredArgsConstructor
final class MediaStateChannel {

    private static final String CHANNEL_LABEL = "media-state";
    private static final String VIDEO_ENABLED_MSG = "1";
    private static final String VIDEO_DISABLED_MSG = "0";

    @NonNull
    private final List<WebRtcListener> listeners;
    @Nullable
    private DataChannel channel;
    private volatile boolean localVideoEnabled = true;
    private volatile boolean remoteVideoEnabled = true;

    /** Resets local and remote video enabled flags for a newly initialized peer connection. */
    void reset(boolean localVideoEnabled) {
        this.localVideoEnabled = localVideoEnabled;
        this.remoteVideoEnabled = true;
    }

    /** Creates the {@value #CHANNEL_LABEL} data channel before creating an SDP offer if absent. */
    synchronized void ensureCreatedForOffer(@NotNull PeerConnection peerConnection) {
        if (channel == null) {
            attach(peerConnection.createDataChannel(CHANNEL_LABEL, new DataChannel.Init()));
        }
    }

    /** Attaches an incoming remote {@link DataChannel} when it matches {@value #CHANNEL_LABEL}. */
    void onRemoteDataChannel(@NotNull DataChannel dataChannel) {
        if (CHANNEL_LABEL.equals(dataChannel.label())) {
            attach(dataChannel);
        }
    }

    /** Updates local camera state, notifies listeners, and sends it to the peer if the channel is open. */
    synchronized void setLocalVideoEnabled(boolean enabled) {
        localVideoEnabled = enabled;
        listeners.forEach(listener -> listener.onLocalVideoEnabledChanged(enabled));
        sendLocalVideoState();
    }

    /** Replays current local and remote camera enabled states to a newly registered listener. */
    void replayState(@NotNull WebRtcListener listener) {
        listener.onLocalVideoEnabledChanged(localVideoEnabled);
        listener.onRemoteVideoEnabledChanged(remoteVideoEnabled);
    }

    /** Emits the current local camera enabled state to all listeners (e.g. after track creation). */
    void notifyLocalVideoEnabled() {
        boolean enabled = localVideoEnabled;
        listeners.forEach(listener -> listener.onLocalVideoEnabledChanged(enabled));
    }

    /** Closes and disposes the active data channel and resets cached flags. */
    synchronized void close() {
        if (channel != null) {
            channel.unregisterObserver();
            channel.close();
            channel.dispose();
            channel = null;
        }
        localVideoEnabled = true;
        remoteVideoEnabled = true;
    }

    private synchronized void attach(@Nullable DataChannel nextChannel) {
        if (nextChannel == null) return;
        closeChannelOnly();
        channel = nextChannel;
        nextChannel.registerObserver(new DataChannel.Observer() {
            @Override
            public void onBufferedAmountChange(long previousAmount) {
            }

            @Override
            public void onStateChange() {
                if (nextChannel.state() == DataChannel.State.OPEN) {
                    sendLocalVideoState();
                }
            }

            @Override
            public void onMessage(DataChannel.Buffer buffer) {
                if (buffer == null || buffer.data == null) return;
                byte[] bytes = new byte[buffer.data.remaining()];
                buffer.data.get(bytes);
                var message = new String(bytes, StandardCharsets.UTF_8);
                if (!VIDEO_ENABLED_MSG.equals(message) && !VIDEO_DISABLED_MSG.equals(message)) return;
                boolean enabled = VIDEO_ENABLED_MSG.equals(message);
                remoteVideoEnabled = enabled;
                listeners.forEach(listener -> listener.onRemoteVideoEnabledChanged(enabled));
            }
        });
    }

    private synchronized void sendLocalVideoState() {
        var active = channel;
        if (active == null || active.state() != DataChannel.State.OPEN) return;
        byte[] payload = (localVideoEnabled ? VIDEO_ENABLED_MSG : VIDEO_DISABLED_MSG)
                .getBytes(StandardCharsets.UTF_8);
        active.send(new DataChannel.Buffer(ByteBuffer.wrap(payload), false));
    }

    private synchronized void closeChannelOnly() {
        if (channel != null) {
            channel.unregisterObserver();
            channel.close();
            channel.dispose();
            channel = null;
        }
    }
}
