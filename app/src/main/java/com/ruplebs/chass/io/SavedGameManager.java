package com.ruplebs.chass.io;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Thread-safe, atomic persistent manager for saving and resuming ongoing chess matches.
 * Uses atomic file replacement (.tmp -> .bak -> target) to survive app process death,
 * force closes, and device restarts without state corruption.
 */
public final class SavedGameManager {

    public static final String SAVED_MATCH_FILE_NAME = "saved_chess_match.json";

    private static final Object LOCK = new Object();

    private SavedGameManager() {
        // Utility class
    }

    public static final class SavedGameState {
        public final ChessGame game;
        public final int gameMode;
        public final ChessGame.Side humanSide;
        public final int engineElo;
        public final boolean isFlipped;
        public final long savedTimestamp;
        public final String fen;
        public final String pgn;
        public final ChessGame.Side turn;
        public final List<String> uciMoves;
        public final int moveNumber;
        public final String turnText;
        public final boolean isAiMode;

        public SavedGameState(ChessGame game, int gameMode, ChessGame.Side humanSide,
                              int engineElo, boolean isFlipped, long savedTimestamp,
                              String fen, String pgn, ChessGame.Side turn, List<String> uciMoves) {
            this.game = game;
            this.gameMode = gameMode;
            this.humanSide = humanSide;
            this.engineElo = engineElo;
            this.isFlipped = isFlipped;
            this.savedTimestamp = savedTimestamp;
            this.fen = fen;
            this.pgn = pgn;
            this.turn = turn;
            this.uciMoves = Collections.unmodifiableList(new ArrayList<>(uciMoves));
            this.moveNumber = (uciMoves.size() + 2) / 2;
            this.turnText = (turn == ChessGame.Side.WHITE ? "White" : "Black");
            this.isAiMode = (gameMode == MainActivity.MODE_PC_VS_PLAYER);
        }
    }

    // ==========================================
    // Context-based APIs
    // ==========================================

    public static boolean saveGame(Context context, ChessGame game, int gameMode,
                                   ChessGame.Side humanSide, int engineElo, boolean isFlipped) {
        if (context == null) return false;
        return saveGame(context.getFilesDir(), game, gameMode, humanSide, engineElo, isFlipped);
    }

    public static SavedGameState loadSavedGame(Context context) {
        if (context == null) return null;
        return loadSavedGame(context.getFilesDir());
    }

    public static boolean hasSavedGame(Context context) {
        if (context == null) return false;
        return hasSavedGame(context.getFilesDir());
    }

    public static void clearSavedGame(Context context) {
        if (context == null) return;
        clearSavedGame(context.getFilesDir());
    }

    // ==========================================
    // File/Directory-based APIs (for testing and direct storage)
    // ==========================================

    public static boolean saveGame(File baseDir, ChessGame game, int gameMode,
                                   ChessGame.Side humanSide, int engineElo, boolean isFlipped) {
        if (baseDir == null || game == null) return false;
        if (game.isGameOver()) return false;

        synchronized (LOCK) {
            FileOutputStream fos = null;
            File tempFile = new File(baseDir, SAVED_MATCH_FILE_NAME + ".tmp");
            File targetFile = new File(baseDir, SAVED_MATCH_FILE_NAME);
            File backupFile = new File(baseDir, SAVED_MATCH_FILE_NAME + ".bak");

            try {
                if (!baseDir.exists() && !baseDir.mkdirs()) {
                    return false;
                }

                JSONObject json = new JSONObject();
                json.put("version", 1);
                json.put("timestamp", System.currentTimeMillis());
                json.put("gameMode", gameMode);
                json.put("humanSide", humanSide != null ? humanSide.ordinal() : 0);
                json.put("engineElo", engineElo);
                json.put("isFlipped", isFlipped);
                json.put("fen", game.toFen());
                json.put("pgn", game.toPgn());
                json.put("turn", game.sideToMove().ordinal());
                json.put("lastMoveFrom", game.getLastMoveFrom());
                json.put("lastMoveTo", game.getLastMoveTo());
                json.put("wk", game.hasCastlingWk());
                json.put("wq", game.hasCastlingWq());
                json.put("bk", game.hasCastlingBk());
                json.put("bq", game.hasCastlingBq());
                json.put("enPassant", game.getEnPassantSquare());
                json.put("halfMoves", game.getHalfMoves());
                json.put("fullMoves", game.getFullMoves());

                JSONArray movesArray = new JSONArray();
                for (ChessGame.MoveRecord record : game.getHistory()) {
                    if (record != null && record.uci != null) {
                        movesArray.put(record.uci);
                    }
                }
                json.put("uciMoves", movesArray);

                JSONArray whiteCaptures = new JSONArray();
                for (char c : game.getCapturedWhitePieces()) {
                    whiteCaptures.put(String.valueOf(c));
                }
                json.put("capturedWhite", whiteCaptures);

                JSONArray blackCaptures = new JSONArray();
                for (char c : game.getCapturedBlackPieces()) {
                    blackCaptures.put(String.valueOf(c));
                }
                json.put("capturedBlack", blackCaptures);

                byte[] data = json.toString().getBytes(StandardCharsets.UTF_8);

                // Write to temp file
                fos = new FileOutputStream(tempFile);
                fos.write(data);
                fos.flush();
                try {
                    fos.getFD().sync();
                } catch (Exception ignored) {
                }
                fos.close();
                fos = null;

                // Atomic rename strategy
                if (targetFile.exists()) {
                    if (backupFile.exists() && !backupFile.delete()) {
                        backupFile.delete();
                    }
                    if (!targetFile.renameTo(backupFile)) {
                        // Rename failed
                        tempFile.delete();
                        return false;
                    }
                }

                if (!tempFile.renameTo(targetFile)) {
                    // Failed to rename temp to target; attempt restoring backup
                    if (backupFile.exists()) {
                        backupFile.renameTo(targetFile);
                    }
                    tempFile.delete();
                    return false;
                }

                // Clean up backup file upon successful write
                if (backupFile.exists()) {
                    backupFile.delete();
                }
                return true;
            } catch (Exception e) {
                if (fos != null) {
                    try {
                        fos.close();
                    } catch (IOException ignored) {}
                }
                if (tempFile.exists()) {
                    tempFile.delete();
                }
                return false;
            }
        }
    }

