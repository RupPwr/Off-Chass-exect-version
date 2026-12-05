package com.ruplebs.chass.io;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/**
 * Adapter for rendering the 3x3 responsive grid of 9 animal avatars.
 * Supports real-time selection highlight and visual feedback.
 */
public class AvatarGridAdapter extends RecyclerView.Adapter<AvatarGridAdapter.AvatarViewHolder> {

    public interface OnAvatarSelectedListener {
        void onAvatarSelected(String avatarId);
    }

    private final Context context;
    private final List<AvatarManager.AvatarInfo> avatars;
    private String selectedAvatarId;
    private final OnAvatarSelectedListener listener;

    private final int colorGold;
    private final int colorTextPrimary;

    public AvatarGridAdapter(@NonNull Context context,
                             @NonNull List<AvatarManager.AvatarInfo> avatars,
                             @NonNull String initialSelectedId,
                             @NonNull OnAvatarSelectedListener listener) {
        this.context = context;
        this.avatars = avatars;
        this.selectedAvatarId = AvatarManager.sanitizeAvatarId(initialSelectedId);
        this.listener = listener;

        this.colorGold = ContextCompat.getColor(context, R.color.gold_accent);
        this.colorTextPrimary = ContextCompat.getColor(context, R.color.text_primary);
    }

    @NonNull
    @Override
    public AvatarViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_avatar_grid, parent, false);
        return new AvatarViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull AvatarViewHolder holder, int position) {
        AvatarManager.AvatarInfo item = avatars.get(position);
        boolean isSelected = item.getId().equals(selectedAvatarId);

        holder.tvItemAvatarName.setText(item.getName());
        AvatarManager.loadAvatarIntoImageView(context, item.getId(), holder.ivItemAvatar, 128);

        if (isSelected) {
            holder.containerAvatarItem.setBackgroundResource(R.drawable.bg_avatar_picker_selected);
            holder.ivItemAvatarSelectedBadge.setVisibility(View.VISIBLE);
            holder.tvItemAvatarName.setTextColor(colorGold);
        } else {
            holder.containerAvatarItem.setBackgroundResource(R.drawable.bg_avatar_picker_unselected);
            holder.ivItemAvatarSelectedBadge.setVisibility(View.GONE);
            holder.tvItemAvatarName.setTextColor(colorTextPrimary);
        }

        holder.itemView.setOnClickListener(v -> {
            int currentPos = holder.getBindingAdapterPosition();
            if (currentPos != RecyclerView.NO_POSITION) {
                String newId = avatars.get(currentPos).getId();
                if (!newId.equals(selectedAvatarId)) {
                    int prevPos = findPositionById(selectedAvatarId);
                    selectedAvatarId = newId;
                    if (prevPos != RecyclerView.NO_POSITION) {
                        notifyItemChanged(prevPos);
                    }
                    notifyItemChanged(currentPos);
                }
                listener.onAvatarSelected(selectedAvatarId);
            }
        });
    }

    private int findPositionById(String avatarId) {
        if (avatarId == null) return RecyclerView.NO_POSITION;
        for (int i = 0; i < avatars.size(); i++) {
            if (avatarId.equals(avatars.get(i).getId())) {
                return i;
            }
        }
        return RecyclerView.NO_POSITION;
    }

    @Override
    public int getItemCount() {
        return avatars.size();
    }

    public String getSelectedAvatarId() {
        return selectedAvatarId;
    }

    public void setSelectedAvatarId(String avatarId) {
        String sanitized = AvatarManager.sanitizeAvatarId(avatarId);
        if (sanitized.equals(this.selectedAvatarId)) return;
        int prevPos = findPositionById(this.selectedAvatarId);
        this.selectedAvatarId = sanitized;
        int newPos = findPositionById(sanitized);
        if (prevPos != RecyclerView.NO_POSITION) notifyItemChanged(prevPos);
        if (newPos != RecyclerView.NO_POSITION) notifyItemChanged(newPos);
    }

    static class AvatarViewHolder extends RecyclerView.ViewHolder {
        final FrameLayout containerAvatarItem;
        final ImageView ivItemAvatar;
        final ImageView ivItemAvatarSelectedBadge;
        final TextView tvItemAvatarName;

        AvatarViewHolder(@NonNull View itemView) {
            super(itemView);
            containerAvatarItem = itemView.findViewById(R.id.containerAvatarItem);
            ivItemAvatar = itemView.findViewById(R.id.ivItemAvatar);
            ivItemAvatarSelectedBadge = itemView.findViewById(R.id.ivItemAvatarSelectedBadge);
            tvItemAvatarName = itemView.findViewById(R.id.tvItemAvatarName);
        }
    }
}
