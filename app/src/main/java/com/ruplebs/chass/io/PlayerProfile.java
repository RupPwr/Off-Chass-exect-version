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

    private String uid;
    private String displayName;
    private String accountType; // "guest" or "google"
    private long createdAt;
    private long updatedAt;
    private String currentSeasonId;
    private long currentSeasonScore;
    private int totalWins;
    private int totalLosses;
    private int totalDraws;

    public PlayerProfile() {
        this.uid = "";
        this.displayName = "Guest";
        this.accountType = ACCOUNT_TYPE_GUEST;
        this.createdAt = System.currentTimeMillis();
        this.updatedAt = System.currentTimeMillis();
        this.currentSeasonId = SeasonManager.getCurrentSeasonId();
        this.currentSeasonScore = 1200L;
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
        this.createdAt = System.currentTimeMillis();
        this.updatedAt = System.currentTimeMillis();
        this.currentSeasonId = SeasonManager.getCurrentSeasonId();
        this.currentSeasonScore = 1200L;
        this.totalWins = 0;
        this.totalLosses = 0;
        this.totalDraws = 0;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("uid", uid);
        map.put("displayName", displayName);
        map.put("accountType", accountType);
        map.put("createdAt", createdAt);
        map.put("updatedAt", updatedAt);
        map.put("currentSeasonId", currentSeasonId);
        map.put("currentSeasonScore", currentSeasonScore);
        map.put("totalWins", totalWins);
        map.put("totalLosses", totalLosses);
        map.put("totalDraws", totalDraws);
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

        Object seasonObj = map.get("currentSeasonId");
        profile.currentSeasonId = (seasonObj != null) ? String.valueOf(seasonObj) : SeasonManager.getCurrentSeasonId();

        profile.currentSeasonScore = getLongValue(map.get("currentSeasonScore"), 1200L);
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

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }

    public String getCurrentSeasonId() { return currentSeasonId; }
    public void setCurrentSeasonId(String currentSeasonId) { this.currentSeasonId = currentSeasonId; }

    public long getCurrentSeasonScore() { return currentSeasonScore; }
    public void setCurrentSeasonScore(long currentSeasonScore) { this.currentSeasonScore = currentSeasonScore; }

    public int getTotalWins() { return totalWins; }
    public void setTotalWins(int totalWins) { this.totalWins = totalWins; }

    public int getTotalLosses() { return totalLosses; }
    public void setTotalLosses(int totalLosses) { this.totalLosses = totalLosses; }

    public int getTotalDraws() { return totalDraws; }
    public void setTotalDraws(int totalDraws) { this.totalDraws = totalDraws; }
}
