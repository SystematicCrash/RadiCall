package com.smokemeet.app.remote.webrtc;

import com.smokemeet.app.domain.calls.MediaType;

import org.jetbrains.annotations.NotNull;
import org.webrtc.MediaConstraints;
import org.webrtc.PeerConnection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import lombok.Getter;

/**
 * Declarative WebRTC ICE/STUN and media constraint configuration for SmokeMeet peer connections.
 */
public final class WebRtcConfig {

    public static final List<String> DEFAULT_STUN_URLS = List.of(
            "stun:stun.l.google.com:19302",
            "stun:stun1.l.google.com:19302"
    );

    @Getter
    private boolean receiveAudio = true;
    @Getter
    private boolean receiveVideo = true;
    private List<PeerConnection.IceServer> iceServers = defaultIceServers();

    public WebRtcConfig() {
    }

    @NotNull
    public WebRtcConfig setReceiveAudio(boolean receiveAudio) {
        this.receiveAudio = receiveAudio;
        return this;
    }

    @NotNull
    public WebRtcConfig setReceiveVideo(boolean receiveVideo) {
        this.receiveVideo = receiveVideo;
        return this;
    }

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

    @NotNull
    public WebRtcConfig setIceServers(@NotNull List<PeerConnection.IceServer> iceServers) {
        Objects.requireNonNull(iceServers, "iceServers must not be null");
        this.iceServers = Collections.unmodifiableList(new ArrayList<>(iceServers));
        return this;
    }

    @NotNull
    public List<PeerConnection.IceServer> getIceServers() {
        return iceServers;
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
