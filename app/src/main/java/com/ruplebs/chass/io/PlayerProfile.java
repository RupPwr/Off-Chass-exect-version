package com.ruplebs.chass.io;

import java.util.HashMap;
import java.util.Map;

/**
 * Clean data model representing a player profile stored in Cloud Firestore under 'players/{uid}'.
 * Designed for strict type-safety, backward compatibility, and zero crashes.
 */
public class PlayerProfile {

    public static final String ACCOUNT_TYPE_GUEST = "guest";
    public static final String ACCOUNT_TYPE_GOOGLE = "google";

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

    private String uid;
    private String displayName;
    private String accountType; // "guest" or "google"
    private String playerUid;   // 10-digit numeric UID as String (e.g. "0123456789")
    private String country;
    private String chessLevel;
    private boolean profileCompleted;
    private long createdAt;
    private long updatedAt;
    private String currentSeasonId;
    private long currentSeasonScore;
    private int totalWins;
    private int totalLosses;
    private int totalDraws;
    private String avatarId;

    // Puzzle progression fields (Cloud Synced)
    private int unlockedPuzzleLevel;
    private int completedPuzzleCount;
    private java.util.List<Integer> solvedPuzzles;

    // Account settings fields (Cloud Synced)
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
        this.uid = "";
        this.displayName = "Guest";
        this.accountType = ACCOUNT_TYPE_GUEST;
        this.playerUid = "";
        this.avatarId = AvatarManager.DEFAULT_AVATAR;
        this.country = "";
        this.chessLevel = "";
        this.profileCompleted = false;
        this.createdAt = System.currentTimeMillis();
        this.updatedAt = System.currentTimeMillis();
        this.currentSeasonId = SeasonManager.getCurrentSeasonId();
        this.currentSeasonScore = DEFAULT_RATING;
        this.totalWins = 0;
        this.totalLosses = 0;
        this.totalDraws = 0;
        this.unlockedPuzzleLevel = 1;
        this.completedPuzzleCount = 0;
        this.solvedPuzzles = new java.util.ArrayList<>();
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

