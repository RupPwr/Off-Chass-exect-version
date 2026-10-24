package com.ruplebs.chass.io;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.Source;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Handles Top 100 Leaderboard data with:
 * - Lazy Refresh System: Strictly obeys the 5:00 AM IST daily cutoff mark.
 * - Local Caching: Eliminates redundant reads, 100% compliant with free Spark plan.
 * - Offline Fallback: Seamlessly shows cached ranking when network is unavailable.
 * - Post-Game Score Sync: Updates player rating and season score on match completion.
 */
public class LeaderboardRepository {

    private static final String TAG = "LeaderboardRepo";
    private static final String PREF_NAME = "off_chass_leaderboard_cache";
    private static final String KEY_LAST_FETCH = "last_fetch_timestamp";
    private static final String KEY_CACHED_LIST = "cached_leaderboard_json";

    private static LeaderboardRepository sInstance;

    private final FirebaseFirestore mDb;
    private final SharedPreferences mPrefs;

    public interface LeaderboardCallback {
        void onSuccess(List<PlayerProfile> players, boolean isFromCache);
        void onError(String errorMessage);
    }

    public interface ScoreSyncCallback {
        void onScoreUpdated(long newScore, int delta);
        void onError(String errorMessage);
    }

    private LeaderboardRepository(Context context) {
        mDb = FirebaseFirestore.getInstance();
        mPrefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static synchronized LeaderboardRepository getInstance(Context context) {
        if (sInstance == null) {
            sInstance = new LeaderboardRepository(context);
        }
        return sInstance;
    }

    /**
     * Retrieves the Global Top 100 players for the current season.
     * Utilizes the 5:00 AM IST Lazy Refresh logic to avoid redundant Firestore reads.
     */
    public void getTop100Leaderboard(boolean forceRefresh, LeaderboardCallback callback) {
        long lastFetch = mPrefs.getLong(KEY_LAST_FETCH, 0L);
        boolean cacheValid = SeasonManager.isCacheValid(lastFetch);

        if (!forceRefresh && cacheValid) {
            List<PlayerProfile> cachedList = loadFromLocalCache();
            if (cachedList != null && !cachedList.isEmpty()) {
                Log.d(TAG, "Serving Top 100 from local cache (0 network reads, cutoff valid).");
                if (callback != null) callback.onSuccess(cachedList, true);
                return;
            }
        }

        // Cache is stale or forced refresh requested: Query Firestore
        String seasonId = SeasonManager.getCurrentSeasonId();
        Log.d(TAG, "Fetching Top 100 from Firestore for season: " + seasonId);

        mDb.collection("players")
                .whereEqualTo("currentSeasonId", seasonId)
                .orderBy("currentSeasonScore", Query.Direction.DESCENDING)
                .limit(100)
                .get(Source.DEFAULT)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful() && task.getResult() != null) {
                        List<PlayerProfile> list = new ArrayList<>();
                        java.util.Set<String> seenUids = new java.util.HashSet<>();
                        java.util.Set<String> seenPlayerUids = new java.util.HashSet<>();

                        for (DocumentSnapshot doc : task.getResult().getDocuments()) {
                            if (doc.exists() && doc.getData() != null) {
                                PlayerProfile profile = PlayerProfile.fromMap(doc.getId(), doc.getData());
                                // STRICT LEADERBOARD RULE: Only verified Google Accounts with a valid permanent 10-digit UID
                                if (profile.isGoogleAccount() && profile.getPlayerUid() != null && profile.getPlayerUid().length() == 10) {
                                    if (seenUids.add(profile.getUid()) && seenPlayerUids.add(profile.getPlayerUid())) {
                                        list.add(profile);
                                    }
                                }
                            }
                        }

                        // Save to local cache
                        saveToLocalCache(list);
                        mPrefs.edit().putLong(KEY_LAST_FETCH, System.currentTimeMillis()).apply();

                        if (callback != null) callback.onSuccess(list, false);
                    } else {
                        // If composite index is pending/building or missing, fallback to single-field query + in-memory sort
                        Log.w(TAG, "Composite query failed. Attempting single-field query fallback...");
                        mDb.collection("players")
                                .whereEqualTo("currentSeasonId", seasonId)
                                .limit(100)
                                .get(Source.DEFAULT)
                                .addOnCompleteListener(fallbackTask -> {
                                    if (fallbackTask.isSuccessful() && fallbackTask.getResult() != null) {
                                        List<PlayerProfile> list = new ArrayList<>();
                                        java.util.Set<String> seenUids = new java.util.HashSet<>();
                                        java.util.Set<String> seenPlayerUids = new java.util.HashSet<>();

                                        for (DocumentSnapshot doc : fallbackTask.getResult().getDocuments()) {
                                            if (doc.exists() && doc.getData() != null) {
                                                PlayerProfile profile = PlayerProfile.fromMap(doc.getId(), doc.getData());
                                                // STRICT LEADERBOARD RULE: Only verified Google Accounts with a valid permanent 10-digit UID
                                                if (profile.isGoogleAccount() && profile.getPlayerUid() != null && profile.getPlayerUid().length() == 10) {
                                                    if (seenUids.add(profile.getUid()) && seenPlayerUids.add(profile.getPlayerUid())) {
                                                        list.add(profile);
                                                    }
                                                }
                                            }
                                        }

                                        // In-memory sort by currentSeasonScore descending
                                        Collections.sort(list, (p1, p2) -> Long.compare(p2.getCurrentSeasonScore(), p1.getCurrentSeasonScore()));

                                        saveToLocalCache(list);
                                        mPrefs.edit().putLong(KEY_LAST_FETCH, System.currentTimeMillis()).apply();

                                        if (callback != null) callback.onSuccess(list, false);
                                    } else {
                                        // Network error: Fallback to local cache if present
                                        Exception e = fallbackTask.getException() != null ? fallbackTask.getException() : task.getException();
                                        String err = (e != null) ? e.getMessage() : "Failed to load leaderboard";
                                        Log.w(TAG, "Fallback query failed: " + err + ". Checking offline cache.");

                                        List<PlayerProfile> fallback = loadFromLocalCache();
                                        if (fallback != null && !fallback.isEmpty()) {
                                            if (callback != null) callback.onSuccess(fallback, true);
                                        } else {
                                            if (callback != null) callback.onError(err);
                                        }
                                    }
                                });
                    }
                });
    }

    /**
     * Records game result against computer or pass-and-play, updating player stats and score.
     */
    /**
     * Records game result against computer or pass-and-play, updating player stats and score.
     * Synchronized to prevent concurrent match-result calls from corrupting in-memory profile state.
     */
    public synchronized void recordMatchResult(boolean isWin, boolean isDraw, int aiElo, ScoreSyncCallback callback) {
        PlayerProfile profile = AuthManager.getInstance().getCurrentProfile();
        FirebaseUser user = AuthManager.getInstance().getCurrentUser();

        if (profile == null || user == null) {
            if (callback != null) callback.onError("No active player profile");
            return;
        }

        // Calculate score delta based on PC difficulty Elo and outcome
        int delta = calculateMatchPointsDelta(isWin, isDraw, aiElo);
        if (isWin) {
            profile.setTotalWins(profile.getTotalWins() + 1);
        } else if (isDraw) {
            profile.setTotalDraws(profile.getTotalDraws() + 1);
        } else {
            profile.setTotalLosses(profile.getTotalLosses() + 1);
        }

        long newScore = Math.max(100L, Math.min(9999L, profile.getCurrentSeasonScore() + delta));
        profile.setCurrentSeasonScore(newScore);
        profile.setUpdatedAt(System.currentTimeMillis());

        final long finalScore = newScore;
        final int finalDelta = delta;

        // GUEST MODE: Gameplay, win/loss stats and local rating continue normally,
        // but guest accounts must NEVER create an entry in the Leaderboard or Firestore.
        if (!profile.isGoogleAccount()) {
            if (callback != null) callback.onScoreUpdated(finalScore, finalDelta);
            return;
        }

        // Keep local leaderboard cache immediately synchronized with current player's profile rating
        updatePlayerInLocalCache(profile);

        // Update Firestore for verified Google account
        mDb.collection("players").document(profile.getUid())
                .set(profile.toMap(), SetOptions.merge())
                .addOnSuccessListener(aVoid -> {
                    if (callback != null) callback.onScoreUpdated(finalScore, finalDelta);
                })
                .addOnFailureListener(e -> {
                    Log.w(TAG, "Failed to sync score to Firestore: " + e.getMessage());
                    // Report failure so UI can show appropriate feedback
                    if (callback != null) callback.onError("Score save failed: " + e.getMessage());
                });
    }

    /**
     * Calculates the exact rating points delta based on PC difficulty Elo.
     * Maps all 21 difficulty tiers (100-2100) to the exact points table specified:
     * - Win: +5 (at 100 Elo) to +45 (at 2100 Elo)
     * - Loss: -7 (at 100 Elo) to -50 (at 2100 Elo)
     * - Draw: 0 pts for 100-200 Elo (at/below base 250 rating), scaling +1 to +20 pts for 300-2100 Elo.
     */
    public static int calculateMatchPointsDelta(boolean isWin, boolean isDraw, int aiElo) {
        int elo = Math.max(100, Math.min(2100, Math.round(aiElo / 100f) * 100));
        if (isWin) {
            switch (elo) {
                case 100: return 5;
                case 200: return 7;
                case 300: return 9;
                case 400: return 11;
                case 500: return 13;
                case 600: return 15;
                case 700: return 17;
                case 800: return 19;
                case 900: return 21;
                case 1000: return 23;
                case 1100: return 25;
                case 1200: return 27;
                case 1300: return 29;
                case 1400: return 31;
                case 1500: return 33;
                case 1600: return 35;
                case 1700: return 37;
                case 1800: return 39;
                case 1900: return 41;
                case 2000: return 43;
                case 2100: return 45;
                default: return 5 + 2 * ((elo - 100) / 100);
            }
        } else if (isDraw) {
            switch (elo) {
                case 100: return 0;
                case 200: return 0;
                case 300: return 1;
                case 400: return 2;
                case 500: return 3;
                case 600: return 4;
                case 700: return 5;
                case 800: return 6;
                case 900: return 7;
                case 1000: return 8;
                case 1100: return 9;
                case 1200: return 10;
                case 1300: return 11;
                case 1400: return 12;
                case 1500: return 13;
                case 1600: return 14;
                case 1700: return 15;
                case 1800: return 16;
                case 1900: return 17;
                case 2000: return 18;
                case 2100: return 20;
                default: return Math.max(0, (elo - 200) / 100);
            }
        } else {
            switch (elo) {
                case 100: return -7;
                case 200: return -10;
                case 300: return -13;
                case 400: return -15;
                case 500: return -17;
                case 600: return -19;
                case 700: return -21;
                case 800: return -23;
                case 900: return -25;
                case 1000: return -27;
                case 1100: return -29;
                case 1200: return -31;
                case 1300: return -33;
                case 1400: return -35;
                case 1500: return -37;
                case 1600: return -39;
                case 1700: return -41;
                case 1800: return -43;
                case 1900: return -45;
                case 2000: return -47;
                case 2100: return -50;
                default: return -25;
            }
        }
    }

    private synchronized void updatePlayerInLocalCache(PlayerProfile activeProfile) {
        if (activeProfile == null || activeProfile.getUid().isEmpty() || !activeProfile.isGoogleAccount()
                || activeProfile.getPlayerUid() == null || activeProfile.getPlayerUid().length() != 10) return;

        List<PlayerProfile> cached = loadFromLocalCache();
        if (cached == null) {
            cached = new ArrayList<>();
        }

        boolean found = false;
        for (int i = 0; i < cached.size(); i++) {
            PlayerProfile item = cached.get(i);
            if (activeProfile.getUid().equals(item.getUid())
                    || activeProfile.getPlayerUid().equals(item.getPlayerUid())) {
                cached.set(i, activeProfile);
                found = true;
                break;
            }
        }
        if (!found && cached.size() < 100) {
            cached.add(activeProfile);
        }

        Collections.sort(cached, (p1, p2) -> Long.compare(p2.getCurrentSeasonScore(), p1.getCurrentSeasonScore()));
        saveToLocalCache(cached);
    }

    private void saveToLocalCache(List<PlayerProfile> list) {
        try {
            JSONArray array = new JSONArray();
            java.util.Set<String> seenUids = new java.util.HashSet<>();
            java.util.Set<String> seenPlayerUids = new java.util.HashSet<>();

            for (PlayerProfile p : list) {
                // Strictly exclude guests and invalid accounts from leaderboard cache
                if (p == null || !p.isGoogleAccount() || p.getPlayerUid() == null || p.getPlayerUid().length() != 10) {
                    continue;
                }
                if (!seenUids.add(p.getUid()) || !seenPlayerUids.add(p.getPlayerUid())) {
                    continue; // Skip duplicate entries
                }

                JSONObject obj = new JSONObject();
                obj.put("uid", p.getUid());
                obj.put("playerUid", p.getPlayerUid());
                obj.put("displayName", p.getDisplayName());
                obj.put("accountType", p.getAccountType());
                obj.put("currentSeasonId", p.getCurrentSeasonId());
                obj.put("currentSeasonScore", p.getCurrentSeasonScore());
                obj.put("totalWins", p.getTotalWins());
                obj.put("totalLosses", p.getTotalLosses());
                obj.put("totalDraws", p.getTotalDraws());
                array.put(obj);
            }
            mPrefs.edit().putString(KEY_CACHED_LIST, array.toString()).apply();
        } catch (Exception e) {
            Log.w(TAG, "Error saving local leaderboard cache: " + e.getMessage());
        }
    }

    public List<PlayerProfile> loadFromLocalCache() {
        String json = mPrefs.getString(KEY_CACHED_LIST, null);
        if (json == null || json.isEmpty()) return null;

        try {
            JSONArray array = new JSONArray(json);
            List<PlayerProfile> list = new ArrayList<>();
            java.util.Set<String> seenUids = new java.util.HashSet<>();
            java.util.Set<String> seenPlayerUids = new java.util.HashSet<>();

            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                PlayerProfile p = new PlayerProfile();
                p.setUid(obj.optString("uid", ""));
                p.setPlayerUid(obj.optString("playerUid", ""));
                p.setDisplayName(obj.optString("displayName", "Player"));
                p.setAccountType(obj.optString("accountType", PlayerProfile.ACCOUNT_TYPE_GOOGLE));
                p.setCurrentSeasonId(obj.optString("currentSeasonId", SeasonManager.getCurrentSeasonId()));
                p.setCurrentSeasonScore(obj.optLong("currentSeasonScore", PlayerProfile.DEFAULT_RATING));
                p.setTotalWins(obj.optInt("totalWins", 0));
                p.setTotalLosses(obj.optInt("totalLosses", 0));
                p.setTotalDraws(obj.optInt("totalDraws", 0));

                // STRICT: Only verified Google Accounts with valid 10-digit UID & prevent duplicates
                if (p.isGoogleAccount() && p.getPlayerUid() != null && p.getPlayerUid().length() == 10) {
                    if (seenUids.add(p.getUid()) && seenPlayerUids.add(p.getPlayerUid())) {
                        list.add(p);
                    }
                }
            }
            return list;
        } catch (Exception e) {
            Log.w(TAG, "Error parsing local leaderboard cache: " + e.getMessage());
            return null;
        }
    }
}
