package com.ruplebs.chass.io;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * High-performance RecyclerView adapter for displaying Top 100 players.
 * Renders custom rank badges (Gold, Silver, Bronze, Slate), verification badges,
 * and highlights the active user's row.
 */
public class LeaderboardAdapter extends RecyclerView.Adapter<LeaderboardAdapter.ViewHolder> {

    private final List<PlayerProfile> mPlayers = new ArrayList<>();
    private String mCurrentUid = "";

    public void setData(List<PlayerProfile> list, String currentUid) {
        mPlayers.clear();
        if (list != null) {
            mPlayers.addAll(list);
        }
        mCurrentUid = (currentUid != null) ? currentUid : "";
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_leaderboard_player, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        PlayerProfile player = mPlayers.get(position);
        int rank = position + 1;
        Context context = holder.itemView.getContext();

        holder.tvRank.setText(String.valueOf(rank));
        holder.tvName.setText(player.getDisplayName());
        String uidText = (player.getPlayerUid() != null && !player.getPlayerUid().trim().isEmpty())
                ? "UID: " + player.getPlayerUid() + " • "
                : "";
        holder.tvStats.setText(uidText + player.getTotalWins() + "W • " + player.getTotalLosses() + "L • " + player.getTotalDraws() + "D");

        // खिलाड़ी का वास्तविक सीज़न स्कोर (PTS) प्रदर्शित करें
        holder.tvScore.setText(String.valueOf(player.getCurrentSeasonScore()));

        // Verified Google badge
        holder.ivVerified.setVisibility(player.isGoogleAccount() ? View.VISIBLE : View.GONE);

        // Rank badge styling
        if (rank == 1) {
            holder.tvRank.setBackgroundResource(R.drawable.bg_rank_gold);
            holder.tvRank.setTextColor(Color.parseColor("#151515"));
        } else if (rank == 2) {
            holder.tvRank.setBackgroundResource(R.drawable.bg_rank_silver);
            holder.tvRank.setTextColor(Color.parseColor("#151515"));
        } else if (rank == 3) {
            holder.tvRank.setBackgroundResource(R.drawable.bg_rank_bronze);
            holder.tvRank.setTextColor(Color.WHITE);
        } else {
            holder.tvRank.setBackgroundResource(R.drawable.bg_rank_normal);
            holder.tvRank.setTextColor(ContextCompat.getColor(context, R.color.text_primary));
        }

        // Highlight current user
        boolean isCurrentUser = !mCurrentUid.isEmpty() && mCurrentUid.equals(player.getUid());
        if (isCurrentUser) {
            holder.itemView.setBackgroundColor(ContextCompat.getColor(context, R.color.surface_elevated));
        } else {
            holder.itemView.setBackgroundResource(R.drawable.bg_card_rounded);
        }
    }

    @Override
    public int getItemCount() {
        return mPlayers.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvRank;
        TextView tvName;
        TextView tvStats;
        TextView tvScore;
        ImageView ivVerified;

        ViewHolder(View itemView) {
            super(itemView);
            tvRank = itemView.findViewById(R.id.tvPlayerRank);
            tvName = itemView.findViewById(R.id.tvPlayerName);
            tvStats = itemView.findViewById(R.id.tvPlayerStats);
            tvScore = itemView.findViewById(R.id.tvPlayerScore);
            ivVerified = itemView.findViewById(R.id.ivVerifiedBadge);
        }
    }
}
