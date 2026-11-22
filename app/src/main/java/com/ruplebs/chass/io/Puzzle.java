package com.ruplebs.chass.io;

import java.util.Collections;
import java.util.List;

/**
 * Model representing a curated tactical chess puzzle.
 */
public final class Puzzle {
    public final int id;
    public final String title;
    public final String theme;
    public final String difficulty;
    public final String fen;
    public final List<String> solution;
    public final int rating;
    public final ChessGame.Side toMove;

    public Puzzle(int id, String title, String theme, String difficulty,
                  String fen, List<String> solution, int rating) {
        this.id = id;
        this.title = title;
        this.theme = theme;
        this.difficulty = difficulty;
        this.fen = fen;
        this.solution = Collections.unmodifiableList(solution);
        this.rating = rating;

        // Parse active side from FEN
        ChessGame.Side side = ChessGame.Side.WHITE;
        if (fen != null) {
            String[] parts = fen.trim().split("\\s+");
            if (parts.length > 1 && "b".equalsIgnoreCase(parts[1])) {
                side = ChessGame.Side.BLACK;
            }
        }
        this.toMove = side;
    }
}

