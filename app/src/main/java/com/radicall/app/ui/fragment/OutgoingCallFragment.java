package com.radicall.app.ui.fragment;

import android.Manifest;
import android.animation.Animator;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.card.MaterialCardView;
import com.radicall.app.R;
import com.radicall.app.databinding.FragmentOutgoingCallBinding;
import com.radicall.app.domain.calls.MediaType;
import com.radicall.app.remote.webrtc.WebRtcClient;
import com.radicall.app.remote.webrtc.WebRtcListener;
import com.radicall.app.ui.CallOverlayHost;
import com.radicall.app.ui.contract.BaseFragment;
import com.radicall.app.ui.util.AvatarUtils;
import com.radicall.app.ui.util.CallAnimations;
import com.radicall.app.ui.util.CallTonePlayer;
import com.radicall.app.ui.util.ServerSnackbar;
import com.radicall.app.ui.viewmodel.OutgoingCallViewModel;
import com.radicall.app.ui.viewmodel.OutgoingCallViewModel.CallStage;

import org.webrtc.PeerConnection;
import org.webrtc.RendererCommon;
import org.webrtc.VideoTrack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Full-screen outgoing & active call stage with a motional ambient background, expanding voice
 * rings, self-view PiP, and live call control dock.
 */
@AndroidEntryPoint
public class OutgoingCallFragment extends BaseFragment<FragmentOutgoingCallBinding, OutgoingCallViewModel> {

    public static final String TAG = "outgoing_call_overlay";
    public static final String ARG_PEER_ID = "peer_id";
    public static final String ARG_PEER_NAME = "peer_name";
    public static final String ARG_PEER_IMAGE = "peer_image";
    public static final String ARG_CALL_ID = "call_id";
    public static final String ARG_CAMERA_ENABLED = "camera_enabled";

