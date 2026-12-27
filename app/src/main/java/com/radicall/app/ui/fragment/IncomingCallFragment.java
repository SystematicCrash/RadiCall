package com.radicall.app.ui.fragment;

import android.Manifest;
import android.animation.Animator;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.navigation.fragment.NavHostFragment;

import com.radicall.app.R;
import com.radicall.app.databinding.FragmentIncomingCallBinding;
import com.radicall.app.domain.calls.MediaType;
import com.radicall.app.ui.CallOverlayHost;
import com.radicall.app.ui.contract.BaseFragment;
import com.radicall.app.ui.util.AvatarUtils;
import com.radicall.app.ui.util.CallAnimations;
import com.radicall.app.ui.util.CallTonePlayer;
import com.radicall.app.ui.viewmodel.IncomingCallViewModel;
import com.radicall.app.ui.viewmodel.IncomingCallViewModel.Stage;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Full-screen incoming call screen with motional ambient background, expanding ring pulses,
 * and options to accept (video or audio-only) or decline.
 */
@AndroidEntryPoint
public class IncomingCallFragment extends BaseFragment<FragmentIncomingCallBinding, IncomingCallViewModel> {

    public static final String ARG_CALL_ID = "call_id";
    public static final String ARG_CALLER_ID = "caller_id";
    public static final String ARG_MEDIA_TYPE = "media_type";

    private final List<Animator> runningAnimators = new ArrayList<>();
    private CallTonePlayer tonePlayer;
    private boolean ringtoneSilenced;

