package com.ruplebs.chass.io;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter rendering the 100 chess puzzle level cards in a grid.
 */
public final class PuzzleAdapter extends RecyclerView.Adapter<PuzzleAdapter.PuzzleViewHolder> {

    public interface OnPuzzleClickListener {
        void onPuzzleClick(Puzzle puzzle);
    }

    private final Context context;
    private final List<Puzzle> fullList;
    private final List<Puzzle> displayList;
    private final OnPuzzleClickListener listener;
    private final int greenColor;
    private final int goldColor;
    private final int secondaryColor;
    private final ColorStateList greenTint;
    private final ColorStateList goldTint;
    private final ColorStateList secondaryTint;

    public PuzzleAdapter(Context context, List<Puzzle> puzzles, OnPuzzleClickListener listener) {
        this.context = context;
        this.fullList = new ArrayList<>(puzzles);
        this.displayList = new ArrayList<>(puzzles);
        this.listener = listener;
        this.greenColor = ContextCompat.getColor(context, R.color.green_accent);
        this.goldColor = ContextCompat.getColor(context, R.color.gold_accent);
        this.secondaryColor = ContextCompat.getColor(context, R.color.text_secondary);
        this.greenTint = ColorStateList.valueOf(greenColor);
        this.goldTint = ColorStateList.valueOf(goldColor);
        this.secondaryTint = ColorStateList.valueOf(secondaryColor);
        setHasStableIds(true);
    }

    @Override
    public long getItemId(int position) {
        return displayList.get(position).id;
    }

    public void filterByDifficulty(String difficulty) {
        displayList.clear();
        if ("All".equalsIgnoreCase(difficulty) || difficulty == null || difficulty.isEmpty()) {
            displayList.addAll(fullList);
        } else {
            for (Puzzle p : fullList) {
                if (p.difficulty.equalsIgnoreCase(difficulty) ||
                        ("Advanced".equalsIgnoreCase(difficulty) && "Expert".equalsIgnoreCase(p.difficulty))) {
                    displayList.add(p);
                }
            }
        }
        notifyDataSetChanged();
    }

    public void setFilter(String difficulty) {
        filterByDifficulty(difficulty);
    }

    @NonNull
    @Override
    public PuzzleViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_puzzle_level, parent, false);
        return new PuzzleViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PuzzleViewHolder holder, int position) {
        Puzzle puzzle = displayList.get(position);
        boolean isCompleted = PuzzleManager.isLevelCompleted(context, puzzle.id);
        boolean isUnlocked = PuzzleManager.isLevelUnlocked(context, puzzle.id);

        if (isCompleted) {
            holder.card.setBackgroundResource(R.drawable.bg_puzzle_level_completed);
            holder.tvLevelNumber.setVisibility(View.VISIBLE);
            holder.tvLevelNumber.setText(String.valueOf(puzzle.id));
            holder.tvLevelNumber.setTextColor(greenColor);
            holder.ivLock.setVisibility(View.GONE);

            holder.ivStatus.setVisibility(View.VISIBLE);
            holder.ivStatus.setImageResource(R.drawable.ic_check_gold);
            holder.ivStatus.setImageTintList(greenTint);
            holder.tvStatus.setText("SOLVED");
            holder.tvStatus.setTextColor(greenColor);
        } else if (isUnlocked) {
            holder.card.setBackgroundResource(R.drawable.bg_puzzle_level_unlocked);
            holder.tvLevelNumber.setVisibility(View.VISIBLE);
            holder.tvLevelNumber.setText(String.valueOf(puzzle.id));
            holder.tvLevelNumber.setTextColor(goldColor);
            holder.ivLock.setVisibility(View.GONE);

            holder.ivStatus.setVisibility(View.VISIBLE);
            holder.ivStatus.setImageResource(R.drawable.ic_play_arrow);
            holder.ivStatus.setImageTintList(goldTint);
            holder.tvStatus.setText("PLAY");
            holder.tvStatus.setTextColor(goldColor);
        } else {
            holder.card.setBackgroundResource(R.drawable.bg_puzzle_level_locked);
            holder.tvLevelNumber.setVisibility(View.GONE);
            holder.ivLock.setVisibility(View.VISIBLE);
            holder.ivLock.setImageTintList(secondaryTint);

            holder.ivStatus.setVisibility(View.GONE);
            holder.tvStatus.setText("LVL " + puzzle.id);
            holder.tvStatus.setTextColor(secondaryColor);
        }

        holder.card.setOnClickListener(v -> {
            if (isUnlocked) {
                if (listener != null) {
                    listener.onPuzzleClick(puzzle);
                }
            } else {
                Toast.makeText(context, "Level " + puzzle.id + " is locked! Solve Level " + (puzzle.id - 1) + " first.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public int getItemCount() {
        return displayList.size();
    }

    static class PuzzleViewHolder extends RecyclerView.ViewHolder {
        final LinearLayout card;
        final TextView tvLevelNumber;
        final ImageView ivLock;
        final ImageView ivStatus;
        final TextView tvStatus;

        PuzzleViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.cardPuzzleLevel);
            tvLevelNumber = itemView.findViewById(R.id.tvLevelNumber);
            ivLock = itemView.findViewById(R.id.ivLevelLock);
            ivStatus = itemView.findViewById(R.id.ivLevelStatus);
            tvStatus = itemView.findViewById(R.id.tvLevelStatus);
        }
    }
}
