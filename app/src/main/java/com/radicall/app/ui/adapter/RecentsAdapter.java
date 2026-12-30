package com.radicall.app.ui.adapter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.text.format.DateUtils;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.AttrRes;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.radicall.app.R;
import com.radicall.app.databinding.ItemCallHistoryBinding;
import com.radicall.app.domain.calls.CallDirection;
import com.radicall.app.domain.calls.CallOutcome;
import com.radicall.app.domain.calls.CallSession;
import com.radicall.app.domain.calls.CallState;
import com.radicall.app.ui.util.AvatarUtils;
import com.radicall.app.ui.viewmodel.RecentsViewModel.CallHistoryItem;

import org.jetbrains.annotations.NotNull;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * RecyclerView adapter rendering call history rows with direction, timestamp, duration/outcome,
 * and quick video call-back action.
 */
public class RecentsAdapter extends ListAdapter<CallHistoryItem, RecentsAdapter.CallHistoryViewHolder> {

    private static final DiffUtil.ItemCallback<CallHistoryItem> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<>() {
                @Override
                public boolean areItemsTheSame(@NonNull CallHistoryItem oldItem, @NonNull CallHistoryItem newItem) {
                    return oldItem.session().callId().equals(newItem.session().callId());
                }

                @Override
                public boolean areContentsTheSame(@NonNull CallHistoryItem oldItem, @NonNull CallHistoryItem newItem) {
                    return oldItem.equals(newItem);
                }
            };

    private final Consumer<CallHistoryItem> onCallBackListener;

    public RecentsAdapter(@NotNull Consumer<CallHistoryItem> onCallBackListener) {
        super(DIFF_CALLBACK);
        this.onCallBackListener = Objects.requireNonNull(
                onCallBackListener, "onCallBackListener must not be null"
        );
    }