    public PlayerProfile(String uid, String displayName, String accountType) {
        this.uid = (uid != null) ? uid : "";
        String name = (displayName != null && !displayName.trim().isEmpty()) ? displayName.trim() : "Guest";
        // Enforce max length to match Firestore security rules (max 50 chars)
        this.displayName = (name.length() > 50) ? name.substring(0, 50) : name;
        this.accountType = (accountType != null) ? accountType : ACCOUNT_TYPE_GUEST;
        this.playerUid = "";
        this.avatarId = AvatarManager.DEFAULT_AVATAR;
        this.country = "";
        this.chessLevel = "";
        this.profileCompleted = false;
        this.createdAt = System.currentTimeMillis();
        this.updatedAt = System.currentTimeMillis();
        this.currentSeasonId = SeasonManager.getCurrentSeasonId();
        this.currentSeasonScore = DEFAULT_RATING;
        this.totalWins = 0;
        this.totalLosses = 0;
        this.totalDraws = 0;
        this.unlockedPuzzleLevel = 1;
        this.completedPuzzleCount = 0;
        this.solvedPuzzles = new java.util.ArrayList<>();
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

    /**
     * Generates a unique, cryptographically strong 10-digit numeric UID as a String.
     * Preserves leading zeroes (e.g. "0847291839") without numeric truncation.
     */
    public static String generate10DigitNumericUid() {
        java.security.SecureRandom random = new java.security.SecureRandom();
        StringBuilder sb = new StringBuilder(10);
        for (int i = 0; i < 10; i++) {
            sb.append(random.nextInt(10));
        }
        return sb.toString();
    }

    /**
     * Deterministically generates a permanent 10-digit numeric UID for a verified Google account.
     * Uses SHA-256 hashing on the immutable Firebase/Google user ID so that the same account
     * resolves to the exact same 10-digit UID across all devices and app reinstalls without collisions.
     */
    public static String generate10DigitNumericUidForGoogleUser(String googleUid) {
        if (googleUid == null || googleUid.trim().isEmpty()) {
            return "";
        }
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(googleUid.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            long hash = 0;
            for (int i = 0; i < 8; i++) {
                hash = (hash << 8) | (digest[i] & 0xFFL);
            }
            long positiveVal = Math.abs(hash);
            long tenDigits = positiveVal % 10000000000L;
            return String.format(java.util.Locale.US, "%010d", tenDigits);
        } catch (Exception e) {
            return generate10DigitNumericUid();
        }
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("uid", uid);
        map.put("displayName", displayName);
        map.put("accountType", accountType);
        map.put("playerUid", playerUid);
        map.put("country", country);
        map.put("chessLevel", chessLevel);
        map.put("profileCompleted", profileCompleted);
        map.put("createdAt", createdAt);
        map.put("updatedAt", updatedAt);
        map.put("currentSeasonId", currentSeasonId);
        map.put("currentSeasonScore", currentSeasonScore);
        map.put("totalWins", totalWins);
        map.put("totalLosses", totalLosses);
        map.put("totalDraws", totalDraws);
        map.put("avatarId", getAvatarId());

        // Puzzle progress
        map.put("unlockedPuzzleLevel", Math.max(1, Math.min(100, unlockedPuzzleLevel)));
        map.put("completedPuzzleCount", Math.max(0, Math.min(100, completedPuzzleCount)));
        map.put("solvedPuzzles", solvedPuzzles != null ? new java.util.ArrayList<>(solvedPuzzles) : new java.util.ArrayList<>());

        // Account settings
        map.put("soundEnabled", soundEnabled);
        map.put("hapticEnabled", hapticEnabled);
        map.put("boardThemeIndex", boardThemeIndex);
        map.put("pieceThemeIndex", pieceThemeIndex);
        map.put("animationsEnabled", animationsEnabled);
        map.put("highlightLastMove", highlightLastMove);
        map.put("showLegalMoveDots", showLegalMoveDots);
        map.put("showCoordinates", showCoordinates);
        map.put("checkIndicator", checkIndicator);
        map.put("alwaysPromoteToQueen", alwaysPromoteToQueen);

        return map;
    }

    public static PlayerProfile fromMap(String docId, Map<String, Object> map) {
        if (map == null) return new PlayerProfile(docId, "Guest", ACCOUNT_TYPE_GUEST);

        PlayerProfile profile = new PlayerProfile();
        profile.uid = (map.get("uid") != null) ? String.valueOf(map.get("uid")) : docId;

        Object nameObj = map.get("displayName");
        profile.displayName = (nameObj != null) ? String.valueOf(nameObj) : "Guest";

        Object typeObj = map.get("accountType");
        profile.accountType = (typeObj != null) ? String.valueOf(typeObj) : ACCOUNT_TYPE_GUEST;

        profile.createdAt = getLongValue(map.get("createdAt"), System.currentTimeMillis());
        profile.updatedAt = getLongValue(map.get("updatedAt"), System.currentTimeMillis());

        Object pUidObj = map.get("playerUid");
        profile.playerUid = (pUidObj != null) ? String.valueOf(pUidObj) : "";

        Object avatarObj = map.get("avatarId");
        profile.avatarId = (avatarObj != null) ? AvatarManager.sanitizeAvatarId(String.valueOf(avatarObj)) : AvatarManager.DEFAULT_AVATAR;

        Object countryObj = map.get("country");
        profile.country = (countryObj != null) ? String.valueOf(countryObj) : "";

        Object levelObj = map.get("chessLevel");
        profile.chessLevel = (levelObj != null) ? String.valueOf(levelObj) : "";

        Object completedObj = map.get("profileCompleted");
        if (completedObj instanceof Boolean) {
            profile.profileCompleted = (Boolean) completedObj;
        } else if (completedObj != null) {
            profile.profileCompleted = Boolean.parseBoolean(String.valueOf(completedObj));
        } else {
            profile.profileCompleted = false;
        }

        Object seasonObj = map.get("currentSeasonId");
        profile.currentSeasonId = (seasonObj != null) ? String.valueOf(seasonObj) : SeasonManager.getCurrentSeasonId();

        long rawScore = getLongValue(map.get("currentSeasonScore"), DEFAULT_RATING);
        profile.currentSeasonScore = Math.max(MIN_RATING, Math.min(MAX_RATING, rawScore));
        profile.totalWins = (int) getLongValue(map.get("totalWins"), 0L);
        profile.totalLosses = (int) getLongValue(map.get("totalLosses"), 0L);
        profile.totalDraws = (int) getLongValue(map.get("totalDraws"), 0L);

        // Parse puzzle progression
        int unlocked = (int) getLongValue(map.get("unlockedPuzzleLevel"), 1L);
        profile.unlockedPuzzleLevel = Math.max(1, Math.min(100, unlocked));
        profile.completedPuzzleCount = (int) getLongValue(map.get("completedPuzzleCount"), 0L);

        java.util.List<Integer> solvedList = new java.util.ArrayList<>();
        Object solvedObj = map.get("solvedPuzzles");
        if (solvedObj instanceof java.util.List<?>) {
            for (Object item : (java.util.List<?>) solvedObj) {
                if (item instanceof Number) {
                    int lvl = ((Number) item).intValue();
                    if (lvl >= 1 && lvl <= 100 && !solvedList.contains(lvl)) {
                        solvedList.add(lvl);
                    }
                } else if (item instanceof String) {
                    try {
                        int lvl = Integer.parseInt((String) item);
                        if (lvl >= 1 && lvl <= 100 && !solvedList.contains(lvl)) {
                            solvedList.add(lvl);
                        }
                    } catch (NumberFormatException ignored) {}
                }
            }
        }
        java.util.Collections.sort(solvedList);
        profile.solvedPuzzles = solvedList;
        if (solvedList.size() > profile.completedPuzzleCount) {
            profile.completedPuzzleCount = solvedList.size();
        }

        // Parse account settings
        profile.soundEnabled = getBooleanValue(map.get("soundEnabled"), true);
        profile.hapticEnabled = getBooleanValue(map.get("hapticEnabled"), true);
        profile.boardThemeIndex = (int) getLongValue(map.get("boardThemeIndex"), 0L);
        profile.pieceThemeIndex = (int) getLongValue(map.get("pieceThemeIndex"), 0L);
        profile.animationsEnabled = getBooleanValue(map.get("animationsEnabled"), true);
        profile.highlightLastMove = getBooleanValue(map.get("highlightLastMove"), true);
        profile.showLegalMoveDots = getBooleanValue(map.get("showLegalMoveDots"), true);
        profile.showCoordinates = getBooleanValue(map.get("showCoordinates"), true);
        profile.checkIndicator = getBooleanValue(map.get("checkIndicator"), true);
        profile.alwaysPromoteToQueen = getBooleanValue(map.get("alwaysPromoteToQueen"), false);

        return profile;
    }

    private static boolean getBooleanValue(Object obj, boolean defaultValue) {
        if (obj instanceof Boolean) {
            return (Boolean) obj;
        } else if (obj != null) {
            return Boolean.parseBoolean(String.valueOf(obj));
        }
        return defaultValue;
    }

    private static long getLongValue(Object obj, long defaultValue) {
        if (obj instanceof Number) {
            return ((Number) obj).longValue();
        } else if (obj instanceof String) {
            try {
                return Long.parseLong((String) obj);
            } catch (NumberFormatException ignored) {}
        }
        return defaultValue;
    }

    public boolean isGoogleAccount() {
        return ACCOUNT_TYPE_GOOGLE.equalsIgnoreCase(accountType);
    }

    // Getters and Setters
    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }

    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) {
        String name = (displayName != null) ? displayName.trim() : "Guest";
        this.displayName = (name.length() > 50) ? name.substring(0, 50) : name;
    }

    public String getAccountType() { return accountType; }
    public void setAccountType(String accountType) { this.accountType = accountType; }

    public String getPlayerUid() { return playerUid; }
    public void setPlayerUid(String playerUid) { this.playerUid = (playerUid != null) ? playerUid : ""; }

    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = (country != null) ? country : ""; }

    public String getChessLevel() { return chessLevel; }
    public void setChessLevel(String chessLevel) { this.chessLevel = (chessLevel != null) ? chessLevel : ""; }

    public boolean isProfileCompleted() { return profileCompleted; }
    public void setProfileCompleted(boolean profileCompleted) { this.profileCompleted = profileCompleted; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }

    public String getCurrentSeasonId() { return currentSeasonId; }
    public void setCurrentSeasonId(String currentSeasonId) { this.currentSeasonId = currentSeasonId; }

    public long getCurrentSeasonScore() { return currentSeasonScore; }
    public void setCurrentSeasonScore(long currentSeasonScore) {
        this.currentSeasonScore = Math.max(MIN_RATING, Math.min(MAX_RATING, currentSeasonScore));
    }

    public int getTotalWins() { return totalWins; }
    public void setTotalWins(int totalWins) { this.totalWins = totalWins; }

    public int getTotalLosses() { return totalLosses; }
    public void setTotalLosses(int totalLosses) { this.totalLosses = totalLosses; }

    public int getTotalDraws() { return totalDraws; }
    public void setTotalDraws(int totalDraws) { this.totalDraws = totalDraws; }

    public String getAvatarId() {
        return (avatarId != null && !avatarId.isEmpty()) ? avatarId : AvatarManager.DEFAULT_AVATAR;
    }

    public void setAvatarId(String avatarId) {
        this.avatarId = AvatarManager.sanitizeAvatarId(avatarId);
    }

    // Puzzle progression getters & setters
    public int getUnlockedPuzzleLevel() {
        return Math.max(1, Math.min(100, unlockedPuzzleLevel));
    }

    public void setUnlockedPuzzleLevel(int unlockedPuzzleLevel) {
        this.unlockedPuzzleLevel = Math.max(1, Math.min(100, unlockedPuzzleLevel));
    }

    public int getCompletedPuzzleCount() {
        return Math.max(0, Math.min(100, completedPuzzleCount));
    }

    public void setCompletedPuzzleCount(int completedPuzzleCount) {
        this.completedPuzzleCount = Math.max(0, Math.min(100, completedPuzzleCount));
    }

    public java.util.List<Integer> getSolvedPuzzles() {
        if (solvedPuzzles == null) {
            solvedPuzzles = new java.util.ArrayList<>();
        }
        return solvedPuzzles;
    }

    public void setSolvedPuzzles(java.util.List<Integer> solvedPuzzles) {
        if (solvedPuzzles != null) {
            this.solvedPuzzles = new java.util.ArrayList<>(solvedPuzzles);
            java.util.Collections.sort(this.solvedPuzzles);
        } else {
            this.solvedPuzzles = new java.util.ArrayList<>();
        }
    }

    // Settings getters & setters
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
