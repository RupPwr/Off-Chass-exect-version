package com.ruplebs.chass.io;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.firebase.auth.FirebaseUser;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Manages loading of 100 curated chess puzzles and tracks level progression
 * per user account in SharedPreferences, seamlessly backed up and restored via Cloud Firestore.
 */
public final class PuzzleManager {
    private static final String PREF_NAME = "off_chass_puzzles_pref";
    private static final String KEY_UNLOCKED_LEVEL = "key_unlocked_level";
    private static final String KEY_SOLVED_PREFIX = "key_puzzle_solved_";

    private static List<Puzzle> cachedPuzzles = null;

    private PuzzleManager() {}

    /**
     * Returns the active user's storage key prefix.
     * Google Accounts: "u_<uid>"
     * Guest Accounts: "u_guest"
     */
    public static String getActiveUserKey() {
        FirebaseUser user = AuthManager.getInstance().getCurrentUser();
        if (user != null && !user.isAnonymous()) {
            return "u_" + user.getUid();
        }
        return "u_guest";
    }

    /**
     * Seamlessly migrates unscoped legacy puzzle progress to the active user's scoped storage.
     */
    private static void checkAndMigrateLegacyProgress(Context context, SharedPreferences prefs, String userKey) {
        String userUnlockedKey = userKey + "_" + KEY_UNLOCKED_LEVEL;
        if (!prefs.contains(userUnlockedKey) && prefs.contains(KEY_UNLOCKED_LEVEL)) {
            int legacyUnlocked = prefs.getInt(KEY_UNLOCKED_LEVEL, 1);
            SharedPreferences.Editor editor = prefs.edit();
            editor.putInt(userUnlockedKey, legacyUnlocked);
            for (int i = 1; i <= 100; i++) {
                String legacySolvedKey = KEY_SOLVED_PREFIX + i;
                if (prefs.getBoolean(legacySolvedKey, false)) {
                    editor.putBoolean(userKey + "_" + KEY_SOLVED_PREFIX + i, true);
                }
            }
            editor.apply();
        }
    }

