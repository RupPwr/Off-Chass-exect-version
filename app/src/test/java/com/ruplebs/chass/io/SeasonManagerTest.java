package com.ruplebs.chass.io;

import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Unit tests for SeasonManager: season ID computation, cache validity, display labels.
 */
public class SeasonManagerTest {

    @Test
    public void testGetCurrentSeasonIdFormat() {
        String seasonId = SeasonManager.getCurrentSeasonId();
        assertNotNull(seasonId);
        // Must match pattern: YYYY-H1 or YYYY-H2
        assertTrue("Season ID must match YYYY-H1 or YYYY-H2 pattern, got: " + seasonId,
                seasonId.matches("\\d{4}-H[12]"));
    }

    @Test
    public void testIsCacheValidWithZeroTimestamp() {
        assertFalse("Zero timestamp should be invalid", SeasonManager.isCacheValid(0L));
    }

    @Test
    public void testIsCacheValidWithNegativeTimestamp() {
        assertFalse("Negative timestamp should be invalid", SeasonManager.isCacheValid(-1L));
    }

    @Test
    public void testIsCacheValidWithRecentTimestamp() {
        // A timestamp from right now should be valid (since it's after today's 5 AM IST cutoff or yesterday's)
        long now = System.currentTimeMillis();
        assertTrue("Current timestamp should be valid", SeasonManager.isCacheValid(now));
    }

    @Test
    public void testIsCacheValidWithVeryOldTimestamp() {
        // January 1, 2020 — always stale
        long veryOld = 1577836800000L;
        assertFalse("Very old timestamp should be stale", SeasonManager.isCacheValid(veryOld));
    }

    @Test
    public void testGetSeasonDisplayLabelWithValidId() {
        String label = SeasonManager.getSeasonDisplayLabel("2026-H2");
        assertEquals("Season 2026-H2", label);
    }

    @Test
    public void testGetSeasonDisplayLabelWithNull() {
        String label = SeasonManager.getSeasonDisplayLabel(null);
        // Should fall back to current season
        assertTrue(label.startsWith("Season "));
        assertTrue(label.contains("-H"));
    }

    @Test
    public void testGetSeasonDisplayLabelWithEmpty() {
        String label = SeasonManager.getSeasonDisplayLabel("  ");
        assertTrue(label.startsWith("Season "));
    }

    @Test
    public void testGetSeasonDisplayLabelTrimsInput() {
        String label = SeasonManager.getSeasonDisplayLabel("  2026-H1  ");
        assertEquals("Season 2026-H1", label);
    }
}