    public static SavedGameState loadSavedGame(File baseDir) {
        if (baseDir == null) return null;

        synchronized (LOCK) {
            File targetFile = new File(baseDir, SAVED_MATCH_FILE_NAME);
            File backupFile = new File(baseDir, SAVED_MATCH_FILE_NAME + ".bak");

            // If target file is missing but backup exists (interrupted write), restore backup
            if (!targetFile.exists() && backupFile.exists()) {
                backupFile.renameTo(targetFile);
            }

            if (!targetFile.exists() || targetFile.length() == 0) {
                return null;
            }

            try (FileInputStream fis = new FileInputStream(targetFile);
                 ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[1024];
                int read;
                while ((read = fis.read(buffer)) != -1) {
                    baos.write(buffer, 0, read);
                }
                String jsonStr = new String(baos.toByteArray(), StandardCharsets.UTF_8);
                if (jsonStr.trim().isEmpty()) {
                    return null;
                }

                JSONObject json = new JSONObject(jsonStr);
                int gameMode = json.optInt("gameMode", MainActivity.MODE_PC_VS_PLAYER);
                int humanSideOrd = json.optInt("humanSide", 0);
                ChessGame.Side humanSide = (humanSideOrd == 1) ? ChessGame.Side.BLACK : ChessGame.Side.WHITE;
                int engineElo = json.optInt("engineElo", 1400);
                boolean isFlipped = json.optBoolean("isFlipped", false);
                long timestamp = json.optLong("timestamp", 0);
                String savedFen = json.optString("fen", "");
                String savedPgn = json.optString("pgn", "");
                int turnOrd = json.optInt("turn", 0);
                ChessGame.Side turn = (turnOrd == 1) ? ChessGame.Side.BLACK : ChessGame.Side.WHITE;

                List<String> uciMoves = new ArrayList<>();
                JSONArray movesArray = json.optJSONArray("uciMoves");
                if (movesArray != null) {
                    for (int i = 0; i < movesArray.length(); i++) {
                        uciMoves.add(movesArray.getString(i));
                    }
                }

                // Reconstruct full chess game state from origin move-by-move
                ChessGame restoredGame = new ChessGame();
                for (String uci : uciMoves) {
                    ChessGame.MoveEvent event = restoredGame.tryUciMove(uci);
                    if (event == null) {
                        // Move validation failed - data corruption detected!
                        return null;
                    }
                }

                // Data integrity verification: compare FEN
                if (!savedFen.isEmpty() && !restoredGame.toFen().equals(savedFen)) {
                    return null;
                }

                return new SavedGameState(restoredGame, gameMode, humanSide, engineElo, isFlipped,
                        timestamp, savedFen, savedPgn, turn, uciMoves);
            } catch (Exception e) {
                return null;
            }
        }
    }

    public static boolean hasSavedGame(File baseDir) {
        if (baseDir == null) return false;
        synchronized (LOCK) {
            File targetFile = new File(baseDir, SAVED_MATCH_FILE_NAME);
            File backupFile = new File(baseDir, SAVED_MATCH_FILE_NAME + ".bak");
            if (!targetFile.exists() && !backupFile.exists()) {
                return false;
            }
            // Ensure data integrity before declaring available
            return loadSavedGame(baseDir) != null;
        }
    }

    public static void clearSavedGame(File baseDir) {
        if (baseDir == null) return;
        synchronized (LOCK) {
            File targetFile = new File(baseDir, SAVED_MATCH_FILE_NAME);
            File backupFile = new File(baseDir, SAVED_MATCH_FILE_NAME + ".bak");
            File tempFile = new File(baseDir, SAVED_MATCH_FILE_NAME + ".tmp");

            if (targetFile.exists()) targetFile.delete();
            if (backupFile.exists()) backupFile.delete();
            if (tempFile.exists()) tempFile.delete();
        }
    }
}

