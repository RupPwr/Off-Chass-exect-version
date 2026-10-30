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

        long playerRating = 250L;
        int prevWinDelta = -1;
        int prevLossDeltaAbs = 999;

        for (int opponentElo : elos) {
            int winDelta = LeaderboardRepository.calculateEloDelta(playerRating, opponentElo, true, false);
            int lossDelta = LeaderboardRepository.calculateEloDelta(playerRating, opponentElo, false, false);
            int drawDelta = LeaderboardRepository.calculateEloDelta(playerRating, opponentElo, false, true);

            // Win delta must always be positive and non-decreasing against higher rated opponents
            assertTrue("Win delta must be positive at " + opponentElo, winDelta > 0);
            assertTrue("Win delta should non-decrease against higher Elo at " + opponentElo, winDelta >= prevWinDelta);
            prevWinDelta = winDelta;

            // Loss delta must always be negative and loss penalty magnitude must be smaller against higher rated opponents
            assertTrue("Loss delta must be negative at " + opponentElo, lossDelta < 0);
            assertTrue("Loss penalty should be smaller against higher rated opponents at " + opponentElo,
                    Math.abs(lossDelta) <= prevLossDeltaAbs);
            prevLossDeltaAbs = Math.abs(lossDelta);

            // Bounds check for each outcome
            long newWinRating = playerRating + winDelta;
            long newLossRating = playerRating + lossDelta;
            long newDrawRating = playerRating + drawDelta;

            assertTrue(newWinRating >= 0 && newWinRating <= 2100);
            assertTrue(newLossRating >= 0 && newLossRating <= 2100);
            assertTrue(newDrawRating >= 0 && newDrawRating <= 2100);
        }
    }

    @Test
    public void testEloStrictBoundariesAndClamping() {
        // 1. Elo at 0 stays at 0 when losing
        int lossAtZero = LeaderboardRepository.calculateEloDelta(0L, 100, false, false);
        assertEquals(0, lossAtZero);
        assertEquals(0L, Math.max(0L, Math.min(2100L, 0L + lossAtZero)));

        // 2. Elo at 5 drops to exactly 0 when losing
        int lossAtFive = LeaderboardRepository.calculateEloDelta(5L, 100, false, false);
        assertEquals(-5, lossAtFive);
        assertEquals(0L, 5L + lossAtFive);

        // 3. Elo at 2100 stays at 2100 when winning
        int winAt2100 = LeaderboardRepository.calculateEloDelta(2100L, 2100, true, false);
        assertEquals(0, winAt2100);
        assertEquals(2100L, Math.max(0L, Math.min(2100L, 2100L + winAt2100)));

        // 4. Elo at 2098 caps at exactly 2100 when winning
        int winAt2098 = LeaderboardRepository.calculateEloDelta(2098L, 2100, true, false);
        assertEquals(2, winAt2098);
        assertEquals(2100L, 2098L + winAt2098);

        // 5. Direct PlayerProfile clamping
        PlayerProfile p = new PlayerProfile();
        p.setCurrentSeasonScore(-500L);
        assertEquals(0L, p.getCurrentSeasonScore());

        p.setCurrentSeasonScore(9999L);
        assertEquals(2100L, p.getCurrentSeasonScore());

        p.setCurrentSeasonScore(1250L);
        assertEquals(1250L, p.getCurrentSeasonScore());
    }

    @Test
    public void testEloDrawOutcomesDependOnOpponentRating() {
        long playerRating = 250L;
        // Drawing against higher-rated AI gains points
        int drawAgainstStrong = LeaderboardRepository.calculateEloDelta(playerRating, 1000, false, true);
        assertTrue(drawAgainstStrong > 0);

        // Drawing against equal AI gives 0
        int drawAgainstEqual = LeaderboardRepository.calculateEloDelta(playerRating, 250, false, true);
        assertEquals(0, drawAgainstEqual);

        // Drawing against lower-rated AI loses points
        int drawAgainstWeak = LeaderboardRepository.calculateEloDelta(playerRating, 100, false, true);
        assertTrue(drawAgainstWeak < 0);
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

    @Test
    public void testNewPlayerDefaultEloRatingIs250() {
        // 1. Default constructor
        PlayerProfile p1 = new PlayerProfile();
        assertEquals(250L, p1.getCurrentSeasonScore());
        assertEquals(PlayerProfile.DEFAULT_RATING, p1.getCurrentSeasonScore());
        assertNotEquals(1200L, p1.getCurrentSeasonScore());

        // 2. New Google player constructor
        PlayerProfile p2 = new PlayerProfile("google_uid_1", "Google Player", PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        assertEquals(250L, p2.getCurrentSeasonScore());
        assertEquals(PlayerProfile.DEFAULT_RATING, p2.getCurrentSeasonScore());
        assertNotEquals(1200L, p2.getCurrentSeasonScore());

        // 3. New Guest player constructor
        PlayerProfile p3 = new PlayerProfile("guest_uid_1", "Guest #100", PlayerProfile.ACCOUNT_TYPE_GUEST);
        assertEquals(250L, p3.getCurrentSeasonScore());
        assertEquals(PlayerProfile.DEFAULT_RATING, p3.getCurrentSeasonScore());
        assertNotEquals(1200L, p3.getCurrentSeasonScore());

        // 4. Deserialization from empty map defaults to 250L
        Map<String, Object> emptyMap = new HashMap<>();
        PlayerProfile p4 = PlayerProfile.fromMap("doc1", emptyMap);
        assertEquals(250L, p4.getCurrentSeasonScore());
    }

    @Test
    public void testExistingPlayerSavedRatingNotOverwritten() {
        // When an existing player has a saved rating in Firestore or local storage,
        // it must be preserved and never reset to 250L or 1200L
        Map<String, Object> existingData = new HashMap<>();
        existingData.put("uid", "user_existing_123");
        existingData.put("displayName", "MasterPlayer");
        existingData.put("accountType", PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        existingData.put("playerUid", "0123456789");
        existingData.put("currentSeasonScore", 850L);

        PlayerProfile restored = PlayerProfile.fromMap("user_existing_123", existingData);
        assertEquals(850L, restored.getCurrentSeasonScore());
        assertNotEquals(250L, restored.getCurrentSeasonScore());
        assertNotEquals(1200L, restored.getCurrentSeasonScore());
    }

    @Test
    public void testLeaderboardFilteringAndDeduplicationLogic() {
        // Simulate candidate profiles received from storage/Firestore
        java.util.List<PlayerProfile> rawCandidates = new java.util.ArrayList<>();

        // 1. Valid Google player 1
        PlayerProfile g1 = new PlayerProfile("user_g1", "Player One", PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        g1.setPlayerUid("1111111111");
        g1.setCurrentSeasonScore(350L);
        rawCandidates.add(g1);

        // 2. Guest player (MUST be filtered out)
        PlayerProfile guest = new PlayerProfile("user_guest", "Guest #42", PlayerProfile.ACCOUNT_TYPE_GUEST);
        guest.setPlayerUid("");
        guest.setCurrentSeasonScore(500L);
        rawCandidates.add(guest);

        // 3. Google player with invalid/empty UID (MUST be filtered out)
        PlayerProfile gNoUid = new PlayerProfile("user_g2", "No UID Player", PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        gNoUid.setPlayerUid("");
        gNoUid.setCurrentSeasonScore(400L);
        rawCandidates.add(gNoUid);

        // 4. Duplicate Google player 1 (duplicate docId and UID, MUST be deduplicated)
        PlayerProfile g1Dup = new PlayerProfile("user_g1", "Player One Dup", PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        g1Dup.setPlayerUid("1111111111");
        g1Dup.setCurrentSeasonScore(350L);
        rawCandidates.add(g1Dup);

        // 5. Valid Google player 2
        PlayerProfile g2 = new PlayerProfile("user_g3", "Player Two", PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        g2.setPlayerUid("2222222222");
        g2.setCurrentSeasonScore(600L);
        rawCandidates.add(g2);

        // Execute strict leaderboard filter and deduplication
        java.util.List<PlayerProfile> filteredLeaderboard = new java.util.ArrayList<>();
        java.util.Set<String> seenUids = new java.util.HashSet<>();
        java.util.Set<String> seenPlayerUids = new java.util.HashSet<>();

        for (PlayerProfile p : rawCandidates) {
            if (p.isGoogleAccount() && p.getPlayerUid() != null && p.getPlayerUid().length() == 10) {
                if (seenUids.add(p.getUid()) && seenPlayerUids.add(p.getPlayerUid())) {
                    filteredLeaderboard.add(p);
                }
            }
        }

        // Assertions:
        // Only g1 and g2 should remain (size 2)
        assertEquals(2, filteredLeaderboard.size());
        assertEquals("user_g1", filteredLeaderboard.get(0).getUid());
        assertEquals("1111111111", filteredLeaderboard.get(0).getPlayerUid());
        assertEquals("user_g3", filteredLeaderboard.get(1).getUid());
        assertEquals("2222222222", filteredLeaderboard.get(1).getPlayerUid());

        for (PlayerProfile item : filteredLeaderboard) {
            assertTrue(item.isGoogleAccount());
            assertEquals(10, item.getPlayerUid().length());
            assertNotEquals(PlayerProfile.ACCOUNT_TYPE_GUEST, item.getAccountType());
        }
    }

    @Test
    public void testAvatarManagerRegistryHasAll9Avatars() {
        java.util.List<AvatarManager.AvatarInfo> avatars = AvatarManager.getAllAvatars();
        assertEquals(9, avatars.size());

        String[] expectedIds = {
                AvatarManager.AVATAR_LION,
                AvatarManager.AVATAR_BEAR,
                AvatarManager.AVATAR_CAT,
                AvatarManager.AVATAR_DOG,
                AvatarManager.AVATAR_FOX,
                AvatarManager.AVATAR_OWL,
                AvatarManager.AVATAR_PANDA,
                AvatarManager.AVATAR_PENGUIN,
                AvatarManager.AVATAR_RABBIT
        };

        for (String id : expectedIds) {
            assertTrue("Expected valid avatar id: " + id, AvatarManager.isValidAvatarId(id));
            assertNotNull(AvatarManager.getAvatarDisplayName(id));
            assertNotNull(AvatarManager.getAvatarTitle(id));
        }

        // Test invalid fallback
        assertFalse(AvatarManager.isValidAvatarId("invalid_dragon"));
        assertEquals(AvatarManager.DEFAULT_AVATAR, AvatarManager.sanitizeAvatarId("invalid_dragon"));
        assertEquals(AvatarManager.DEFAULT_AVATAR, AvatarManager.sanitizeAvatarId(null));
    }

    @Test
    public void testPlayerProfileAvatarPersistenceAndRoundTrip() {
        PlayerProfile profile = new PlayerProfile("user_p1", "LionKing", PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        assertEquals(AvatarManager.DEFAULT_AVATAR, profile.getAvatarId());

        profile.setAvatarId(AvatarManager.AVATAR_FOX);
        assertEquals(AvatarManager.AVATAR_FOX, profile.getAvatarId());

        Map<String, Object> map = profile.toMap();
        assertEquals(AvatarManager.AVATAR_FOX, map.get("avatarId"));

        PlayerProfile restored = PlayerProfile.fromMap("user_p1", map);
        assertEquals(AvatarManager.AVATAR_FOX, restored.getAvatarId());

        // Test invalid avatar in map falls back to default
        map.put("avatarId", "unknown_monster");
        PlayerProfile fallback = PlayerProfile.fromMap("user_p1", map);
        assertEquals(AvatarManager.DEFAULT_AVATAR, fallback.getAvatarId());
    }
}
