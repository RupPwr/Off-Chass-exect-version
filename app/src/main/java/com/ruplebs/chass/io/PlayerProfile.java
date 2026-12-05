package com.ruplebs.chass.io;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Local data model representing the player profile stored entirely on device in SharedPreferences.
 * 100% offline, privacy-focused, zero network or cloud dependencies.
 */
public class PlayerProfile {

    public static final String PREFS_NAME = "chass_prefs";

    // Primary local SharedPreferences keys
    public static final String KEY_PLAYER_NAME = "player_name";
    public static final String KEY_PLAYER_AVATAR = "player_avatar";
    public static final String KEY_PLAYER_COUNTRY = "player_country";
    public static final String KEY_PLAYER_LEVEL = "player_level";
    public static final String KEY_PLAYER_RATING = "player_elo_rating";
    public static final String KEY_PROFILE_COMPLETED = "profile_completed";
    public static final String KEY_STAT_WINS = "stat_wins";
    public static final String KEY_STAT_LOSSES = "stat_losses";
    public static final String KEY_STAT_DRAWS = "stat_draws";
    public static final String KEY_STAT_PLAYED = "stat_played";

    // Backward-compatible guest backup keys from earlier versions
    public static final String PREF_GUEST_NAME = "guest_backup_name";
    public static final String PREF_GUEST_AVATAR = "guest_backup_avatar";
    public static final String PREF_GUEST_COUNTRY = "guest_backup_country";
    public static final String PREF_GUEST_LEVEL = "guest_backup_level";
    public static final String PREF_GUEST_RATING = "guest_backup_rating";
    public static final String PREF_GUEST_WINS = "guest_backup_wins";
    public static final String PREF_GUEST_LOSSES = "guest_backup_losses";
    public static final String PREF_GUEST_DRAWS = "guest_backup_draws";
    public static final String PREF_GUEST_COMPLETED = "guest_backup_completed";

    public static final String[] CHESS_LEVELS = new String[] {
            "New to Chess",
            "Beginner",
            "Casual",
            "Club Novice",
            "Intermediate",
            "Advanced",
            "Expert"
    };

    public static final long MIN_RATING = 0L;
    public static final long MAX_RATING = 2100L;
    public static final long DEFAULT_RATING = 250L;

    private String displayName;
    private String avatarId;
    private String country;
    private String chessLevel;
    private boolean profileCompleted;
    private long rating;
    private int totalWins;
    private int totalLosses;
    private int totalDraws;

    // Puzzle progression fields
    private int unlockedPuzzleLevel;
    private int completedPuzzleCount;
    private List<Integer> solvedPuzzles;

    // Local settings
    private boolean soundEnabled;
    private boolean hapticEnabled;
    private int boardThemeIndex;
    private int pieceThemeIndex;
    private boolean animationsEnabled;
    private boolean highlightLastMove;
    private boolean showLegalMoveDots;
    private boolean showCoordinates;
    private boolean checkIndicator;
    private boolean alwaysPromoteToQueen;

    public PlayerProfile() {
        this.displayName = "Player";
        this.avatarId = AvatarManager.DEFAULT_AVATAR;
        this.country = "India";
        this.chessLevel = "Beginner";
        this.profileCompleted = false;
        this.rating = DEFAULT_RATING;
        this.totalWins = 0;
        this.totalLosses = 0;
        this.totalDraws = 0;
        this.unlockedPuzzleLevel = 1;
        this.completedPuzzleCount = 0;
        this.solvedPuzzles = new ArrayList<>();
        this.soundEnabled = true;
        this.hapticEnabled = true;
        this.boardThemeIndex = 0;
        this.pieceThemeIndex = 0;
        this.animationsEnabled = true;
        this.highlightLastMove = true;
        this.showLegalMoveDots = true;
        this.showCoordinates = true;
        this.checkIndicator = true;
        this.alwaysPromoteToQueen = false;
    }

    public PlayerProfile(String displayName) {
        this();
        setDisplayName(displayName);
    }

