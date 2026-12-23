package com.radicall.app.ui.fragment;

import android.animation.Animator;
import android.content.Context;
import android.graphics.Color;
import android.media.AudioManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.card.MaterialCardView;
import com.radicall.app.R;
import com.radicall.app.databinding.FragmentOutgoingCallBinding;
import com.radicall.app.domain.calls.MediaType;
import com.radicall.app.ui.CallOverlayHost;
import com.radicall.app.ui.util.AvatarUtils;
import com.radicall.app.ui.util.CallAnimations;
import com.radicall.app.ui.util.CallTonePlayer;
import com.radicall.app.ui.util.ServerSnackbar;
import com.radicall.app.ui.viewmodel.OutgoingCallViewModel;
import com.radicall.app.ui.viewmodel.OutgoingCallViewModel.CallStage;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Full-screen outgoing & active call stage with a motional ambient background, expanding voice
 * rings, self-view PiP, and live call control dock.
 */
@AndroidEntryPoint
public class OutgoingCallFragment extends Fragment {

    public static final String TAG = "outgoing_call_overlay";
    public static final String ARG_PEER_ID = "peer_id";
    public static final String ARG_PEER_NAME = "peer_name";
    public static final String ARG_PEER_IMAGE = "peer_image";
    public static final String ARG_CALL_ID = "call_id";
    public static final String ARG_CAMERA_ENABLED = "camera_enabled";

    private static final int COLOR_ACTIVE_BG = Color.parseColor("#FB2576");
    private static final int COLOR_ACTIVE_FG = Color.parseColor("#14052E");
    private static final int COLOR_INACTIVE_BG = Color.parseColor("#3F0071");
    private static final int COLOR_INACTIVE_FG = Color.parseColor("#F8FAFC");

    private final List<Animator> runningAnimators = new ArrayList<>();
    private FragmentOutgoingCallBinding binding;
    private OutgoingCallViewModel viewModel;
    private CallTonePlayer tonePlayer;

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

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentOutgoingCallBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(OutgoingCallViewModel.class);
        tonePlayer = new CallTonePlayer(requireContext());

        bindPeerAndSelfInfo();
        setupClickListeners();
        setupBackHandler();
        CallAnimations.startMotionalBackground(
                binding.orbViolet, binding.orbMagenta, binding.orbCyan, runningAnimators
        );
        CallAnimations.startPulseRings(
                binding.ringPulse1, binding.ringPulse2, 2600L, 1300L, 1.26f, 0.55f, runningAnimators
        );

        viewModel.uiState().observe(getViewLifecycleOwner(), this::renderUiState);
        observeConnectionError();
        initializeCallFromArgs();
    }

    private void observeConnectionError() {
        viewModel.connectionError().observe(getViewLifecycleOwner(), failed -> {
            if (Boolean.TRUE.equals(failed)) {
                viewModel.resetConnectionError();
                ServerSnackbar.show(
                        requireActivity().findViewById(R.id.fragmentContainer),
                        requireActivity().findViewById(R.id.bottomNavigation),
                        getString(R.string.error_call_connection_failed),
                        null,
                        null
                );
            }
        });
    }

    private void initializeCallFromArgs() {
        var activeCallId = parseUuidArg(ARG_CALL_ID);
        var peerId = parseUuidArg(ARG_PEER_ID);
        if (activeCallId != null) {
            boolean cameraEnabled = getArguments() == null || getArguments().getBoolean(ARG_CAMERA_ENABLED, true);
            viewModel.attachActiveCall(activeCallId, cameraEnabled);
        } else if (peerId != null) {
            viewModel.startOutgoingCall(peerId, MediaType.VIDEO);
        } else {
            dismissSelf();
        }
    }

    /** Crossfades between the expanded call stage and minimized card based on overlay progress. */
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
        binding.topCallHeader.setVisibility(expandedVisibility);
        binding.centerStage.setVisibility(expandedVisibility);
        binding.pipCard.setVisibility(expandedVisibility);
        binding.callControlDock.setVisibility(expandedVisibility);

        binding.minimizedCallCard.setAlpha(miniAlpha);
        binding.minimizedCallCard.setVisibility(miniAlpha > 0.02f ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onDestroyView() {
        if (tonePlayer != null) {
            tonePlayer.stop();
            tonePlayer = null;
        }
        CallAnimations.cancelAll(runningAnimators);
        super.onDestroyView();
        binding = null;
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
        binding.btnEndCall.setOnClickListener(v -> viewModel.endOrCancelCall());
    }

    /** Intercepts system back presses to minimize the expanded call overlay instead of closing it. */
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

    /** Dismisses the call overlay via the host activity or pops the navigation back stack. */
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

    private void renderActiveStage(@NonNull CallStage.Active active) {
        tonePlayer.stop();
        String formatted = formatDuration(active.elapsedSeconds());
        binding.tvCallStatus.setText(getString(R.string.call_status_active_format, formatted));
        binding.tvMiniStatus.setText(formatted);
    }

    private void renderEndedStage() {
        tonePlayer.stop();
        setCallStatusText(R.string.call_status_ended);
        dismissSelf();
    }

    private void setCallStatusText(int statusResId) {
        binding.tvCallStatus.setText(statusResId);
        binding.tvMiniStatus.setText(statusResId);
    }

    /** Updates the microphone, camera, and speaker control styles, icons, and labels. */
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

    /** Applies active or inactive background, icon tint, and label colors to a call control button. */
    private void applyToggleStyle(
            @NonNull MaterialCardView card,
            @NonNull ImageView icon,
            @NonNull TextView label,
            boolean active
    ) {
        int bg = active ? COLOR_ACTIVE_BG : COLOR_INACTIVE_BG;
        int fg = active ? COLOR_ACTIVE_FG : COLOR_INACTIVE_FG;
        card.setCardBackgroundColor(bg);
        icon.setColorFilter(fg);
        label.setTextColor(fg);
    }

    /** Routes call audio to the loudspeaker when {@code speakerOn} is {@code true}. */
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
