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
                        for (DocumentSnapshot doc : task.getResult().getDocuments()) {
                            if (doc.exists() && doc.getData() != null) {
                                PlayerProfile profile = PlayerProfile.fromMap(doc.getId(), doc.getData());
                                list.add(profile);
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
                                        for (DocumentSnapshot doc : fallbackTask.getResult().getDocuments()) {
                                            if (doc.exists() && doc.getData() != null) {
                                                PlayerProfile profile = PlayerProfile.fromMap(doc.getId(), doc.getData());
                                                list.add(profile);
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

        // Calculate score delta
        int delta;
        if (isWin) {
            delta = 25; // Base win bonus
            if (aiElo >= 1600) delta += 10;
            else if (aiElo <= 800) delta = 15;
            profile.setTotalWins(profile.getTotalWins() + 1);
        } else if (isDraw) {
            delta = 5;
            profile.setTotalDraws(profile.getTotalDraws() + 1);
        } else {
            delta = -15; // Loss deduction
            profile.setTotalLosses(profile.getTotalLosses() + 1);
        }

        long newScore = Math.max(100L, Math.min(9999L, profile.getCurrentSeasonScore() + delta));
        profile.setCurrentSeasonScore(newScore);
        profile.setUpdatedAt(System.currentTimeMillis());

        final long finalScore = newScore;
        final int finalDelta = delta;

        // Update Firestore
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

    private void saveToLocalCache(List<PlayerProfile> list) {
        try {
            JSONArray array = new JSONArray();
            for (PlayerProfile p : list) {
                JSONObject obj = new JSONObject();
                obj.put("uid", p.getUid());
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
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                PlayerProfile p = new PlayerProfile();
                p.setUid(obj.optString("uid", ""));
                p.setDisplayName(obj.optString("displayName", "Guest"));
                p.setAccountType(obj.optString("accountType", PlayerProfile.ACCOUNT_TYPE_GUEST));
                p.setCurrentSeasonId(obj.optString("currentSeasonId", SeasonManager.getCurrentSeasonId()));
                p.setCurrentSeasonScore(obj.optLong("currentSeasonScore", 1200L));
                p.setTotalWins(obj.optInt("totalWins", 0));
                p.setTotalLosses(obj.optInt("totalLosses", 0));
                p.setTotalDraws(obj.optInt("totalDraws", 0));
                list.add(p);
            }
            return list;
        } catch (Exception e) {
            Log.w(TAG, "Error parsing local leaderboard cache: " + e.getMessage());
            return null;
        }
    }
}