    /**
     * Calculates the match points delta from the player's rating and the selected AI difficulty.
     * Each 100-Elo difficulty step adds 2 points to wins, increases the loss penalty gradually
     * from 5 to 74 points, and adds 1 point to draws.
     * Result is clamped so the player rating remains strictly within [MIN_RATING, MAX_RATING].
     */
    public static int calculateEloDelta(long playerRating, int opponentElo, boolean isWin, boolean isDraw) {
        long rA = Math.max(MIN_RATING, Math.min(MAX_RATING, playerRating));
        long rB = Math.max(100L, Math.min(MAX_RATING, opponentElo));
        int difficultyLevel = (int) (Math.round(rB / 100.0) * 100);
        difficultyLevel = Math.max(100, Math.min((int) MAX_RATING, difficultyLevel));
        int levelSteps = (difficultyLevel - 100) / 100;

        int delta;
        if (isWin) {
            delta = 3 + 2 * levelSteps;
        } else if (isDraw) {
            delta = 1 + levelSteps;
        } else {
            int lossPenalty = 5 + (69 * levelSteps + 10) / 20;
            delta = -lossPenalty;
        }

        long target = rA + delta;
        if (target > MAX_RATING) {
            delta = (int) (MAX_RATING - rA);
        } else if (target < MIN_RATING) {
            delta = (int) (MIN_RATING - rA);
        }

        return delta;
    }

    /**
     * Loads the player profile from local SharedPreferences.
     * Maintains full backward compatibility with previously stored guest backup keys.
     */
    public static PlayerProfile load(Context context) {
        PlayerProfile profile = new PlayerProfile();
        if (context == null) return profile;

        try {
            SharedPreferences p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);

            // Load name with fallbacks
            String name = p.getString(KEY_PLAYER_NAME, null);
            if (name == null || name.trim().isEmpty()) {
                name = p.getString(PREF_GUEST_NAME, "Player");
            }
            profile.setDisplayName(name);

            // Load avatar with fallbacks
            String avatar = p.getString(KEY_PLAYER_AVATAR, null);
            if (avatar == null || avatar.trim().isEmpty()) {
                avatar = p.getString(PREF_GUEST_AVATAR, AvatarManager.DEFAULT_AVATAR);
            }
            profile.setAvatarId(avatar);

            // Load country with fallbacks
            String country = p.getString(KEY_PLAYER_COUNTRY, null);
            if (country == null || country.trim().isEmpty()) {
                country = p.getString(PREF_GUEST_COUNTRY, "India");
            }
            profile.setCountry(country);

            // Load chess level with fallbacks
            String level = p.getString(KEY_PLAYER_LEVEL, null);
            if (level == null || level.trim().isEmpty()) {
                level = p.getString(PREF_GUEST_LEVEL, "Beginner");
            }
            profile.setChessLevel(level);

            // Profile completion flag
            boolean completed = p.getBoolean(KEY_PROFILE_COMPLETED, p.getBoolean(PREF_GUEST_COMPLETED, false));
            profile.setProfileCompleted(completed);

            // Elo Rating with bounds & type safety
            long rating = DEFAULT_RATING;
            try {
                rating = p.getLong(KEY_PLAYER_RATING, p.getLong(PREF_GUEST_RATING, DEFAULT_RATING));
            } catch (ClassCastException cce) {
                try {
                    rating = p.getInt(KEY_PLAYER_RATING, (int) DEFAULT_RATING);
                } catch (Exception ignored) {}
            }
            profile.setRating(rating);

            // Match stats
            profile.setTotalWins(Math.max(0, p.getInt(KEY_STAT_WINS, p.getInt(PREF_GUEST_WINS, 0))));
            profile.setTotalLosses(Math.max(0, p.getInt(KEY_STAT_LOSSES, p.getInt(PREF_GUEST_LOSSES, 0))));
            profile.setTotalDraws(Math.max(0, p.getInt(KEY_STAT_DRAWS, p.getInt(PREF_GUEST_DRAWS, 0))));

            // Settings
            profile.setSoundEnabled(p.getBoolean(MainActivity.KEY_SOUND, true));
            profile.setHapticEnabled(p.getBoolean(MainActivity.KEY_HAPTIC, true));
            profile.setBoardThemeIndex(Math.max(0, Math.min(ChessBoardView.THEMES.length - 1, p.getInt("board_theme", 0))));
            profile.setPieceThemeIndex(Math.max(0, Math.min(PieceThemeManager.THEME_COUNT - 1, p.getInt("pieces_theme", 0))));
            profile.setAnimationsEnabled(p.getBoolean("animations_enabled", true));
            profile.setHighlightLastMove(p.getBoolean(MainActivity.KEY_HIGHLIGHT_LAST_MOVE, true));
            profile.setShowLegalMoveDots(p.getBoolean(MainActivity.KEY_SHOW_LEGAL_MOVE_DOTS, true));
            profile.setShowCoordinates(p.getBoolean(MainActivity.KEY_SHOW_COORDINATES, true));
            profile.setCheckIndicator(p.getBoolean(MainActivity.KEY_CHECK_INDICATOR, true));
            profile.setAlwaysPromoteToQueen(p.getBoolean(MainActivity.KEY_ALWAYS_PROMOTE_QUEEN, false));

            // Puzzle progress
            profile.setUnlockedPuzzleLevel(PuzzleManager.getUnlockedLevel(context));
            profile.setCompletedPuzzleCount(PuzzleManager.getCompletedCount(context));
        } catch (Exception ignored) {
            // Graceful fallback to safe defaults on any unexpected prefs corruption
        }

