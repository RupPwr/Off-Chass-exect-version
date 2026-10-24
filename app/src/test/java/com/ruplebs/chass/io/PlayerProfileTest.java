package com.ruplebs.chass.io;

import org.junit.Test;
import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Unit tests for PlayerProfile model: validation, serialization, edge cases.
 */
public class PlayerProfileTest {

    @Test
    public void testDefaultConstructor() {
        PlayerProfile p = new PlayerProfile();
        assertEquals("", p.getUid());
        assertEquals("Guest", p.getDisplayName());
        assertEquals(PlayerProfile.ACCOUNT_TYPE_GUEST, p.getAccountType());
        assertEquals(PlayerProfile.DEFAULT_RATING, p.getCurrentSeasonScore());
        assertEquals(250L, p.getCurrentSeasonScore());
        assertEquals(0, p.getTotalWins());
        assertEquals(0, p.getTotalLosses());
        assertEquals(0, p.getTotalDraws());
        assertNotNull(p.getCurrentSeasonId());
        assertTrue(p.getCreatedAt() > 0);
    }

    @Test
    public void testParameterizedConstructor() {
        PlayerProfile p = new PlayerProfile("uid123", "TestPlayer", PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        assertEquals("uid123", p.getUid());
        assertEquals("TestPlayer", p.getDisplayName());
        assertEquals(PlayerProfile.ACCOUNT_TYPE_GOOGLE, p.getAccountType());
        assertTrue(p.isGoogleAccount());
    }

    @Test
    public void testNullUidDefaultsToEmpty() {
        PlayerProfile p = new PlayerProfile(null, "Name", PlayerProfile.ACCOUNT_TYPE_GUEST);
        assertEquals("", p.getUid());
    }

    @Test
    public void testNullDisplayNameDefaultsToGuest() {
        PlayerProfile p = new PlayerProfile("uid", null, PlayerProfile.ACCOUNT_TYPE_GUEST);
        assertEquals("Guest", p.getDisplayName());
    }

    @Test
    public void testEmptyDisplayNameDefaultsToGuest() {
        PlayerProfile p = new PlayerProfile("uid", "   ", PlayerProfile.ACCOUNT_TYPE_GUEST);
        assertEquals("Guest", p.getDisplayName());
    }

    @Test
    public void testDisplayNameTruncatedAt50Chars() {
        String longName = "A".repeat(100);
        PlayerProfile p = new PlayerProfile("uid", longName, PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        assertEquals(50, p.getDisplayName().length());
    }

    @Test
    public void testSetDisplayNameTruncatedAt50Chars() {
        PlayerProfile p = new PlayerProfile();
        p.setDisplayName("B".repeat(75));
        assertEquals(50, p.getDisplayName().length());
    }

    @Test
    public void testSetDisplayNameNull() {
        PlayerProfile p = new PlayerProfile();
        p.setDisplayName(null);
        assertEquals("Guest", p.getDisplayName());
    }

    @Test
    public void testNullAccountTypeDefaultsToGuest() {
        PlayerProfile p = new PlayerProfile("uid", "Name", null);
        assertEquals(PlayerProfile.ACCOUNT_TYPE_GUEST, p.getAccountType());
        assertFalse(p.isGoogleAccount());
    }

    @Test
    public void testIsGoogleAccountCaseInsensitive() {
        PlayerProfile p = new PlayerProfile();
        p.setAccountType("GOOGLE");
        assertTrue(p.isGoogleAccount());
        p.setAccountType("Google");
        assertTrue(p.isGoogleAccount());
        p.setAccountType("guest");
        assertFalse(p.isGoogleAccount());
    }

    @Test
    public void testToMapContainsAllFields() {
        PlayerProfile p = new PlayerProfile("uid1", "Player1", PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        p.setCurrentSeasonScore(1500L);
        p.setTotalWins(10);
        p.setTotalLosses(5);
        p.setTotalDraws(3);

        Map<String, Object> map = p.toMap();
        assertEquals("uid1", map.get("uid"));
        assertEquals("Player1", map.get("displayName"));
        assertEquals("google", map.get("accountType"));
        assertEquals(1500L, map.get("currentSeasonScore"));
        assertEquals(10, map.get("totalWins"));
        assertEquals(5, map.get("totalLosses"));
        assertEquals(3, map.get("totalDraws"));
        assertNotNull(map.get("createdAt"));
        assertNotNull(map.get("updatedAt"));
        assertNotNull(map.get("currentSeasonId"));
    }

    @Test
    public void testFromMapWithValidData() {
        Map<String, Object> map = new HashMap<>();
        map.put("uid", "uid1");
        map.put("displayName", "TestUser");
        map.put("accountType", "google");
        map.put("createdAt", 1000L);
        map.put("updatedAt", 2000L);
        map.put("currentSeasonId", "2026-H2");
        map.put("currentSeasonScore", 1800L);
        map.put("totalWins", 15);
        map.put("totalLosses", 8);
        map.put("totalDraws", 4);

        PlayerProfile p = PlayerProfile.fromMap("uid1", map);
        assertEquals("uid1", p.getUid());
        assertEquals("TestUser", p.getDisplayName());
        assertEquals("google", p.getAccountType());
        assertEquals(1000L, p.getCreatedAt());
        assertEquals(2000L, p.getUpdatedAt());
        assertEquals("2026-H2", p.getCurrentSeasonId());
        assertEquals(1800L, p.getCurrentSeasonScore());
        assertEquals(15, p.getTotalWins());
        assertEquals(8, p.getTotalLosses());
        assertEquals(4, p.getTotalDraws());
    }

    @Test
    public void testFromMapWithNullMap() {
        PlayerProfile p = PlayerProfile.fromMap("docId", null);
        assertEquals("docId", p.getUid());
        assertEquals("Guest", p.getDisplayName());
        assertEquals(PlayerProfile.ACCOUNT_TYPE_GUEST, p.getAccountType());
    }

    @Test
    public void testFromMapWithMissingFields() {
        Map<String, Object> map = new HashMap<>();
        // No fields set — should use defaults
        PlayerProfile p = PlayerProfile.fromMap("docId", map);
        assertEquals("docId", p.getUid());
        assertEquals("Guest", p.getDisplayName());
        assertEquals(PlayerProfile.ACCOUNT_TYPE_GUEST, p.getAccountType());
        assertEquals(PlayerProfile.DEFAULT_RATING, p.getCurrentSeasonScore());
        assertEquals(250L, p.getCurrentSeasonScore());
        assertEquals(0, p.getTotalWins());
    }

    @Test
    public void testFromMapWithStringNumbers() {
        Map<String, Object> map = new HashMap<>();
        map.put("currentSeasonScore", "1500");
        map.put("totalWins", "10");

        PlayerProfile p = PlayerProfile.fromMap("uid", map);
        assertEquals(1500L, p.getCurrentSeasonScore());
        assertEquals(10, p.getTotalWins());
    }

    @Test
    public void testRoundTripSerialization() {
        PlayerProfile original = new PlayerProfile("uid-round", "RoundTrip", PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        original.setCurrentSeasonScore(1750L);
        original.setTotalWins(20);
        original.setTotalLosses(10);
        original.setTotalDraws(7);

        Map<String, Object> map = original.toMap();
        PlayerProfile restored = PlayerProfile.fromMap("uid-round", map);

        assertEquals(original.getUid(), restored.getUid());
        assertEquals(original.getDisplayName(), restored.getDisplayName());
        assertEquals(original.getAccountType(), restored.getAccountType());
        assertEquals(original.getCurrentSeasonScore(), restored.getCurrentSeasonScore());
        assertEquals(original.getTotalWins(), restored.getTotalWins());
        assertEquals(original.getTotalLosses(), restored.getTotalLosses());
        assertEquals(original.getTotalDraws(), restored.getTotalDraws());
        assertEquals(original.getCurrentSeasonId(), restored.getCurrentSeasonId());
    }

    @Test
    public void test10DigitNumericUidGeneration() {
        String uid1 = PlayerProfile.generate10DigitNumericUid();
        assertNotNull(uid1);
        assertEquals(10, uid1.length());
        assertTrue(uid1.matches("^[0-9]{10}$"));

        String uid2 = PlayerProfile.generate10DigitNumericUid();
        assertNotNull(uid2);
        assertEquals(10, uid2.length());
        assertTrue(uid2.matches("^[0-9]{10}$"));

        // With 10^10 combinations, two consecutive generations should be distinct
        assertNotEquals(uid1, uid2);
    }

    @Test
    public void testSetupFieldsRoundTrip() {
        PlayerProfile original = new PlayerProfile("firebase-uid", "Grandmaster", PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        original.setPlayerUid("0123456789"); // Starts with 0
        original.setCountry("India");
        original.setChessLevel("Intermediate");
        original.setProfileCompleted(true);

        Map<String, Object> map = original.toMap();
        assertEquals("0123456789", map.get("playerUid"));
        assertEquals("India", map.get("country"));
        assertEquals("Intermediate", map.get("chessLevel"));
        assertEquals(true, map.get("profileCompleted"));

        PlayerProfile restored = PlayerProfile.fromMap("firebase-uid", map);
        assertEquals("0123456789", restored.getPlayerUid());
        assertEquals("India", restored.getCountry());
        assertEquals("Intermediate", restored.getChessLevel());
        assertTrue(restored.isProfileCompleted());
    }

    @Test
    public void testChessLevelsContainRequiredOptions() {
        assertEquals(7, PlayerProfile.CHESS_LEVELS.length);
        assertEquals("New to Chess", PlayerProfile.CHESS_LEVELS[0]);
        assertEquals("Beginner", PlayerProfile.CHESS_LEVELS[1]);
        assertEquals("Casual", PlayerProfile.CHESS_LEVELS[2]);
        assertEquals("Club Novice", PlayerProfile.CHESS_LEVELS[3]);
        assertEquals("Intermediate", PlayerProfile.CHESS_LEVELS[4]);
        assertEquals("Advanced", PlayerProfile.CHESS_LEVELS[5]);
        assertEquals("Expert", PlayerProfile.CHESS_LEVELS[6]);
    }

    @Test
    public void testPointsSystemAcrossAll21Difficulties() {
        int[] elos = {
                100, 200, 300, 400, 500, 600, 700, 800, 900, 1000,
                1100, 1200, 1300, 1400, 1500, 1600, 1700, 1800, 1900, 2000, 2100
        };
        int[] expectedWins = {
                5, 7, 9, 11, 13, 15, 17, 19, 21, 23,
                25, 27, 29, 31, 33, 35, 37, 39, 41, 43, 45
        };
        int[] expectedLosses = {
                -7, -10, -13, -15, -17, -19, -21, -23, -25, -27,
                -29, -31, -33, -35, -37, -39, -41, -43, -45, -47, -50
        };
        int[] expectedDraws = {
                0, 0, 1, 2, 3, 4, 5, 6, 7, 8,
                9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 20
        };

        for (int i = 0; i < elos.length; i++) {
            int elo = elos[i];
            assertEquals("Win points mismatch for " + elo, expectedWins[i],
                    LeaderboardRepository.calculateMatchPointsDelta(true, false, elo));
            assertEquals("Loss points mismatch for " + elo, expectedLosses[i],
                    LeaderboardRepository.calculateMatchPointsDelta(false, false, elo));
            assertEquals("Draw points mismatch for " + elo, expectedDraws[i],
                    LeaderboardRepository.calculateMatchPointsDelta(false, true, elo));
        }
    }

    @Test
    public void testGuestAccountRestorationProperties() {
        PlayerProfile guest = new PlayerProfile("newAnonymousUid", "SavedGuest", PlayerProfile.ACCOUNT_TYPE_GUEST);
        guest.setPlayerUid("1234567890");
        guest.setCountry("India");
        guest.setChessLevel("Intermediate");
        guest.setCurrentSeasonScore(420L);
        guest.setTotalWins(5);
        guest.setTotalLosses(2);
        guest.setTotalDraws(1);
        guest.setProfileCompleted(true);

        assertEquals("newAnonymousUid", guest.getUid());
        assertEquals("SavedGuest", guest.getDisplayName());
        assertEquals("1234567890", guest.getPlayerUid());
        assertEquals("India", guest.getCountry());
        assertEquals("Intermediate", guest.getChessLevel());
        assertEquals(420L, guest.getCurrentSeasonScore());
        assertEquals(5, guest.getTotalWins());
        assertEquals(2, guest.getTotalLosses());
        assertEquals(1, guest.getTotalDraws());
        assertTrue(guest.isProfileCompleted());
        assertFalse(guest.isGoogleAccount());
        assertEquals(PlayerProfile.ACCOUNT_TYPE_GUEST, guest.getAccountType());
    }

    @Test
    public void testGoogleUidDeterministicGeneration() {
        String googleUid = "google_user_abc_12345";
        String uid1 = PlayerProfile.generate10DigitNumericUidForGoogleUser(googleUid);
        String uid2 = PlayerProfile.generate10DigitNumericUidForGoogleUser(googleUid);

        assertNotNull(uid1);
        assertEquals(10, uid1.length());
        assertTrue(uid1.matches("\\d{10}"));
        // Deterministic: multiple calls with same google user ID must return the EXACT same UID
        assertEquals(uid1, uid2);
    }

    @Test
    public void testDifferentGoogleUidsProduceDifferentUids() {
        String uidA = PlayerProfile.generate10DigitNumericUidForGoogleUser("google_user_AAA");
        String uidB = PlayerProfile.generate10DigitNumericUidForGoogleUser("google_user_BBB");

        assertNotEquals(uidA, uidB);
        assertEquals(10, uidA.length());
        assertEquals(10, uidB.length());
    }

    @Test
    public void testGuestProfileDefaultUidIsEmpty() {
        PlayerProfile guest = new PlayerProfile("anon_123", "Guest #1234", PlayerProfile.ACCOUNT_TYPE_GUEST);
        assertEquals("", guest.getPlayerUid());
        assertFalse(guest.isGoogleAccount());
    }
}
