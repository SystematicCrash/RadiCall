package com.smokemeet.app.remote.webrtc;

import org.jetbrains.annotations.NotNull;
import org.webrtc.MediaConstraints;
import org.webrtc.PeerConnection;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Default WebRTC ICE/STUN and media constraint configuration for SmokeMeet peer connections.
 */
public final class WebRtcConfig {

    public static final List<String> DEFAULT_STUN_URLS = Collections.unmodifiableList(
            Arrays.asList(
                    "stun:stun.l.google.com:19302",
                    "stun:stun1.l.google.com:19302"
            )
    );

    private WebRtcConfig() {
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
        var constraints = new MediaConstraints();
        constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"));
        constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"));
        return constraints;
    }
}
