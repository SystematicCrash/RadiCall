package com.radicall.app.remote.webrtc;

import com.radicall.app.domain.calls.MediaType;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.webrtc.MediaConstraints;
import org.webrtc.PeerConnection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * Declarative WebRTC ICE/STUN and media constraint configuration for RadiCall peer connections.
 */
@Getter
@Accessors(chain = true)
public final class WebRtcConfig {

    public static final List<String> DEFAULT_STUN_URLS = List.of(
            "stun:stun.l.google.com:19302",
            "stun:stun1.l.google.com:19302"
    );

    @Setter
    private boolean receiveAudio = true;
    @Setter
    private boolean receiveVideo = true;
    private List<PeerConnection.IceServer> iceServers = defaultIceServers();

    /**
     * Configures audio/video reception constraints for the given domain {@link MediaType}.
     */
    @NotNull
    public WebRtcConfig setMediaType(@NotNull MediaType mediaType) {
        Objects.requireNonNull(mediaType, "mediaType must not be null");
        this.receiveAudio = true;
        this.receiveVideo = mediaType == MediaType.VIDEO;
        return this;
    }

    public void setIceServers(@NotNull List<PeerConnection.IceServer> iceServers) {
        Objects.requireNonNull(iceServers, "iceServers must not be null");
        this.iceServers = List.copyOf(iceServers);
    }

    /**
     * Builds {@link MediaConstraints} from the configured audio/video flags.
     */
    @NotNull
    public MediaConstraints toMediaConstraints() {
        var constraints = new MediaConstraints();
        constraints.mandatory.add(
                new MediaConstraints.KeyValuePair("OfferToReceiveAudio", Boolean.toString(receiveAudio))
        );
        constraints.mandatory.add(
                new MediaConstraints.KeyValuePair("OfferToReceiveVideo", Boolean.toString(receiveVideo))
        );
        return constraints;
    }

    /**
     * Builds an {@link PeerConnection.RTCConfiguration} from the configured ICE servers.
     */
    @NotNull
    public PeerConnection.RTCConfiguration toRtcConfiguration() {
        return createRtcConfiguration(iceServers);
    }

    /**
     * Returns the default STUN {@link PeerConnection.IceServer} list used to discover reflexive
     * candidates outside the local network.
     */
    @NotNull
    public static List<PeerConnection.IceServer> defaultIceServers() {
        var servers = new ArrayList<PeerConnection.IceServer>(DEFAULT_STUN_URLS.size());
        for (var url : DEFAULT_STUN_URLS) {
            servers.add(PeerConnection.IceServer.builder(url).createIceServer());
        }
        return Collections.unmodifiableList(servers);
    }

    /**
     * Builds the {@link PeerConnection.IceServer} list from user-configured STUN and TURN
     * settings, falling back to {@link #DEFAULT_STUN_URLS} when no custom STUN URL is set.
     */
    @NotNull
    public static List<PeerConnection.IceServer> buildIceServers(
            @Nullable String stunUrl,
            @Nullable String turnUrl,
            @Nullable String turnUsername,
            @Nullable String turnCredential
    ) {
        var servers = new ArrayList<PeerConnection.IceServer>();
        if (stunUrl != null && !stunUrl.isBlank()) {
            servers.add(PeerConnection.IceServer.builder(stunUrl.trim()).createIceServer());
        } else {
            servers.addAll(defaultIceServers());
        }

        boolean hasTurnUrl = turnUrl != null && !turnUrl.isBlank();
        boolean hasTurnUsername = turnUsername != null && !turnUsername.isBlank();
        boolean hasTurnCredential = turnCredential != null && !turnCredential.isBlank();
        if (hasTurnUrl && hasTurnUsername && hasTurnCredential) {
            var turnServer = PeerConnection.IceServer.builder(turnUrl.trim())
                    .setUsername(turnUsername.trim())
                    .setPassword(turnCredential)
                    .createIceServer();
            servers.add(turnServer);
        }
        return Collections.unmodifiableList(servers);
    }

    /**
     * Builds an {@link PeerConnection.RTCConfiguration} configured for Unified Plan SDP and
     * STUN/TURN ICE candidate gathering.
     */
    @NotNull
    public static PeerConnection.RTCConfiguration createRtcConfiguration(
            @NotNull List<PeerConnection.IceServer> iceServers
    ) {
        Objects.requireNonNull(iceServers, "iceServers must not be null");
        var config = new PeerConnection.RTCConfiguration(iceServers);
        config.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;
        config.iceTransportsType = PeerConnection.IceTransportsType.ALL;
        config.continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY;
        return config;
    }

    /**
     * Returns default {@link MediaConstraints} for creating an SDP offer.
     */
    @NotNull
    public static MediaConstraints defaultOfferMediaConstraints() {
        return new WebRtcConfig().toMediaConstraints();
    }
}
