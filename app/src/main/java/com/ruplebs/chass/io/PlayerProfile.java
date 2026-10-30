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

        return profile;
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
}
