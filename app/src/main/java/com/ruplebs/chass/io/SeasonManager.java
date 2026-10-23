package com.ruplebs.chass.io;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Manages 6-month competitive seasons (e.g., 2026-H1, 2026-H2) and
 * provides the zero-cost Lazy Refresh daily cutoff calculation (5:00 AM IST).
 * 100% compliant with the free Firebase Spark plan without paid Cloud Functions.
 */
public final class SeasonManager {

    public static final String TIMEZONE_IST = "Asia/Kolkata";
    public static final int DAILY_CUTOFF_HOUR = 5; // 5:00 AM IST
    public static final int DAILY_CUTOFF_MINUTE = 0;

    private SeasonManager() {}

    /**
     * Computes the current season identifier based on Asia/Kolkata time.
     * Example: "2026-H1" (Jan - Jun) or "2026-H2" (Jul - Dec).
     */
    public static String getCurrentSeasonId() {
        Calendar cal = Calendar.getInstance(TimeZone.getTimeZone(TIMEZONE_IST));
        int year = cal.get(Calendar.YEAR);
        int month = cal.get(Calendar.MONTH); // 0-based: 0 is Jan, 5 is Jun, 6 is Jul, 11 is Dec
        String half = (month < 6) ? "H1" : "H2";
        return year + "-" + half;
    }

    /**
     * Determines whether the locally cached leaderboard is still valid or needs a refresh.
     * The cutoff mark is daily at 5:00 AM IST.
     *
     * @param lastFetchMillis Timestamp of the previous successful leaderboard fetch.
     * @return true if cached data is fresh (fetched after the most recent 5:00 AM IST mark),
     *         false if a server refresh is required.
     */
    public static boolean isCacheValid(long lastFetchMillis) {
        if (lastFetchMillis <= 0) return false;

        Calendar nowCal = Calendar.getInstance(TimeZone.getTimeZone(TIMEZONE_IST));
        long nowMillis = nowCal.getTimeInMillis();

        // Calculate today's 5:00 AM IST
        Calendar cutoffCal = Calendar.getInstance(TimeZone.getTimeZone(TIMEZONE_IST));
        cutoffCal.set(Calendar.HOUR_OF_DAY, DAILY_CUTOFF_HOUR);
        cutoffCal.set(Calendar.MINUTE, DAILY_CUTOFF_MINUTE);
        cutoffCal.set(Calendar.SECOND, 0);
        cutoffCal.set(Calendar.MILLISECOND, 0);

        long cutoffMillis = cutoffCal.getTimeInMillis();

        // If current time is before 5:00 AM today, the most recent cutoff was yesterday at 5:00 AM
        if (nowMillis < cutoffMillis) {
            cutoffCal.add(Calendar.DAY_OF_YEAR, -1);
            cutoffMillis = cutoffCal.getTimeInMillis();
        }

        // Cache is valid if fetched at or after the most recent cutoff
        return lastFetchMillis >= cutoffMillis;
    }

    /**
     * Formats the season label for UI presentation (e.g. "Season 2026-H2").
     */
    public static String getSeasonDisplayLabel(String seasonId) {
        if (seasonId == null || seasonId.trim().isEmpty()) {
            return "Season " + getCurrentSeasonId();
        }
        return "Season " + seasonId.trim();
    }
}
