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
    private final Context mAppContext;

    public static final long MIN_ELO = 0L;
    public static final long MAX_ELO = 2100L;
    public static final long DEFAULT_ELO = 250L;
    public static final int K_FACTOR = 32;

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
        mAppContext = context.getApplicationContext();
        mPrefs = mAppContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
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

        long currentScore = profile.getCurrentSeasonScore();
        // Calculate score delta based on player rating, PC difficulty Elo, and outcome using standard Elo formula
        int delta = calculateEloDelta(currentScore, aiElo, isWin, isDraw);
        if (isWin) {
            profile.setTotalWins(profile.getTotalWins() + 1);
        } else if (isDraw) {
            profile.setTotalDraws(profile.getTotalDraws() + 1);
        } else {
            profile.setTotalLosses(profile.getTotalLosses() + 1);
        }

        long newScore = Math.max(MIN_ELO, Math.min(MAX_ELO, currentScore + delta));
        profile.setCurrentSeasonScore(newScore);
        profile.setUpdatedAt(System.currentTimeMillis());

        final long finalScore = newScore;
        final int finalDelta = delta;

        // Immediately persist to local SharedPreferences for offline and restart safety
        Context ctx = mAppContext;
        if (ctx != null) {
            SharedPreferences p = ctx.getSharedPreferences(AuthManager.PREFS_NAME, Context.MODE_PRIVATE);
            p.edit()
                    .putLong("player_elo_rating_" + user.getUid(), finalScore)
                    .putInt("stat_wins_" + user.getUid(), profile.getTotalWins())
                    .putInt("stat_losses_" + user.getUid(), profile.getTotalLosses())
                    .putInt("stat_draws_" + user.getUid(), profile.getTotalDraws())
                    .apply();
            if (!profile.isGoogleAccount()) {
                AuthManager.getInstance().backupGuestProfile(ctx, profile);
            }
        }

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
                    // Report success with local score so UI and stats update even if offline
                    if (callback != null) callback.onScoreUpdated(finalScore, finalDelta);
                });
    }

    /**
     * Calculates the exact rating delta using standard Elo formula:
     * Expected score E_A = 1.0 / (1.0 + 10 ^ ((opponentElo - playerRating) / 400.0))
     * Delta = K * (Actual - Expected)
     * Win: Actual = 1.0
     * Draw: Actual = 0.5
     * Loss: Actual = 0.0
     * Result is strictly clamped so player rating stays within [MIN_ELO (0), MAX_ELO (2100)].
     */
    public static int calculateEloDelta(long playerRating, int opponentElo, boolean isWin, boolean isDraw) {
        long rA = Math.max(MIN_ELO, Math.min(MAX_ELO, playerRating));
        long rB = Math.max(100L, Math.min(MAX_ELO, opponentElo));

        double exponent = (rB - rA) / 400.0;
        double expectedScore = 1.0 / (1.0 + Math.pow(10.0, exponent));

        double actualScore;
        if (isWin) {
            actualScore = 1.0;
        } else if (isDraw) {
            actualScore = 0.5;
        } else {
            actualScore = 0.0;
        }

        double rawDelta = K_FACTOR * (actualScore - expectedScore);
        int delta = (int) Math.round(rawDelta);

        // Ensure minimum 1 pt change for decisive games unless already clamped
        if (isWin && delta < 1) {
            delta = 1;
        } else if (!isWin && !isDraw && delta > -1) {
            delta = -1;
        }

        // Clamp delta so playerRating + delta stays strictly between MIN_ELO (0) and MAX_ELO (2100)
        long target = rA + delta;
        if (target > MAX_ELO) {
            delta = (int) (MAX_ELO - rA);
        } else if (target < MIN_ELO) {
            delta = (int) (MIN_ELO - rA);
        }

        return delta;
    }

    public static int calculateMatchPointsDelta(boolean isWin, boolean isDraw, int aiElo) {
        PlayerProfile profile = AuthManager.getInstance().getCurrentProfile();
        long rating = (profile != null) ? profile.getCurrentSeasonScore() : DEFAULT_ELO;
        return calculateEloDelta(rating, aiElo, isWin, isDraw);
    }

    public static int calculateMatchPointsDelta(long playerRating, boolean isWin, boolean isDraw, int aiElo) {
        return calculateEloDelta(playerRating, aiElo, isWin, isDraw);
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
