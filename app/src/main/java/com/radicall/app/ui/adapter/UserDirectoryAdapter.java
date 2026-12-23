package com.radicall.app.ui.adapter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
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
import com.radicall.app.databinding.ItemUserBinding;
import com.radicall.app.domain.users.User;
import com.radicall.app.ui.util.AvatarUtils;

import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * RecyclerView adapter displaying the P2P user directory with online/offline states and call
 * action buttons.
 */
public class UserDirectoryAdapter extends ListAdapter<User, UserDirectoryAdapter.UserViewHolder> {

    public interface OnCallClickListener {
        void onCallClicked(@NotNull User user);
    }

    private static final DiffUtil.ItemCallback<User> DIFF_CALLBACK = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(@NonNull User oldItem, @NonNull User newItem) {
            return oldItem.userId().equals(newItem.userId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull User oldItem, @NonNull User newItem) {
            return oldItem.equals(newItem);
        }
    };

    private final OnCallClickListener onCallClickListener;

    public UserDirectoryAdapter(@NotNull OnCallClickListener onCallClickListener) {
        super(DIFF_CALLBACK);
        this.onCallClickListener = Objects.requireNonNull(
                onCallClickListener, "onCallClickListener must not be null"
        );
    }

    @NonNull
    @Override
    public UserViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        var binding = ItemUserBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new UserViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull UserViewHolder holder, int position) {
        holder.bind(getItem(position), onCallClickListener);
    }

    public static final class UserViewHolder extends RecyclerView.ViewHolder {

        private final ItemUserBinding binding;

        UserViewHolder(@NonNull ItemUserBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NotNull User user, @NotNull OnCallClickListener listener) {
            var context = binding.getRoot().getContext();
            binding.tvDisplayName.setText(user.displayName());
            bindAvatar(context, user);
            bindAvailability(context, user, listener);
        }

        private void bindAvatar(@NonNull Context context, @NotNull User user) {
            int bgAttr = user.online()
                    ? com.google.android.material.R.attr.colorSecondaryContainer
                    : com.google.android.material.R.attr.colorSurfaceContainerHighest;
            int fgAttr = user.online()
                    ? com.google.android.material.R.attr.colorOnSecondaryContainer
                    : com.google.android.material.R.attr.colorOnSurfaceVariant;

            binding.avatarContainer.setBackgroundTintList(ColorStateList.valueOf(resolveColor(context, bgAttr)));
            binding.tvInitials.setTextColor(resolveColor(context, fgAttr));
            binding.tvInitials.setText(AvatarUtils.getInitials(user.displayName()));

            Bitmap avatar = AvatarUtils.decodeBase64(user.image());
            if (avatar != null) {
                binding.ivAvatar.setImageBitmap(avatar);
                binding.ivAvatar.setVisibility(View.VISIBLE);
                binding.tvInitials.setVisibility(View.GONE);
            } else {
                binding.ivAvatar.setVisibility(View.GONE);
                binding.tvInitials.setVisibility(View.VISIBLE);
            }
        }

        private void bindAvailability(
                @NonNull Context context, @NotNull User user, @NotNull OnCallClickListener listener
        ) {
            if (user.online()) {
                bindOnlineState(context, user, listener);
                return;
            }
            bindOfflineState(context);
        }

        private void bindOnlineState(
                @NonNull Context context, @NotNull User user, @NotNull OnCallClickListener listener
        ) {
            binding.tvStatus.setText(R.string.home_status_available);
            binding.tvStatus.setTextColor(
                    resolveColor(context, com.google.android.material.R.attr.colorTertiary)
            );
            binding.btnCall.setEnabled(true);
            binding.btnCall.setAlpha(1f);
            binding.btnCall.setText(R.string.home_call_button);
            binding.btnCall.setIconResource(R.drawable.ic_videocam);
            binding.btnCall.setBackgroundTintList(ColorStateList.valueOf(
                    resolveColor(context, androidx.appcompat.R.attr.colorPrimary)
            ));
            int onPrimary = resolveColor(context, com.google.android.material.R.attr.colorOnPrimary);
            binding.btnCall.setTextColor(onPrimary);
            binding.btnCall.setIconTint(ColorStateList.valueOf(onPrimary));
            binding.btnCall.setOnClickListener(v -> listener.onCallClicked(user));
        }

        private void bindOfflineState(@NonNull Context context) {
            binding.tvStatus.setText(R.string.home_status_offline);
            binding.tvStatus.setTextColor(
                    resolveColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant)
            );
            binding.btnCall.setEnabled(false);
            binding.btnCall.setAlpha(0.6f);
            binding.btnCall.setText(R.string.home_offline_button);
            binding.btnCall.setIcon(null);
            binding.btnCall.setBackgroundTintList(ColorStateList.valueOf(
                    resolveColor(context, com.google.android.material.R.attr.colorSurfaceContainerHighest)
            ));
            binding.btnCall.setTextColor(
                    resolveColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant)
            );
            binding.btnCall.setOnClickListener(null);
        }

        @ColorInt
        private static int resolveColor(@NonNull Context context, @AttrRes int attr) {
            var typedValue = new TypedValue();
            context.getTheme().resolveAttribute(attr, typedValue, true);
            return typedValue.data;
        }
    }
}