    /**
     * Loads and caches all 100 curated puzzles from assets/puzzles.json.
     */
    public static synchronized List<Puzzle> getAllPuzzles(Context context) {
        if (cachedPuzzles != null && !cachedPuzzles.isEmpty()) {
            return cachedPuzzles;
        }

        List<Puzzle> list = new ArrayList<>();
        try {
            InputStream is = context.getAssets().open("puzzles.json");
            int size = is.available();
            byte[] buffer = new byte[size];
            is.read(buffer);
            is.close();

            String jsonStr = new String(buffer, StandardCharsets.UTF_8);
            JSONArray array = new JSONArray(jsonStr);

            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                int id = obj.getInt("id");
                String title = obj.optString("title", "Puzzle #" + id);
                String theme = obj.optString("theme", "Tactical Challenge");
                String difficulty = obj.optString("difficulty", "Beginner");
                String fen = obj.getString("fen");
                int rating = obj.optInt("rating", 1200);

                List<String> solution = new ArrayList<>();
                JSONArray solArray = obj.getJSONArray("solution");
                for (int s = 0; s < solArray.length(); s++) {
                    solution.add(solArray.getString(s));
                }

                list.add(new Puzzle(id, title, theme, difficulty, fen, solution, rating));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        cachedPuzzles = Collections.unmodifiableList(list);
        return cachedPuzzles;
    }

    /**
     * Retrieves a specific puzzle by level id (1 to 100).
     */
    public static Puzzle getPuzzleById(Context context, int id) {
        List<Puzzle> all = getAllPuzzles(context);
        for (Puzzle p : all) {
            if (p.id == id) return p;
        }
        return null;
    }

    private static SharedPreferences getPrefs(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    /**
     * Highest unlocked level for the active user (defaults to 1).
     */
    public static int getUnlockedLevel(Context context) {
        return getUnlockedLevel(context, getActiveUserKey());
    }

    public static int getUnlockedLevel(Context context, String userKey) {
        if (context == null) return 1;
        SharedPreferences prefs = getPrefs(context);
        checkAndMigrateLegacyProgress(context, prefs, userKey);
        return Math.max(1, Math.min(100, prefs.getInt(userKey + "_" + KEY_UNLOCKED_LEVEL, 1)));
    }

    /**
     * Checks if a level is unlocked for the active user.
     */
    public static boolean isLevelUnlocked(Context context, int level) {
        return level <= 1 || level <= getUnlockedLevel(context);
    }

    /**
     * Checks if a level has been solved by the active user.
     */
    public static boolean isLevelCompleted(Context context, int level) {
        return isLevelCompleted(context, getActiveUserKey(), level);
    }

    public static boolean isLevelCompleted(Context context, String userKey, int level) {
        if (context == null) return false;
        SharedPreferences prefs = getPrefs(context);
        checkAndMigrateLegacyProgress(context, prefs, userKey);
        return prefs.getBoolean(userKey + "_" + KEY_SOLVED_PREFIX + level, false);
    }

    /**
     * Marks a level as solved and unlocks the next level.
     * Automatically triggers Cloud Firestore synchronization for verified Google accounts.
     */
    public static void markLevelCompleted(Context context, int level) {
        if (context == null || level < 1 || level > 100) return;
        String userKey = getActiveUserKey();
        SharedPreferences prefs = getPrefs(context);
        checkAndMigrateLegacyProgress(context, prefs, userKey);

        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean(userKey + "_" + KEY_SOLVED_PREFIX + level, true);
        int currentUnlocked = prefs.getInt(userKey + "_" + KEY_UNLOCKED_LEVEL, 1);
        int nextUnlocked = currentUnlocked;
        if (level >= currentUnlocked && level < 100) {
            nextUnlocked = level + 1;
            editor.putInt(userKey + "_" + KEY_UNLOCKED_LEVEL, nextUnlocked);
        }
        editor.apply();

        // Cloud sync for verified Google Account
        syncLevelCompletionToCloud(context, level, nextUnlocked);
    }

    /**
     * Syncs a single puzzle completion event to the user's Cloud Firestore profile.
     */
    private static void syncLevelCompletionToCloud(Context context, int level, int unlockedLevel) {
        FirebaseUser user = AuthManager.getInstance().getCurrentUser();
        if (user == null || user.isAnonymous()) {
            return; // Guest user: strictly local
        }
        PlayerProfile profile = AuthManager.getInstance().getCurrentProfile();
        if (profile == null || !profile.isGoogleAccount()) {
            return;
        }

        List<Integer> solved = profile.getSolvedPuzzles();
        if (solved == null) {
            solved = new ArrayList<>();
        }
        if (!solved.contains(level)) {
            solved.add(level);
            Collections.sort(solved);
        }
        profile.setSolvedPuzzles(solved);
        profile.setCompletedPuzzleCount(solved.size());

        if (unlockedLevel > profile.getUnlockedPuzzleLevel()) {
            profile.setUnlockedPuzzleLevel(unlockedLevel);
        }

        AuthManager.getInstance().saveProfile(profile, null);
    }

    /**
     * Returns total number of puzzles (100).
     */
    public static int getTotalCount() {
        return cachedPuzzles != null && !cachedPuzzles.isEmpty() ? cachedPuzzles.size() : 100;
    }

    /**
     * Returns total number of completed puzzles (0 to 100) for active user.
     */
    public static int getCompletedCount(Context context) {
        return getCompletedCount(context, getActiveUserKey());
    }

    public static int getCompletedCount(Context context, String userKey) {
        if (context == null) return 0;
        int count = 0;
        List<Puzzle> all = getAllPuzzles(context);
        SharedPreferences prefs = getPrefs(context);
        checkAndMigrateLegacyProgress(context, prefs, userKey);
        for (Puzzle p : all) {
            if (prefs.getBoolean(userKey + "_" + KEY_SOLVED_PREFIX + p.id, false)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Returns a list of all puzzle IDs solved by the given user key.
     */
    public static List<Integer> getSolvedPuzzleIds(Context context, String userKey) {
        List<Integer> list = new ArrayList<>();
        if (context == null) return list;
        SharedPreferences prefs = getPrefs(context);
        checkAndMigrateLegacyProgress(context, prefs, userKey);
        for (int i = 1; i <= 100; i++) {
            if (prefs.getBoolean(userKey + "_" + KEY_SOLVED_PREFIX + i, false)) {
                list.add(i);
            }
        }
        return list;
    }

    /**
     * Bidirectional sync between local SharedPreferences and Cloud Firestore profile.
     * Merges solved puzzles using Set Union and preserves highest unlocked level (max rule).
     * If local has newer progress than cloud, updates profile and writes to Firestore.
     * If cloud has higher progress (e.g. after reinstall), updates local storage.
     */
    public static synchronized void syncWithCloud(Context context, String uid, PlayerProfile profile) {
        if (context == null || uid == null || uid.isEmpty() || profile == null) return;
        String userKey = "u_" + uid;
        SharedPreferences prefs = getPrefs(context);
        checkAndMigrateLegacyProgress(context, prefs, userKey);

        int localUnlocked = prefs.getInt(userKey + "_" + KEY_UNLOCKED_LEVEL, 1);
        int cloudUnlocked = profile.getUnlockedPuzzleLevel();
        int mergedUnlocked = Math.max(localUnlocked, cloudUnlocked);
        if (mergedUnlocked < 1) mergedUnlocked = 1;
        if (mergedUnlocked > 100) mergedUnlocked = 100;

        List<Integer> cloudSolved = profile.getSolvedPuzzles();
        if (cloudSolved == null) cloudSolved = new ArrayList<>();

        List<Integer> localSolved = getSolvedPuzzleIds(context, userKey);

        // Union of solved puzzles to eliminate duplicates and merge both sources
        Set<Integer> mergedSet = new TreeSet<>(cloudSolved);
        mergedSet.addAll(localSolved);
        List<Integer> mergedSolved = new ArrayList<>(mergedSet);

        // Write merged progress back to local SharedPreferences
        SharedPreferences.Editor editor = prefs.edit();
        editor.putInt(userKey + "_" + KEY_UNLOCKED_LEVEL, mergedUnlocked);
        for (int id : mergedSolved) {
            editor.putBoolean(userKey + "_" + KEY_SOLVED_PREFIX + id, true);
        }
        editor.apply();

        // Update profile in memory
        boolean cloudNeedsUpdate = false;
        if (mergedUnlocked > cloudUnlocked) {
            profile.setUnlockedPuzzleLevel(mergedUnlocked);
            cloudNeedsUpdate = true;
        }
        if (mergedSolved.size() > cloudSolved.size()) {
            profile.setSolvedPuzzles(mergedSolved);
            profile.setCompletedPuzzleCount(mergedSolved.size());
            cloudNeedsUpdate = true;
        } else {
            profile.setSolvedPuzzles(mergedSolved);
            profile.setCompletedPuzzleCount(mergedSolved.size());
        }

        // If local had newer progress that cloud lacked, persist to Firestore
        if (cloudNeedsUpdate && profile.isGoogleAccount()) {
            AuthManager.getInstance().saveProfile(profile, null);
        }
    }
}
