package com.radicall.app.ui.fragment;

import android.animation.Animator;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.media.AudioManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.card.MaterialCardView;
import com.radicall.app.R;
import com.radicall.app.databinding.FragmentOutgoingCallBinding;
import com.radicall.app.domain.calls.MediaType;
import com.radicall.app.ui.util.AvatarUtils;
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

    public static final String ARG_PEER_ID = "peer_id";
    public static final String ARG_PEER_NAME = "peer_name";
    public static final String ARG_PEER_IMAGE = "peer_image";

    private static final int COLOR_ACTIVE_BG = Color.parseColor("#FB2576");
    private static final int COLOR_ACTIVE_FG = Color.parseColor("#14052E");
    private static final int COLOR_INACTIVE_BG = Color.parseColor("#3F0071");
    private static final int COLOR_INACTIVE_FG = Color.parseColor("#F8FAFC");

    private final List<Animator> runningAnimators = new ArrayList<>();
    private FragmentOutgoingCallBinding binding;
    private OutgoingCallViewModel viewModel;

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

        bindPeerAndSelfInfo();
        setupClickListeners();
        startMotionalBackground();
        startVoiceRingAnimations();

        viewModel.uiState().observe(getViewLifecycleOwner(), this::renderUiState);

        var peerId = parsePeerId();
        if (peerId != null) {
            viewModel.startOutgoingCall(peerId, MediaType.VIDEO);
        } else {
            NavHostFragment.findNavController(this).popBackStack();
        }
    }

    @Override
    public void onDestroyView() {
        for (var animator : runningAnimators) {
            animator.cancel();
        }
        runningAnimators.clear();
        super.onDestroyView();
        binding = null;
    }

    @Nullable
    private UUID parsePeerId() {
        var args = getArguments();
        if (args == null) return null;
        String raw = args.getString(ARG_PEER_ID);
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
        bindAvatar(binding.tvPeerInitials, binding.ivPeerAvatar, peerName, peerImage);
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
        binding.btnMinimize.setOnClickListener(
                v -> NavHostFragment.findNavController(this).popBackStack()
        );
        binding.btnSwitchCamera.setOnClickListener(v -> viewModel.switchCamera());
        binding.btnMic.setOnClickListener(v -> viewModel.toggleMute());
        binding.btnVideo.setOnClickListener(v -> viewModel.toggleVideo());
        binding.btnSpeaker.setOnClickListener(v -> viewModel.toggleSpeaker());
        binding.btnEndCall.setOnClickListener(v -> viewModel.endOrCancelCall());
    }

    private void renderUiState(@NonNull OutgoingCallViewModel.UiState state) {
        if (state.stage() instanceof CallStage.Calling) {
            binding.tvCallStatus.setText(R.string.call_status_calling);
        } else if (state.stage() instanceof CallStage.Ringing) {
            binding.tvCallStatus.setText(R.string.call_status_ringing);
        } else if (state.stage() instanceof CallStage.Active active) {
            String formatted = formatDuration(active.elapsedSeconds());
            binding.tvCallStatus.setText(getString(R.string.call_status_active_format, formatted));
        } else if (state.stage() instanceof CallStage.Ended) {
            binding.tvCallStatus.setText(R.string.call_status_ended);
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }

        // Mute button: active highlight when muted
        applyToggleStyle(binding.btnMic, binding.ivMicIcon, binding.tvMicLabel, state.muted());
        binding.ivMicIcon.setImageResource(state.muted() ? R.drawable.ic_mic_off : R.drawable.ic_mic);
        binding.tvMicLabel.setText(
                state.muted() ? R.string.call_control_muted : R.string.call_control_mute
        );

        // Video button: active highlight when camera is off (matching HTML toggle)
        boolean camOff = !state.cameraEnabled();
        applyToggleStyle(binding.btnVideo, binding.ivVideoIcon, binding.tvVideoLabel, camOff);
        binding.ivVideoIcon.setImageResource(camOff ? R.drawable.ic_videocam_off : R.drawable.ic_videocam);
        binding.ivPipCamIcon.setImageResource(camOff ? R.drawable.ic_videocam_off : R.drawable.ic_videocam);
        binding.tvVideoLabel.setText(
                camOff ? R.string.call_control_cam_off : R.string.call_control_video
        );

        // Speaker button: active highlight when speaker is on
        applyToggleStyle(binding.btnSpeaker, binding.ivSpeakerIcon, binding.tvSpeakerLabel, state.speakerOn());
        binding.ivSpeakerIcon.setImageResource(
                state.speakerOn() ? R.drawable.ic_volume_up : R.drawable.ic_hearing
        );
        binding.tvSpeakerLabel.setText(
                state.speakerOn() ? R.string.call_control_speaker : R.string.call_control_earpiece
        );
        applySpeakerphone(state.speakerOn());
    }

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

    private void applySpeakerphone(boolean speakerOn) {
        var audioManager = (AudioManager) requireContext().getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            audioManager.setSpeakerphoneOn(speakerOn);
        }
    }

    private void startMotionalBackground() {
        float density = getResources().getDisplayMetrics().density;
        animateOrb(binding.orbViolet, 55f * density, 40f * density, 1.08f, 0.94f, 14000L, false);
        animateOrb(binding.orbMagenta, -55f * density, 45f * density, 1.0f, 1.16f, 11000L, false);
        animateOrb(binding.orbCyan, 38f * density, -50f * density, 0.95f, 1.12f, 16000L, true);
    }

    private void animateOrb(
            @NonNull View orb,
            float deltaX,
            float deltaY,
            float scaleFrom,
            float scaleTo,
            long durationMs,
            boolean pulseAlpha
    ) {
        orb.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        var tx = ObjectAnimator.ofFloat(orb, View.TRANSLATION_X, -deltaX * 0.5f, deltaX);
        var ty = ObjectAnimator.ofFloat(orb, View.TRANSLATION_Y, -deltaY * 0.5f, deltaY);
        var sx = ObjectAnimator.ofFloat(orb, View.SCALE_X, scaleFrom, scaleTo);
        var sy = ObjectAnimator.ofFloat(orb, View.SCALE_Y, scaleFrom, scaleTo);

        var animators = new ArrayList<Animator>(List.of(tx, ty, sx, sy));
        if (pulseAlpha) {
            animators.add(ObjectAnimator.ofFloat(orb, View.ALPHA, 0.55f, 0.78f));
        }
        for (var anim : animators) {
            var objAnim = (ObjectAnimator) anim;
            objAnim.setRepeatCount(ValueAnimator.INFINITE);
            objAnim.setRepeatMode(ValueAnimator.REVERSE);
        }

        var set = new AnimatorSet();
        set.playTogether(animators);
        set.setDuration(durationMs);
        set.setInterpolator(new AccelerateDecelerateInterpolator());
        set.start();
        runningAnimators.add(set);
    }

    private void startVoiceRingAnimations() {
        startRingPulse(binding.ringPulse1, 0L);
        startRingPulse(binding.ringPulse2, 1300L);
    }

    private void startRingPulse(@NonNull View ring, long startDelayMs) {
        var sx = ObjectAnimator.ofFloat(ring, View.SCALE_X, 0.96f, 1.26f);
        var sy = ObjectAnimator.ofFloat(ring, View.SCALE_Y, 0.96f, 1.26f);
        var alpha = ObjectAnimator.ofFloat(ring, View.ALPHA, 0.55f, 0f);
        for (var anim : List.of(sx, sy, alpha)) {
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setRepeatMode(ValueAnimator.RESTART);
        }
        var set = new AnimatorSet();
        set.playTogether(sx, sy, alpha);
        set.setDuration(2600L);
        set.setStartDelay(startDelayMs);
        set.setInterpolator(new FastOutSlowInInterpolator());
        set.start();
        runningAnimators.add(set);
    }

    @NonNull
    private static String formatDuration(long totalSeconds) {
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        return String.format(Locale.ROOT, "%02d:%02d", minutes, seconds);
    }
}