        return profile;
    }

    /**
     * Persists the player profile to local SharedPreferences.
     */
    public void save(Context context) {
        if (context == null) return;
        SharedPreferences p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        p.edit()
                .putString(KEY_PLAYER_NAME, displayName)
                .putString(PREF_GUEST_NAME, displayName)
                .putString(KEY_PLAYER_AVATAR, avatarId)
                .putString(PREF_GUEST_AVATAR, avatarId)
                .putString(KEY_PLAYER_COUNTRY, country)
                .putString(PREF_GUEST_COUNTRY, country)
                .putString(KEY_PLAYER_LEVEL, chessLevel)
                .putString(PREF_GUEST_LEVEL, chessLevel)
                .putBoolean(KEY_PROFILE_COMPLETED, profileCompleted)
                .putBoolean(PREF_GUEST_COMPLETED, profileCompleted)
                .putLong(KEY_PLAYER_RATING, rating)
                .putLong(PREF_GUEST_RATING, rating)
                .putInt(KEY_STAT_WINS, totalWins)
                .putInt(PREF_GUEST_WINS, totalWins)
                .putInt(KEY_STAT_LOSSES, totalLosses)
                .putInt(PREF_GUEST_LOSSES, totalLosses)
                .putInt(KEY_STAT_DRAWS, totalDraws)
                .putInt(PREF_GUEST_DRAWS, totalDraws)
                .putInt(KEY_STAT_PLAYED, totalWins + totalLosses + totalDraws)
                .apply();
    }

    /**
     * Records a match outcome against the AI and immediately commits the updated rating and stats to SharedPreferences.
     * @return the calculated rating delta
     */
    public synchronized int recordMatchResult(Context context, boolean isWin, boolean isDraw, int opponentElo) {
        int delta = calculateEloDelta(this.rating, opponentElo, isWin, isDraw);
        if (isWin) {
            this.totalWins++;
        } else if (isDraw) {
            this.totalDraws++;
        } else {
            this.totalLosses++;
        }
        this.rating = Math.max(MIN_RATING, Math.min(MAX_RATING, this.rating + delta));
        save(context);
        return delta;
    }

    // Getters and Setters
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) {
        String name = (displayName != null && !displayName.trim().isEmpty()) ? displayName.trim() : "Player";
        this.displayName = (name.length() > 50) ? name.substring(0, 50) : name;
    }

    public String getAvatarId() {
        return (avatarId != null && !avatarId.isEmpty()) ? avatarId : AvatarManager.DEFAULT_AVATAR;
    }
    public void setAvatarId(String avatarId) {
        this.avatarId = AvatarManager.sanitizeAvatarId(avatarId);
    }

    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = (country != null) ? country : ""; }

    public String getChessLevel() { return chessLevel; }
    public void setChessLevel(String chessLevel) { this.chessLevel = (chessLevel != null) ? chessLevel : ""; }

    public boolean isProfileCompleted() { return profileCompleted; }
    public void setProfileCompleted(boolean profileCompleted) { this.profileCompleted = profileCompleted; }

    public long getRating() { return rating; }
    public void setRating(long rating) {
        this.rating = Math.max(MIN_RATING, Math.min(MAX_RATING, rating));
    }

    // Backward-compatible alias for current season score
    public long getCurrentSeasonScore() { return getRating(); }
    public void setCurrentSeasonScore(long score) { setRating(score); }

    public int getTotalWins() { return totalWins; }
    public void setTotalWins(int totalWins) { this.totalWins = totalWins; }

    public int getTotalLosses() { return totalLosses; }
    public void setTotalLosses(int totalLosses) { this.totalLosses = totalLosses; }

    public int getTotalDraws() { return totalDraws; }
    public void setTotalDraws(int totalDraws) { this.totalDraws = totalDraws; }

    public int getUnlockedPuzzleLevel() { return Math.max(1, Math.min(100, unlockedPuzzleLevel)); }
    public void setUnlockedPuzzleLevel(int unlockedPuzzleLevel) {
        this.unlockedPuzzleLevel = Math.max(1, Math.min(100, unlockedPuzzleLevel));
    }

    public int getCompletedPuzzleCount() { return Math.max(0, Math.min(100, completedPuzzleCount)); }
    public void setCompletedPuzzleCount(int completedPuzzleCount) {
        this.completedPuzzleCount = Math.max(0, Math.min(100, completedPuzzleCount));
    }

    public List<Integer> getSolvedPuzzles() {
        if (solvedPuzzles == null) solvedPuzzles = new ArrayList<>();
        return solvedPuzzles;
    }
    public void setSolvedPuzzles(List<Integer> solvedPuzzles) {
        if (solvedPuzzles != null) {
            this.solvedPuzzles = new ArrayList<>(solvedPuzzles);
            Collections.sort(this.solvedPuzzles);
        } else {
            this.solvedPuzzles = new ArrayList<>();
        }
    }

    public boolean isSoundEnabled() { return soundEnabled; }
    public void setSoundEnabled(boolean soundEnabled) { this.soundEnabled = soundEnabled; }

    public boolean isHapticEnabled() { return hapticEnabled; }
    public void setHapticEnabled(boolean hapticEnabled) { this.hapticEnabled = hapticEnabled; }

    public int getBoardThemeIndex() { return boardThemeIndex; }
    public void setBoardThemeIndex(int boardThemeIndex) { this.boardThemeIndex = boardThemeIndex; }

    public int getPieceThemeIndex() { return pieceThemeIndex; }
    public void setPieceThemeIndex(int pieceThemeIndex) { this.pieceThemeIndex = pieceThemeIndex; }

    public boolean isAnimationsEnabled() { return animationsEnabled; }
    public void setAnimationsEnabled(boolean animationsEnabled) { this.animationsEnabled = animationsEnabled; }

    public boolean isHighlightLastMove() { return highlightLastMove; }
    public void setHighlightLastMove(boolean highlightLastMove) { this.highlightLastMove = highlightLastMove; }

    public boolean isShowLegalMoveDots() { return showLegalMoveDots; }
    public void setShowLegalMoveDots(boolean showLegalMoveDots) { this.showLegalMoveDots = showLegalMoveDots; }

    public boolean isShowCoordinates() { return showCoordinates; }
    public void setShowCoordinates(boolean showCoordinates) { this.showCoordinates = showCoordinates; }

    public boolean isCheckIndicator() { return checkIndicator; }
    public void setCheckIndicator(boolean checkIndicator) { this.checkIndicator = checkIndicator; }

    public boolean isAlwaysPromoteToQueen() { return alwaysPromoteToQueen; }
    public void setAlwaysPromoteToQueen(boolean alwaysPromoteToQueen) { this.alwaysPromoteToQueen = alwaysPromoteToQueen; }
}