    @NonNull
    @Override
    public CallHistoryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        var binding = ItemCallHistoryBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false
        );
        return new CallHistoryViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull CallHistoryViewHolder holder, int position) {
        holder.bind(getItem(position), onCallBackListener);
    }

    public static final class CallHistoryViewHolder extends RecyclerView.ViewHolder {

        private final ItemCallHistoryBinding binding;

        CallHistoryViewHolder(@NonNull ItemCallHistoryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NotNull CallHistoryItem item, @NotNull Consumer<CallHistoryItem> listener) {
            var context = binding.getRoot().getContext();
            binding.tvPeerName.setText(item.peerName());
            bindAvatar(context, item);
            bindCallMeta(context, item);
            bindCallBackButton(context, item, listener);
        }

        private void bindAvatar(@NonNull Context context, @NotNull CallHistoryItem item) {
            int bgAttr = item.missed()
                    ? com.google.android.material.R.attr.colorErrorContainer
                    : com.google.android.material.R.attr.colorSecondaryContainer;
            int fgAttr = item.missed()
                    ? com.google.android.material.R.attr.colorOnErrorContainer
                    : com.google.android.material.R.attr.colorOnSecondaryContainer;

            binding.avatarContainer.setBackgroundTintList(ColorStateList.valueOf(resolveColor(context, bgAttr)));
            binding.tvInitials.setTextColor(resolveColor(context, fgAttr));
            binding.tvInitials.setText(AvatarUtils.getInitials(item.peerName()));

            Bitmap avatar = AvatarUtils.decodeBase64(item.peerImage());
            if (avatar != null) {
                binding.ivAvatar.setImageBitmap(avatar);
                binding.ivAvatar.setVisibility(View.VISIBLE);
                binding.tvInitials.setVisibility(View.GONE);
            } else {
                binding.ivAvatar.setVisibility(View.GONE);
                binding.tvInitials.setVisibility(View.VISIBLE);
            }
        }

        private void bindCallMeta(@NonNull Context context, @NotNull CallHistoryItem item) {
            CallSession session = item.session();
            int iconRes;
            int iconTintAttr;
            if (item.missed()) {
                iconRes = R.drawable.ic_call_missed;
                iconTintAttr = androidx.appcompat.R.attr.colorError;
            } else if (session.direction() == CallDirection.OUTGOING) {
                iconRes = R.drawable.ic_call_made;
                iconTintAttr = com.google.android.material.R.attr.colorTertiary;
            } else {
                iconRes = R.drawable.ic_call_received;
                iconTintAttr = com.google.android.material.R.attr.colorSecondary;
            }

            binding.ivCallDirection.setImageResource(iconRes);
            binding.ivCallDirection.setImageTintList(
                    ColorStateList.valueOf(resolveColor(context, iconTintAttr))
            );

            int textColorAttr = item.missed()
                    ? androidx.appcompat.R.attr.colorError
                    : com.google.android.material.R.attr.colorOnSurfaceVariant;
            binding.tvCallMeta.setTextColor(resolveColor(context, textColorAttr));
            binding.tvCallMeta.setText(context.getString(
                    R.string.recents_meta_format,
                    formatTimestamp(context, session.createdAtMillis()),
                    formatOutcomeOrDuration(context, session, item.missed())
            ));
        }

        private void bindCallBackButton(
                @NonNull Context context,
                @NotNull CallHistoryItem item,
                @NotNull Consumer<CallHistoryItem> listener
        ) {
            int bgAttr = item.missed()
                    ? androidx.appcompat.R.attr.colorPrimary
                    : com.google.android.material.R.attr.colorSecondaryContainer;
            int tintAttr = item.missed()
                    ? com.google.android.material.R.attr.colorOnPrimary
                    : com.google.android.material.R.attr.colorOnSecondaryContainer;

            binding.btnCallBack.setCardBackgroundColor(resolveColor(context, bgAttr));
            binding.ivCallBack.setImageTintList(ColorStateList.valueOf(resolveColor(context, tintAttr)));
            binding.btnCallBack.setAlpha(item.peerOnline() ? 1f : 0.4f);
            binding.btnCallBack.setContentDescription(
                    context.getString(R.string.recents_call_back_cd, item.peerName())
            );
            binding.btnCallBack.setOnClickListener(v -> listener.accept(item));
        }

        @NotNull
        private static String formatTimestamp(@NonNull Context context, long millis) {
            if (DateUtils.isToday(millis)) {
                var time = DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(millis));
                return context.getString(R.string.recents_today_time_format, time);
            }
            var sdf = new SimpleDateFormat("MMM d, h:mm a", Locale.getDefault());
            return sdf.format(new Date(millis));
        }

        @NotNull
        private static String formatOutcomeOrDuration(
                @NonNull Context context, @NotNull CallSession session, boolean missed
        ) {
            if (missed) return context.getString(R.string.recents_status_missed);
            if (session.outcome() == CallOutcome.FAILED) {
                return context.getString(R.string.recents_status_failed);
            }
            if (session.state() == CallState.RINGING) {
                return context.getString(R.string.recents_status_ringing);
            }
            if (session.acceptedAtMillis() != null && session.endedAtMillis() != null) {
                long totalSeconds = Math.max(
                        0L, (session.endedAtMillis() - session.acceptedAtMillis()) / 1000L
                );
                long minutes = totalSeconds / 60L;
                long seconds = totalSeconds % 60L;
                return context.getString(R.string.recents_duration_format, minutes, seconds);
            }
            if (session.state() == CallState.ACCEPTED) {
                return context.getString(R.string.recents_status_active);
            }
            if (session.outcome() == CallOutcome.CANCELED) {
                return context.getString(R.string.recents_status_canceled);
            }
            return context.getString(R.string.recents_status_missed);
        }

        @ColorInt
        private static int resolveColor(@NonNull Context context, @AttrRes int attr) {
            var typedValue = new TypedValue();
            context.getTheme().resolveAttribute(attr, typedValue, true);
            return typedValue.data;
        }
    }
}