    private final List<Animator> runningAnimators = new ArrayList<>();
    @Inject
    WebRtcClient webRtcClient;
    private CallTonePlayer tonePlayer;
    @Nullable
    private VideoTrack localVideoTrack;
    @Nullable
    private VideoTrack remoteVideoTrack;
    private boolean remoteVideoEnabled = true;
    private boolean peerMediaConnected;
    private boolean endedLocally;
    private boolean mediaErrorShown;
    private boolean renderersInitialized;
    private int previousAudioMode = AudioManager.MODE_NORMAL;
    private boolean audioModeChanged;
    @Nullable
    private UUID pendingOutgoingPeerId;
    private final ActivityResultLauncher<String[]> permissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(),
            results -> onPermissionsGranted()
    );

    private void onPermissionsGranted() {
        UUID peerId = pendingOutgoingPeerId;
        pendingOutgoingPeerId = null;
        if (peerId != null) {
            viewModel.startOutgoingCall(peerId, MediaType.VIDEO);
        }
    }
    private final WebRtcListener webRtcListener = new WebRtcListener() {
        @Override
        public void onLocalVideoTrack(@NonNull VideoTrack videoTrack) {
            if (!isAdded()) return;
            requireActivity().runOnUiThread(() -> attachLocalVideoTrack(videoTrack));
        }

        @Override
        public void onLocalVideoEnabledChanged(boolean enabled) {
            if (!isAdded()) return;
            requireActivity().runOnUiThread(() -> updateLocalVideoVisibility(enabled));
        }

        @Override
        public void onRemoteVideoTrack(@NonNull VideoTrack videoTrack) {
            if (!isAdded()) return;
            requireActivity().runOnUiThread(() -> attachRemoteVideoTrack(videoTrack));
        }

        @Override
        public void onRemoteVideoEnabledChanged(boolean enabled) {
            if (!isAdded()) return;
            requireActivity().runOnUiThread(() -> {
                remoteVideoEnabled = enabled;
                updateRemoteVideoVisibility(enabled);
            });
        }

        @Override
        public void onIceConnectionStateChanged(@NonNull PeerConnection.IceConnectionState state) {
            if (!isAdded()) return;
            requireActivity().runOnUiThread(() -> handleIceConnectionState(state));
        }

        @Override
        public void onConnectionStateChanged(@NonNull PeerConnection.PeerConnectionState state) {
            if (!isAdded()) return;
            requireActivity().runOnUiThread(() -> handlePeerConnectionState(state));
        }
    };

    @NonNull
    public static Bundle createArgs(
            @NonNull UUID peerId,
            @NonNull String peerName,
            @Nullable String peerImage
    ) {
        var args = new Bundle();
        args.putString(ARG_PEER_ID, peerId.toString());
        args.putString(ARG_PEER_NAME, peerName);
        if (peerImage != null) args.putString(ARG_PEER_IMAGE, peerImage);
        return args;
    }

    @NonNull
    public static Bundle createActiveArgs(
            @NonNull UUID callId,
            @NonNull UUID peerId,
            @NonNull String peerName,
            @Nullable String peerImage,
            boolean cameraEnabled
    ) {
        var args = createArgs(peerId, peerName, peerImage);
        args.putString(ARG_CALL_ID, callId.toString());
        args.putBoolean(ARG_CAMERA_ENABLED, cameraEnabled);
        return args;
    }

    @NonNull
    @Override
    protected FragmentOutgoingCallBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentOutgoingCallBinding.inflate(inflater, container, false);
    }

    @NonNull
    @Override
    protected Class<OutgoingCallViewModel> viewModelClass() {
        return OutgoingCallViewModel.class;
    }

    @Override
    protected void setupViews() {
        tonePlayer = new CallTonePlayer(requireContext());
        bindPeerAndSelfInfo();
        configureCommunicationAudioMode();
        initializeVideoRenderers();
        webRtcClient.registerListener(webRtcListener);
        CallAnimations.startMotionalBackground(
                binding.orbViolet, binding.orbMagenta, binding.orbCyan, runningAnimators
        );
        CallAnimations.startPulseRings(
                binding.ringPulse1, binding.ringPulse2, 2600L, 1300L, 1.26f, 0.55f, runningAnimators
        );
    }

    @Override
    protected void setupListeners() {
        setupClickListeners();
        setupBackHandler();
    }

    @Override
    protected void observeViewModel() {
        viewModel.uiState().observe(getViewLifecycleOwner(), this::renderUiState);
        viewModel.connectionError().observe(getViewLifecycleOwner(), this::onConnectionError);
        initializeCallFromArgs();
    }

    private void onConnectionError(Boolean hasError) {
        if (Boolean.TRUE.equals(hasError)) {
            viewModel.resetConnectionError();
            ServerSnackbar.show(
                    requireActivity().findViewById(R.id.fragmentContainer),
                    requireActivity().findViewById(R.id.bottomNavigation),
                    getString(R.string.error_call_connection_failed),
                    null,
                    null
            );
        }
    }

    private void initializeCallFromArgs() {
        var activeCallId = parseUuidArg(ARG_CALL_ID);
        var peerId = parseUuidArg(ARG_PEER_ID);
        if (activeCallId != null) {
            boolean cameraEnabled = getArguments() == null || getArguments().getBoolean(ARG_CAMERA_ENABLED, true);
            viewModel.attachActiveCall(activeCallId, cameraEnabled);
        } else if (peerId != null) {
            startCall(peerId);
        } else {
            dismissSelf();
        }
    }

    private void startCall(@NonNull UUID peerId) {
        var needed = getMissingPermissions();
        if (needed.isEmpty()) {
            viewModel.startOutgoingCall(peerId, MediaType.VIDEO);
            return;
        }
        pendingOutgoingPeerId = peerId;
        permissionLauncher.launch(needed.toArray(new String[0]));
    }

    @NonNull
    private List<String> getMissingPermissions() {
        var needed = new ArrayList<String>();
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.RECORD_AUDIO);
        }
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.CAMERA);
        }
        return needed;
    }

    /** Initializes the local and remote {@link org.webrtc.SurfaceViewRenderer} instances once with the WebRTC EGL context. */
    private void initializeVideoRenderers() {
        webRtcClient.initialize();
        var eglContext = webRtcClient.eglBaseContext();
        if (eglContext == null || renderersInitialized) return;

        binding.remoteVideoView.init(eglContext, null);
        binding.remoteVideoView.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL);
        binding.remoteVideoView.setEnableHardwareScaler(true);
        binding.remoteVideoView.setMirror(false);

        binding.localVideoView.init(eglContext);
        binding.localVideoView.setMirror(true);
        renderersInitialized = true;
    }

    /** Attaches {@code videoTrack} to the local PiP renderer. */
    private void attachLocalVideoTrack(@NonNull VideoTrack videoTrack) {
        if (binding == null || !renderersInitialized) return;
        if (localVideoTrack != null && localVideoTrack != videoTrack) {
            localVideoTrack.removeSink(binding.localVideoView);
        }
        localVideoTrack = videoTrack;
        videoTrack.addSink(binding.localVideoView);
    }

    /** Attaches {@code videoTrack} to the full-screen remote renderer and syncs its visibility with remote camera state. */
    private void attachRemoteVideoTrack(@NonNull VideoTrack videoTrack) {
        if (binding == null || !renderersInitialized) return;
        if (remoteVideoTrack != null && remoteVideoTrack != videoTrack) {
            remoteVideoTrack.removeSink(binding.remoteVideoView);
        }
        remoteVideoTrack = videoTrack;
        videoTrack.addSink(binding.remoteVideoView);
        updateRemoteVideoVisibility(remoteVideoEnabled);
    }

    private boolean isCameraEnabled() {
        var state = viewModel.uiState().getValue();
        return state == null || state.cameraEnabled();
    }

    /** Toggles the remote video renderer and hides or restores {@code centerStage} accordingly. */
    private void updateRemoteVideoVisibility(boolean visible) {
        if (binding == null) return;
        boolean showVideo = visible && remoteVideoTrack != null && peerMediaConnected;
        binding.remoteVideoView.setVisibility(showVideo ? View.VISIBLE : View.GONE);
        binding.centerStage.setVisibility(showVideo ? View.GONE : View.VISIBLE);
    }

    private void handleIceConnectionState(@NonNull PeerConnection.IceConnectionState state) {
        if (state == PeerConnection.IceConnectionState.CONNECTED
                || state == PeerConnection.IceConnectionState.COMPLETED) {
            peerMediaConnected = true;
            mediaErrorShown = false;
            viewModel.onMediaConnected();
            updateRemoteVideoVisibility(remoteVideoEnabled);
        } else if (state == PeerConnection.IceConnectionState.DISCONNECTED) {
            peerMediaConnected = false;
            updateRemoteVideoVisibility(remoteVideoEnabled);
        } else if (state == PeerConnection.IceConnectionState.FAILED) {
            peerMediaConnected = false;
            updateRemoteVideoVisibility(remoteVideoEnabled);
            notifyMediaConnectionFailed();
        }
    }

    private void handlePeerConnectionState(@NonNull PeerConnection.PeerConnectionState state) {
        if (state == PeerConnection.PeerConnectionState.CONNECTED) {
            peerMediaConnected = true;
            mediaErrorShown = false;
            viewModel.onMediaConnected();
            updateRemoteVideoVisibility(remoteVideoEnabled);
        } else if (state == PeerConnection.PeerConnectionState.FAILED) {
            peerMediaConnected = false;
            updateRemoteVideoVisibility(remoteVideoEnabled);
            notifyMediaConnectionFailed();
        }
    }

    private void notifyMediaConnectionFailed() {
        if (!isAdded() || binding == null || mediaErrorShown) return;
        mediaErrorShown = true;
        endedLocally = true;
        showCallSnackbar(
                getString(R.string.error_call_media_failed),
                getString(R.string.error_call_media_failed_subtitle)
        );
        viewModel.failCall();
    }

    private void showCallSnackbar(@NonNull String title, @Nullable String subtitle) {
        if (!isAdded() || binding == null) return;
        ServerSnackbar.show(
                requireActivity().findViewById(R.id.fragmentContainer),
                requireActivity().findViewById(R.id.bottomNavigation),
                title,
                subtitle,
                null
        );
    }

    /** Toggles the local PiP video renderer and hides or restores the self avatar/initials placeholder. */
    private void updateLocalVideoVisibility(boolean visible) {
        if (binding == null) return;
        boolean showVideo = visible && localVideoTrack != null;
        binding.localVideoView.setVisibility(showVideo ? View.VISIBLE : View.GONE);
        if (showVideo) {
            binding.tvSelfInitials.setVisibility(View.GONE);
            binding.ivSelfAvatar.setVisibility(View.GONE);
        } else if (binding.ivSelfAvatar.getDrawable() != null) {
            binding.ivSelfAvatar.setVisibility(View.VISIBLE);
            binding.tvSelfInitials.setVisibility(View.GONE);
        } else {
            binding.ivSelfAvatar.setVisibility(View.GONE);
            binding.tvSelfInitials.setVisibility(View.VISIBLE);
        }
    }

    private void releaseVideoRenderers() {
        if (binding != null) {
            if (localVideoTrack != null) {
                localVideoTrack.removeSink(binding.localVideoView);
            }
            if (remoteVideoTrack != null) {
                remoteVideoTrack.removeSink(binding.remoteVideoView);
            }
            if (renderersInitialized) {
                binding.localVideoView.release();
                binding.remoteVideoView.release();
            }
        }
        localVideoTrack = null;
        remoteVideoTrack = null;
        renderersInitialized = false;
    }

    /**
     * Crossfades between the expanded call stage and minimized card based on overlay progress.
     */
    public void onOverlayMinimizedProgress(float progress) {
        if (binding == null) return;
        float expandedAlpha = Math.max(0f, 1f - (progress * 1.6f));
        float miniAlpha = Math.max(0f, (progress - 0.35f) / 0.65f);

        binding.topCallHeader.setAlpha(expandedAlpha);
        binding.centerStage.setAlpha(expandedAlpha);
        binding.pipCard.setAlpha(expandedAlpha);
        binding.callControlDock.setAlpha(expandedAlpha);

        boolean showExpanded = expandedAlpha > 0.02f;
        int expandedVisibility = showExpanded ? View.VISIBLE : View.INVISIBLE;
        boolean showRemoteVideo = remoteVideoEnabled && remoteVideoTrack != null && peerMediaConnected;
        binding.topCallHeader.setVisibility(expandedVisibility);
        binding.centerStage.setVisibility(showRemoteVideo ? View.GONE : expandedVisibility);
        binding.pipCard.setVisibility(expandedVisibility);
        binding.callControlDock.setVisibility(expandedVisibility);
        if (showRemoteVideo) {
            binding.remoteVideoView.setVisibility(expandedVisibility);
        } else {
            binding.remoteVideoView.setVisibility(View.GONE);
        }
        if (isCameraEnabled() && localVideoTrack != null) {
            binding.localVideoView.setVisibility(expandedVisibility);
        } else {
            binding.localVideoView.setVisibility(View.GONE);
        }

        binding.minimizedCallCard.setAlpha(miniAlpha);
        binding.minimizedCallCard.setVisibility(miniAlpha > 0.02f ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onDestroyView() {
        webRtcClient.unregisterListener(webRtcListener);
        releaseVideoRenderers();
        restoreAudioMode();
        if (tonePlayer != null) {
            tonePlayer.stop();
            tonePlayer = null;
        }
        CallAnimations.cancelAll(runningAnimators);
        super.onDestroyView();
    }

    @Nullable
    private UUID parseUuidArg(@NonNull String key) {
        var args = getArguments();
        if (args == null) return null;
        String raw = args.getString(key);
        if (raw == null || raw.isBlank()) return null;
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private void bindPeerAndSelfInfo() {
        var args = getArguments();
        String peerName = args != null ? args.getString(ARG_PEER_NAME, "") : "";
        String peerImage = args != null ? args.getString(ARG_PEER_IMAGE) : null;

        binding.tvPeerName.setText(peerName);
        binding.tvMiniName.setText(peerName);
        bindAvatar(binding.tvPeerInitials, binding.ivPeerAvatar, peerName, peerImage);
        bindAvatar(binding.tvMiniInitials, binding.ivMiniAvatar, peerName, peerImage);
        bindAvatar(
                binding.tvSelfInitials,
                binding.ivSelfAvatar,
                viewModel.getSelfDisplayName(),
                viewModel.getSelfImage()
        );
    }

    private void bindAvatar(
            @NonNull TextView initialsView,
            @NonNull ImageView imageView,
            @NonNull String name,
            @Nullable String base64Image
    ) {
        initialsView.setText(AvatarUtils.getInitials(name));
        var bitmap = AvatarUtils.decodeBase64(base64Image);
        if (bitmap != null) {
            imageView.setImageBitmap(bitmap);
            imageView.setVisibility(View.VISIBLE);
            initialsView.setVisibility(View.GONE);
        } else {
            imageView.setVisibility(View.GONE);
            initialsView.setVisibility(View.VISIBLE);
        }
    }

    private void setupClickListeners() {
        binding.btnMinimize.setOnClickListener(v -> {
            var host = getOverlayHost();
            if (host != null) host.minimizeCall();
        });
        binding.minimizedCallCard.setOnClickListener(v -> {
            var host = getOverlayHost();
            if (host != null) host.maximizeCall();
        });
        binding.btnSwitchCamera.setOnClickListener(v -> viewModel.switchCamera());
        binding.btnMic.setOnClickListener(v -> viewModel.toggleMute());
        binding.btnVideo.setOnClickListener(v -> viewModel.toggleVideo());
        binding.btnSpeaker.setOnClickListener(v -> viewModel.toggleSpeaker());
        binding.btnEndCall.setOnClickListener(v -> {
            endedLocally = true;
            viewModel.endOrCancelCall();
        });
    }

    /**
     * Intercepts system back presses to minimize the expanded call overlay instead of closing it.
     */
    private void setupBackHandler() {
        requireActivity().getOnBackPressedDispatcher().addCallback(
                getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        var host = getOverlayHost();
                        if (host != null && !host.isCallMinimized()) {
                            host.minimizeCall();
                            return;
                        }
                        setEnabled(false);
                        requireActivity().getOnBackPressedDispatcher().onBackPressed();
                        setEnabled(true);
                    }
                }
        );
    }

    @Nullable
    private CallOverlayHost getOverlayHost() {
        return getActivity() instanceof CallOverlayHost host ? host : null;
    }

    /**
     * Dismisses the call overlay via the host activity or pops the navigation back stack.
     */
    private void dismissSelf() {
        var host = getOverlayHost();
        if (host != null) {
            host.closeCallOverlay();
            return;
        }
        NavHostFragment.findNavController(this).popBackStack();
    }

    private void renderUiState(@NonNull OutgoingCallViewModel.UiState state) {
        if (!renderCallStage(state.stage())) return;
        renderCallControls(state);
        applySpeakerphone(state.speakerOn());
    }

    private boolean renderCallStage(@NonNull CallStage stage) {
        if (stage instanceof CallStage.Calling) {
            renderCallingStage();
        } else if (stage instanceof CallStage.Ringing) {
            renderRingingStage();
        } else if (stage instanceof CallStage.Connecting) {
            renderConnectingStage();
        } else if (stage instanceof CallStage.Active active) {
            renderActiveStage(active);
        } else if (stage instanceof CallStage.Ended) {
            renderEndedStage();
            return false;
        }
        return true;
    }

    private void renderCallingStage() {
        tonePlayer.startOutgoingRingback();
        setCallStatusText(R.string.call_status_calling);
    }

    private void renderRingingStage() {
        tonePlayer.startOutgoingRingback();
        setCallStatusText(R.string.call_status_ringing);
    }

    private void renderConnectingStage() {
        tonePlayer.stop();
        binding.tvCallStatus.setText(R.string.call_status_connecting);
        binding.tvMiniStatus.setText(R.string.call_status_connecting_short);
    }

    private void renderActiveStage(@NonNull CallStage.Active active) {
        tonePlayer.stop();
        String formatted = formatDuration(active.elapsedSeconds());
        binding.tvCallStatus.setText(getString(R.string.call_status_active_format, formatted));
        binding.tvMiniStatus.setText(formatted);
    }

    private void renderEndedStage() {
        tonePlayer.stop();
        setCallStatusText(R.string.call_status_ended);
        if (!endedLocally && !mediaErrorShown) {
            showCallSnackbar(
                    getString(R.string.info_call_ended_by_peer),
                    getString(R.string.info_call_ended_by_peer_subtitle)
            );
        }
        dismissSelf();
    }

    private void setCallStatusText(int statusResId) {
        binding.tvCallStatus.setText(statusResId);
        binding.tvMiniStatus.setText(statusResId);
    }

    /**
     * Updates the microphone, camera, and speaker control styles, icons, and labels.
     */
    private void renderCallControls(@NonNull OutgoingCallViewModel.UiState state) {
        applyToggleStyle(binding.btnMic, binding.ivMicIcon, binding.tvMicLabel, state.muted());
        binding.ivMicIcon.setImageResource(state.muted() ? R.drawable.ic_mic_off : R.drawable.ic_mic);
        binding.tvMicLabel.setText(
                state.muted() ? R.string.call_control_muted : R.string.call_control_mute
        );

        boolean camOff = !state.cameraEnabled();
        applyToggleStyle(binding.btnVideo, binding.ivVideoIcon, binding.tvVideoLabel, camOff);
        binding.ivVideoIcon.setImageResource(camOff ? R.drawable.ic_videocam_off : R.drawable.ic_videocam);
        binding.ivPipCamIcon.setImageResource(camOff ? R.drawable.ic_videocam_off : R.drawable.ic_videocam);
        binding.tvVideoLabel.setText(
                camOff ? R.string.call_control_cam_off : R.string.call_control_video
        );

        applyToggleStyle(binding.btnSpeaker, binding.ivSpeakerIcon, binding.tvSpeakerLabel, state.speakerOn());
        binding.ivSpeakerIcon.setImageResource(
                state.speakerOn() ? R.drawable.ic_volume_up : R.drawable.ic_hearing
        );
        binding.tvSpeakerLabel.setText(
                state.speakerOn() ? R.string.call_control_speaker : R.string.call_control_earpiece
        );
    }

    /**
     * Applies active or inactive background, icon tint, and label colors to a call control button.
     */
    private void applyToggleStyle(
            @NonNull MaterialCardView card,
            @NonNull ImageView icon,
            @NonNull TextView label,
            boolean active
    ) {
        int bg = ContextCompat.getColor(
                requireContext(), active ? R.color.call_control_active_bg : R.color.call_control_inactive_bg
        );
        int fg = ContextCompat.getColor(
                requireContext(), active ? R.color.call_control_active_fg : R.color.call_control_inactive_fg
        );
        card.setCardBackgroundColor(bg);
        icon.setColorFilter(fg);
        label.setTextColor(fg);
    }

    /**
     * Switches the system audio mode to communication mode for bidirectional call audio.
     */
    private void configureCommunicationAudioMode() {
        var audioManager = (AudioManager) requireContext().getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            previousAudioMode = audioManager.getMode();
            audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);
            audioModeChanged = true;
        }
    }

    /**
     * Restores the system audio mode captured before the call started.
     */
    private void restoreAudioMode() {
        if (!audioModeChanged) return;
        var audioManager = (AudioManager) requireContext().getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            audioManager.setMode(previousAudioMode);
            audioManager.setSpeakerphoneOn(false);
        }
        audioModeChanged = false;
    }

    /**
     * Routes call audio to the loudspeaker when {@code speakerOn} is {@code true}.
     */
    private void applySpeakerphone(boolean speakerOn) {
        var audioManager = (AudioManager) requireContext().getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            audioManager.setSpeakerphoneOn(speakerOn);
        }
    }

    @NonNull
    private static String formatDuration(long totalSeconds) {
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        return String.format(Locale.ROOT, "%02d:%02d", minutes, seconds);
    }
}
