package com.smokemeet.app.remote.webrtc;

import org.jetbrains.annotations.Nullable;
import org.webrtc.VideoTrack;

/**
 * Internal handle over active local WebRTC audio/video tracks and camera capturer lifecycle.
 */
interface LocalMediaSession {

    @Nullable
    VideoTrack localVideoTrack();

    void setAudioEnabled(boolean enabled);

    void setVideoEnabled(boolean enabled);

    void switchCamera();

    void dispose();
}
