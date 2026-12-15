package com.smokemeet.app.remote.webrtc;

import android.content.Context;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.webrtc.AudioSource;
import org.webrtc.AudioTrack;
import org.webrtc.Camera1Enumerator;
import org.webrtc.CameraEnumerator;
import org.webrtc.CameraVideoCapturer;
import org.webrtc.EglBase;
import org.webrtc.MediaConstraints;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.SurfaceTextureHelper;
import org.webrtc.VideoSource;
import org.webrtc.VideoTrack;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Production {@link LocalMediaSession} managing local audio/video sources, tracks, and camera
 * capture via GetStream WebRTC.
 */
final class NativeLocalMediaSession implements LocalMediaSession {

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

    private NativeLocalMediaSession(
            @Nullable AudioSource audioSource,
            @Nullable AudioTrack audioTrack,
            @Nullable SurfaceTextureHelper surfaceTextureHelper,
            @Nullable CameraVideoCapturer videoCapturer,
            @Nullable VideoSource videoSource,
            @Nullable VideoTrack videoTrack
    ) {
        this.audioSource = audioSource;
        this.audioTrack = audioTrack;
        this.surfaceTextureHelper = surfaceTextureHelper;
        this.videoCapturer = videoCapturer;
        this.videoSource = videoSource;
        this.videoTrack = videoTrack;
    }

    @NotNull
    static NativeLocalMediaSession create(
            @NotNull Context applicationContext,
            @NotNull PeerConnectionFactory factory,
            @NotNull EglBase.Context eglContext,
            @NotNull RtcPeerConnection peerConnection,
            boolean enableAudio,
            boolean enableVideo
    ) {
        Objects.requireNonNull(applicationContext, "applicationContext must not be null");
        Objects.requireNonNull(factory, "factory must not be null");
        Objects.requireNonNull(eglContext, "eglContext must not be null");
        Objects.requireNonNull(peerConnection, "peerConnection must not be null");

        List<String> streamIds = Collections.singletonList(STREAM_ID);

        AudioSource audioSource = null;
        AudioTrack audioTrack = null;
        if (enableAudio) {
            audioSource = factory.createAudioSource(new MediaConstraints());
            audioTrack = factory.createAudioTrack(AUDIO_TRACK_ID, audioSource);
            audioTrack.setEnabled(true);
            peerConnection.addTrack(audioTrack, streamIds);
        }

        SurfaceTextureHelper surfaceTextureHelper = null;
        CameraVideoCapturer videoCapturer = null;
        VideoSource videoSource = null;
        VideoTrack videoTrack = null;
        if (enableVideo) {
            videoCapturer = createCameraCapturer(applicationContext);
            if (videoCapturer != null) {
                surfaceTextureHelper = SurfaceTextureHelper.create(
                        "SmokeMeetCaptureThread", eglContext
                );
                videoSource = factory.createVideoSource(videoCapturer.isScreencast());
                videoCapturer.initialize(
                        surfaceTextureHelper, applicationContext, videoSource.getCapturerObserver()
                );
                videoCapturer.startCapture(
                        DEFAULT_VIDEO_WIDTH, DEFAULT_VIDEO_HEIGHT, DEFAULT_VIDEO_FPS
                );
                videoTrack = factory.createVideoTrack(VIDEO_TRACK_ID, videoSource);
                videoTrack.setEnabled(true);
                peerConnection.addTrack(videoTrack, streamIds);
            }
        }

        return new NativeLocalMediaSession(
                audioSource, audioTrack, surfaceTextureHelper, videoCapturer, videoSource, videoTrack
        );
    }

    @Override
    @Nullable
    public VideoTrack localVideoTrack() {
        return videoTrack;
    }

    @Override
    public void setAudioEnabled(boolean enabled) {
        if (audioTrack != null) {
            audioTrack.setEnabled(enabled);
        }
    }

    @Override
    public void setVideoEnabled(boolean enabled) {
        if (videoTrack != null) {
            videoTrack.setEnabled(enabled);
        }
    }

    @Override
    public void switchCamera() {
        if (videoCapturer != null) {
            videoCapturer.switchCamera(null);
        }
    }

    @Override
    public void dispose() {
        if (videoCapturer != null) {
            try {
                videoCapturer.stopCapture();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            videoCapturer.dispose();
        }
        if (videoTrack != null) {
            videoTrack.dispose();
        }
        if (videoSource != null) {
            videoSource.dispose();
        }
        if (surfaceTextureHelper != null) {
            surfaceTextureHelper.dispose();
        }
        if (audioTrack != null) {
            audioTrack.dispose();
        }
        if (audioSource != null) {
            audioSource.dispose();
        }
    }

    @Nullable
    private static CameraVideoCapturer createCameraCapturer(@NotNull Context context) {
        CameraEnumerator enumerator = org.webrtc.Camera2Enumerator.isSupported(context)
                ? new org.webrtc.Camera2Enumerator(context)
                : new Camera1Enumerator(true);

        var deviceNames = enumerator.getDeviceNames();
        var frontCapturer = findCameraCapturer(enumerator, deviceNames, true);
        return frontCapturer != null
                ? frontCapturer
                : findCameraCapturer(enumerator, deviceNames, false);
    }

    @Nullable
    private static CameraVideoCapturer findCameraCapturer(
            @NotNull CameraEnumerator enumerator,
            @NotNull String[] deviceNames,
            boolean frontFacing
    ) {
        for (var deviceName : deviceNames) {
            if (enumerator.isFrontFacing(deviceName) == frontFacing) {
                var capturer = enumerator.createCapturer(deviceName, null);
                if (capturer != null) {
                    return capturer;
                }
            }
        }
        return null;
    }
}