    @Nullable
    private UUID callId;
    @Nullable
    private UUID callerId;
    private MediaType mediaType = MediaType.VIDEO;
    @Nullable
    private Boolean pendingAcceptAudioOnly;
    private final ActivityResultLauncher<String[]> permissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(),
            results -> onPermissionsGranted()
    );

    private void onPermissionsGranted() {
        Boolean audioOnly = pendingAcceptAudioOnly;
        pendingAcceptAudioOnly = null;
        if (audioOnly != null) {
            viewModel.acceptCall(audioOnly);
        }
    }

    @NonNull
    public static Bundle createArgs(
            @NonNull UUID callId,
            @NonNull UUID callerId,
            @NonNull MediaType mediaType
    ) {
        var args = new Bundle();
        args.putString(ARG_CALL_ID, callId.toString());
        args.putString(ARG_CALLER_ID, callerId.toString());
        args.putString(ARG_MEDIA_TYPE, mediaType.name());
        return args;
    }

    @NonNull
    @Override
    protected FragmentIncomingCallBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentIncomingCallBinding.inflate(inflater, container, false);
    }

    @NonNull
    @Override
    protected Class<IncomingCallViewModel> viewModelClass() {
        return IncomingCallViewModel.class;
    }

    @Override
    protected void restoreState(@Nullable Bundle savedInstanceState) {
        callId = parseUuidArg(ARG_CALL_ID);
        callerId = parseUuidArg(ARG_CALLER_ID);
        mediaType = parseMediaTypeArg();
    }

    @Override
    protected void setupViews() {
        tonePlayer = new CallTonePlayer(requireContext());
        CallAnimations.startMotionalBackground(
                binding.orbViolet, binding.orbMagenta, binding.orbCyan, runningAnimators
        );
        CallAnimations.startPulseRings(
                binding.ringPulse1, binding.ringPulse2, 2200L, 1100L, 1.36f, 0.65f, runningAnimators
        );

        if (callId == null || callerId == null) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        viewModel.init(callId, callerId, mediaType);
    }

    @Override
    protected void setupListeners() {
        if (callId == null || callerId == null) return;
        binding.btnDecline.setOnClickListener(v -> viewModel.declineCall());
        binding.btnAccept.setOnClickListener(v -> acceptCall(mediaType == MediaType.AUDIO));
        binding.btnAudioOnly.setOnClickListener(v -> acceptCall(true));
    }

    @Override
    protected void observeViewModel() {
        if (callId == null || callerId == null) return;
        viewModel.uiState().observe(getViewLifecycleOwner(), this::renderUiState);
    }

    @Override
    public void onDestroyView() {
        if (tonePlayer != null) {
            tonePlayer.stop();
            tonePlayer = null;
        }
        CallAnimations.cancelAll(runningAnimators);
        super.onDestroyView();
    }

    public boolean silenceRingtone() {
        if (ringtoneSilenced || tonePlayer == null || !tonePlayer.isPlayingIncoming()) {
            return false;
        }
        ringtoneSilenced = true;
        tonePlayer.stop();
        return true;
    }

    private void acceptCall(boolean audioOnly) {
        var needed = getMissingPermissions(audioOnly);
        if (needed.isEmpty()) {
            viewModel.acceptCall(audioOnly);
            return;
        }
        pendingAcceptAudioOnly = audioOnly;
        permissionLauncher.launch(needed.toArray(new String[0]));
    }

    @NonNull
    private List<String> getMissingPermissions(boolean audioOnly) {
        var needed = new ArrayList<String>();
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.RECORD_AUDIO);
        }
        if (!audioOnly && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.CAMERA);
        }
        return needed;
    }

    private void renderUiState(@NonNull IncomingCallViewModel.UiState state) {
        String callerName = state.callerName();
        binding.tvCallerName.setText(callerName);
        renderCallerAvatar(callerName, state.callerImage());

        boolean isAudioCall = state.mediaType() == MediaType.AUDIO;
        binding.btnAudioOnly.setVisibility(isAudioCall ? View.GONE : View.VISIBLE);
        binding.ivCallBadgeIcon.setImageResource(isAudioCall ? R.drawable.ic_call : R.drawable.ic_videocam);
        binding.btnAccept.setIconResource(isAudioCall ? R.drawable.ic_call : R.drawable.ic_videocam);

        if (state.stage() instanceof Stage.Ringing) {
            renderRingingStage(isAudioCall);
        } else if (state.stage() instanceof Stage.Connecting connecting) {
            renderConnectingStage(connecting);
        } else if (state.stage() instanceof Stage.Accepted accepted) {
            renderAcceptedStage(accepted, callerName, state.callerImage());
        } else if (state.stage() instanceof Stage.Declined) {
            renderDeclinedStage();
        }
    }

    private void renderRingingStage(boolean isAudioCall) {
        if (!ringtoneSilenced) {
            tonePlayer.startIncomingRingtone();
        }
        binding.tvCallBadge.setText(
                isAudioCall ? R.string.incoming_call_badge_audio : R.string.incoming_call_badge_video
        );
        binding.tvCallStatus.setText(R.string.incoming_call_status_ringing);
    }

    private void renderConnectingStage(@NonNull Stage.Connecting connecting) {
        tonePlayer.stop();
        disableActions();
        binding.tvCallBadge.setText(connecting.audioOnly()
                ? R.string.incoming_call_connecting_audio
                : R.string.incoming_call_connecting_video);
        binding.tvCallStatus.setText(connecting.audioOnly()
                ? R.string.incoming_call_establishing_audio
                : R.string.incoming_call_establishing_video);
    }

    private void renderAcceptedStage(
            @NonNull Stage.Accepted accepted,
            @NonNull String callerName,
            @Nullable String callerImage
    ) {
        tonePlayer.stop();
        if (callId == null || callerId == null) return;
        var args = OutgoingCallFragment.createActiveArgs(
                callId, callerId, callerName, callerImage, !accepted.audioOnly()
        );
        if (getActivity() instanceof CallOverlayHost host) {
            NavHostFragment.findNavController(this).popBackStack();
            host.showOutgoingCall(args);
            return;
        }
        NavHostFragment.findNavController(this)
                .navigate(R.id.action_incoming_call_to_outgoing_call, args);
    }

    private void renderDeclinedStage() {
        tonePlayer.stop();
        disableActions();
        binding.tvCallBadge.setText(R.string.incoming_call_declined);
        binding.tvCallStatus.setText(R.string.incoming_call_closed);
        NavHostFragment.findNavController(this).popBackStack();
    }

    private void disableActions() {
        binding.btnAccept.setEnabled(false);
        binding.btnDecline.setEnabled(false);
        binding.btnAudioOnly.setEnabled(false);
    }

    private void renderCallerAvatar(@NonNull String name, @Nullable String base64Image) {
        binding.tvCallerInitials.setText(AvatarUtils.getInitials(name));
        var bitmap = AvatarUtils.decodeBase64(base64Image);
        if (bitmap != null) {
            binding.ivCallerAvatar.setImageBitmap(bitmap);
            binding.ivCallerAvatar.setVisibility(View.VISIBLE);
            binding.tvCallerInitials.setVisibility(View.GONE);
        } else {
            binding.ivCallerAvatar.setVisibility(View.GONE);
            binding.tvCallerInitials.setVisibility(View.VISIBLE);
        }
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

    @NonNull
    private MediaType parseMediaTypeArg() {
        var args = getArguments();
        String raw = args != null ? args.getString(ARG_MEDIA_TYPE) : null;
        if (raw == null) return MediaType.VIDEO;
        try {
            return MediaType.valueOf(raw);
        } catch (IllegalArgumentException ignored) {
            return MediaType.VIDEO;
        }
    }
}
