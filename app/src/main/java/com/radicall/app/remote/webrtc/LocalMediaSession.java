package com.radicall.app.remote.webrtc;

import android.content.Context;
import android.util.Log;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.webrtc.AudioSource;
import org.webrtc.AudioTrack;
import org.webrtc.Camera1Enumerator;
import org.webrtc.Camera2Enumerator;
import org.webrtc.CameraEnumerator;
import org.webrtc.CameraVideoCapturer;
import org.webrtc.EglBase;
import org.webrtc.MediaConstraints;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.SurfaceTextureHelper;
import org.webrtc.VideoSource;
import org.webrtc.VideoTrack;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;

/**
 * Manages active local WebRTC audio/video sources, tracks, and camera capture lifecycle.
 */
@AllArgsConstructor(access = AccessLevel.PRIVATE)
class LocalMediaSession {

    private static final String TAG = "LocalMediaSession";
    private static final String STREAM_ID = "ARDAMS";
    private static final String AUDIO_TRACK_ID = "ARDAMSa0";
    private static final String VIDEO_TRACK_ID = "ARDAMSv0";
    private static final int DEFAULT_VIDEO_WIDTH = 1280;
    private static final int DEFAULT_VIDEO_HEIGHT = 720;
    private static final int DEFAULT_VIDEO_FPS = 30;

    @Nullable
    private final AudioSource audioSource;
    @Nullable
    private final AudioTrack audioTrack;
    @Nullable
    private final SurfaceTextureHelper surfaceTextureHelper;
    @Nullable
    private final CameraVideoCapturer videoCapturer;
    @Nullable
    private final VideoSource videoSource;
    @Nullable
    private final VideoTrack videoTrack;

    @NotNull
    static LocalMediaSession create(
            @NotNull Context applicationContext,
            @NotNull PeerConnectionFactory factory,
            @NotNull EglBase.Context eglContext,
            @NotNull PeerConnection peerConnection,
            boolean enableAudio,
            boolean enableVideo
    ) {
        Objects.requireNonNull(applicationContext, "applicationContext must not be null");
        Objects.requireNonNull(factory, "factory must not be null");
        Objects.requireNonNull(eglContext, "eglContext must not be null");
        Objects.requireNonNull(peerConnection, "peerConnection must not be null");

        List<String> streamIds = Collections.singletonList(STREAM_ID);
        var audio = enableAudio ? createAudio(factory, peerConnection, streamIds) : null;
        var video = enableVideo
                ? createVideo(applicationContext, factory, eglContext, peerConnection, streamIds)
                : null;

        return new LocalMediaSession(
                audio != null ? audio.source() : null,
                audio != null ? audio.track() : null,
                video != null ? video.textureHelper() : null,
                video != null ? video.capturer() : null,
                video != null ? video.source() : null,
                video != null ? video.track() : null
        );
    }

    @Nullable
    VideoTrack localVideoTrack() {
        return videoTrack;
    }

    void setAudioEnabled(boolean enabled) {
        if (audioTrack != null) audioTrack.setEnabled(enabled);
    }

    void setVideoEnabled(boolean enabled) {
        if (videoTrack != null) videoTrack.setEnabled(enabled);
    }

    void switchCamera() {
        if (videoCapturer != null) videoCapturer.switchCamera(null);
    }

    void dispose() {
        if (videoCapturer != null) {
            try {
                videoCapturer.stopCapture();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            videoCapturer.dispose();
        }
        if (videoTrack != null) videoTrack.dispose();
        if (videoSource != null) videoSource.dispose();
        if (surfaceTextureHelper != null) surfaceTextureHelper.dispose();
        if (audioTrack != null) audioTrack.dispose();
        if (audioSource != null) audioSource.dispose();
    }

    /** Creates the local audio source and track, enables it, and attaches it to {@code peerConnection}. */
    @NotNull
    private static AudioBundle createAudio(
            @NotNull PeerConnectionFactory factory,
            @NotNull PeerConnection peerConnection,
            @NotNull List<String> streamIds
    ) {
        var source = factory.createAudioSource(new MediaConstraints());
        var track = factory.createAudioTrack(AUDIO_TRACK_ID, source);
        track.setEnabled(true);
        peerConnection.addTrack(track, streamIds);
        return new AudioBundle(source, track);
    }

    /** Starts camera capture and attaches the local video track, returning {@code null} if capture fails or no camera exists. */
    @Nullable
    private static VideoBundle createVideo(
            @NotNull Context applicationContext,
            @NotNull PeerConnectionFactory factory,
            @NotNull EglBase.Context eglContext,
            @NotNull PeerConnection peerConnection,
            @NotNull List<String> streamIds
    ) {
        var capturer = createCameraCapturer(applicationContext);
        if (capturer == null) return null;

        var textureHelper = SurfaceTextureHelper.create("RadiCallCaptureThread", eglContext);
        var source = factory.createVideoSource(capturer.isScreencast());
        try {
            capturer.initialize(textureHelper, applicationContext, source.getCapturerObserver());
            capturer.startCapture(DEFAULT_VIDEO_WIDTH, DEFAULT_VIDEO_HEIGHT, DEFAULT_VIDEO_FPS);
        } catch (RuntimeException e) {
            Log.e(TAG, "Failed to start camera capture; continuing without local video", e);
            capturer.dispose();
            source.dispose();
            textureHelper.dispose();
            return null;
        }

        var track = factory.createVideoTrack(VIDEO_TRACK_ID, source);
        track.setEnabled(true);
        peerConnection.addTrack(track, streamIds);
        return new VideoBundle(textureHelper, capturer, source, track);
    }

    /** Selects the front camera capturer when available, falling back to a rear camera capturer. */
    @Nullable
    private static CameraVideoCapturer createCameraCapturer(@NotNull Context context) {
        CameraEnumerator enumerator = Camera2Enumerator.isSupported(context)
                ? new Camera2Enumerator(context)
                : new Camera1Enumerator(true);

        var deviceNames = enumerator.getDeviceNames();
        var frontCapturer = findCameraCapturer(enumerator, deviceNames, true);
        return frontCapturer != null
                ? frontCapturer
                : findCameraCapturer(enumerator, deviceNames, false);
    }

    /** Returns the first capturer matching {@code frontFacing} from {@code deviceNames}, or {@code null} if none matches. */
    @Nullable
    private static CameraVideoCapturer findCameraCapturer(
            @NotNull CameraEnumerator enumerator,
            @NotNull String[] deviceNames,
            boolean frontFacing
    ) {
        for (var deviceName : deviceNames) {
            if (enumerator.isFrontFacing(deviceName) == frontFacing) {
                var capturer = enumerator.createCapturer(deviceName, null);
                if (capturer != null) return capturer;
            }
        }
        return null;
    }

    private record AudioBundle(@NotNull AudioSource source, @NotNull AudioTrack track) {
    }

    private record VideoBundle(
            @NotNull SurfaceTextureHelper textureHelper,
            @NotNull CameraVideoCapturer capturer,
            @NotNull VideoSource source,
            @NotNull VideoTrack track
    ) {
    }
}
