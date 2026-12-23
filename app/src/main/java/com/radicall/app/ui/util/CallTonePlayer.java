package com.radicall.app.ui.util;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.media.ToneGenerator;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.IOException;
import java.util.Objects;

import lombok.Getter;

/**
 * Plays incoming call ringtones and outgoing ringback tones using platform audio APIs,
 * ensuring resources are released cleanly when call state changes or views are destroyed.
 */
public final class CallTonePlayer {

    private static final int RINGBACK_VOLUME = 70;

    private final Context appContext;
    @Nullable
    private MediaPlayer ringtonePlayer;
    @Nullable
    private ToneGenerator toneGenerator;
    @Getter
    private boolean playingIncoming;
    private boolean playingRingback;

    public CallTonePlayer(@NonNull Context context) {
        this.appContext = Objects.requireNonNull(context, "context must not be null")
                .getApplicationContext();
    }

    /**
     * Starts looping the device's default ringtone when ringer mode is normal.
     */
    public void startIncomingRingtone() {
        if (playingIncoming) return;
        stop();
        if (!isRingerNormal()) return;

        Uri ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        if (ringtoneUri == null) return;

        var player = createAndStartRingtonePlayer(ringtoneUri);
        if (player != null) {
            ringtonePlayer = player;
            playingIncoming = true;
        }
    }

    private boolean isRingerNormal() {
        var audioManager = (AudioManager) appContext.getSystemService(Context.AUDIO_SERVICE);
        return audioManager == null || audioManager.getRingerMode() == AudioManager.RINGER_MODE_NORMAL;
    }

    @Nullable
    private MediaPlayer createAndStartRingtonePlayer(@NonNull Uri ringtoneUri) {
        var player = new MediaPlayer();
        try {
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            player.setDataSource(appContext, ringtoneUri);
            player.setLooping(true);
            player.prepare();
            player.start();
            return player;
        } catch (IOException | RuntimeException ignored) {
            player.release();
            return null;
        }
    }

    /**
     * Starts playing the standard outgoing ringback beep on the voice call stream.
     */
    public void startOutgoingRingback() {
        if (playingRingback) return;
        stop();

        try {
            var generator = new ToneGenerator(AudioManager.STREAM_VOICE_CALL, RINGBACK_VOLUME);
            generator.startTone(ToneGenerator.TONE_SUP_RINGTONE);
            toneGenerator = generator;
            playingRingback = true;
        } catch (RuntimeException ignored) {
            // Audio device unavailable on some emulators or environments.
        }
    }

    /**
     * Stops and releases any active ringtone or ringback tone.
     */
    public void stop() {
        playingIncoming = false;
        playingRingback = false;

        if (ringtonePlayer != null) {
            try {
                if (ringtonePlayer.isPlaying()) ringtonePlayer.stop();
            } catch (IllegalStateException ignored) {
            }
            ringtonePlayer.release();
            ringtonePlayer = null;
        }

        if (toneGenerator != null) {
            try {
                toneGenerator.stopTone();
            } catch (RuntimeException ignored) {
            }
            toneGenerator.release();
            toneGenerator = null;
        }
    }
}
