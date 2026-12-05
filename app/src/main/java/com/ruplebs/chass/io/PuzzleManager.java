package com.ruplebs.chass.io;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Manages loading of 100 curated chess puzzles and tracks level progression
 * locally in SharedPreferences. 100% offline, privacy-focused.
 */
public final class PuzzleManager {
    private static final String PREF_NAME = "off_chass_puzzles_pref";
    private static final String KEY_UNLOCKED_LEVEL = "key_unlocked_level";
    private static final String KEY_SOLVED_PREFIX = "key_puzzle_solved_";

    private static List<Puzzle> cachedPuzzles = null;
    private static volatile boolean legacyMigrationDone = false;

    private PuzzleManager() {}

    /**
     * Returns the active user's storage key prefix.
     * Fixed to "u_guest" to ensure all data remains local and existing guest progress is preserved.
     */
    public static String getActiveUserKey() {
        return "u_guest";
    }

    /**
     * Seamlessly migrates legacy unscoped or user-scoped puzzle progress to the local "u_guest" storage once.
     */
    private static void checkAndMigrateLegacyProgress(SharedPreferences prefs, String userKey) {
        if (legacyMigrationDone && getActiveUserKey().equals(userKey)) {
            return;
        }
        synchronized (PuzzleManager.class) {
            if (legacyMigrationDone && getActiveUserKey().equals(userKey)) {
                return;
            }
            String userUnlockedKey = userKey + "_" + KEY_UNLOCKED_LEVEL;

            // 1. Migrate unscoped legacy keys (version < 9)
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

            // 2. Fallback check: If u_guest has default level 1, check for previous u_<uid> progress
            if (prefs.getInt(userUnlockedKey, 1) <= 1) {
                Map<String, ?> all = prefs.getAll();
                int maxUnlocked = 1;
                String bestKeyPrefix = null;
                for (String key : all.keySet()) {
                    if (key.startsWith("u_") && key.endsWith("_" + KEY_UNLOCKED_LEVEL) && !key.equals(userUnlockedKey)) {
                        Object val = all.get(key);
                        if (val instanceof Integer && ((Integer) val) > maxUnlocked) {
                            maxUnlocked = (Integer) val;
                            bestKeyPrefix = key.substring(0, key.indexOf("_" + KEY_UNLOCKED_LEVEL));
                        }
                    }
                }
                if (bestKeyPrefix != null && maxUnlocked > 1) {
                    SharedPreferences.Editor editor = prefs.edit();
                    editor.putInt(userUnlockedKey, maxUnlocked);
                    for (int i = 1; i <= 100; i++) {
                        if (prefs.getBoolean(bestKeyPrefix + "_" + KEY_SOLVED_PREFIX + i, false)) {
                            editor.putBoolean(userKey + "_" + KEY_SOLVED_PREFIX + i, true);
                        }
                    }
                    editor.apply();
                }
            }

            if (getActiveUserKey().equals(userKey)) {
                legacyMigrationDone = true;
            }
        }
    }

    /**
     * Loads and caches all 100 curated puzzles from assets/puzzles.json.
     */
    public static synchronized List<Puzzle> getAllPuzzles(Context context) {
        if (cachedPuzzles != null && !cachedPuzzles.isEmpty()) {
            return cachedPuzzles;
        }
        if (context == null) {
            return Collections.emptyList();
        }

        List<Puzzle> list = new ArrayList<>();
        try (InputStream is = context.getAssets().open("puzzles.json");
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] chunk = new byte[4096];
            int bytesRead;
            while ((bytesRead = is.read(chunk)) != -1) {
                bos.write(chunk, 0, bytesRead);
            }

            String jsonStr = bos.toString(StandardCharsets.UTF_8.name());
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
        } catch (Exception ignored) {
            // Return empty or partial list safely without crashing
        }

        if (!list.isEmpty()) {
            cachedPuzzles = Collections.unmodifiableList(list);
            return cachedPuzzles;
        }
        return Collections.emptyList();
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
        checkAndMigrateLegacyProgress(prefs, userKey);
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
        checkAndMigrateLegacyProgress(prefs, userKey);
        return prefs.getBoolean(userKey + "_" + KEY_SOLVED_PREFIX + level, false);
    }

    /**
     * Marks a level as solved and unlocks the next level.
     */
    public static void markLevelCompleted(Context context, int level) {
        if (context == null || level < 1 || level > 100) return;
        String userKey = getActiveUserKey();
        SharedPreferences prefs = getPrefs(context);
        checkAndMigrateLegacyProgress(prefs, userKey);

        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean(userKey + "_" + KEY_SOLVED_PREFIX + level, true);
        int currentUnlocked = prefs.getInt(userKey + "_" + KEY_UNLOCKED_LEVEL, 1);
        int nextUnlocked = currentUnlocked;
        if (level >= currentUnlocked && level < 100) {
            nextUnlocked = level + 1;
            editor.putInt(userKey + "_" + KEY_UNLOCKED_LEVEL, nextUnlocked);
        }
        editor.apply();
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
        checkAndMigrateLegacyProgress(prefs, userKey);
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
        checkAndMigrateLegacyProgress(prefs, userKey);
        for (int i = 1; i <= 100; i++) {
            if (prefs.getBoolean(userKey + "_" + KEY_SOLVED_PREFIX + i, false)) {
                list.add(i);
            }
        }
        return list;
    }
}
