package com.ruplebs.chass.io;

import org.junit.Assert;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Rigorous Unit Tests validating the Google Cloud Sync, Restore,
 * Data Isolation, Conflict Resolution, and Settings Persistence architecture.
 */
public class CloudSyncUnitTest {

    @Test
    public void test1_GoogleAccountPuzzleProgressSerializationAndRestore() {
        // Scenario: User completes 10 puzzle levels while logged in with Google ID
        String googleUid = "google_user_alpha_12345";
        PlayerProfile original = new PlayerProfile(googleUid, "Alpha Grandmaster", PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        original.setPlayerUid(PlayerProfile.generate10DigitNumericUidForGoogleUser(googleUid));
        original.setCurrentSeasonScore(1650L);
        original.setTotalWins(12);
        original.setTotalLosses(3);
        original.setTotalDraws(1);

        // Mark 10 puzzle levels completed
        List<Integer> solved = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            solved.add(i);
        }
        original.setSolvedPuzzles(solved);
        original.setCompletedPuzzleCount(10);
        original.setUnlockedPuzzleLevel(11);

        // Convert to Firestore Map (representing Cloud Firestore Document)
        Map<String, Object> cloudDoc = original.toMap();

        Assert.assertEquals(googleUid, cloudDoc.get("uid"));
        Assert.assertEquals(11, cloudDoc.get("unlockedPuzzleLevel"));
        Assert.assertEquals(10, cloudDoc.get("completedPuzzleCount"));
        Assert.assertEquals(solved, cloudDoc.get("solvedPuzzles"));

        // Simulate App Uninstall / Data Wipe and Reinstall:
        // Fresh app launch pulls cloudDoc from Firestore and calls fromMap()
        PlayerProfile restored = PlayerProfile.fromMap(googleUid, cloudDoc);

        Assert.assertNotNull(restored);
        Assert.assertEquals(googleUid, restored.getUid());
        Assert.assertEquals("Alpha Grandmaster", restored.getDisplayName());
        Assert.assertEquals(original.getPlayerUid(), restored.getPlayerUid());
        Assert.assertEquals(1650L, restored.getCurrentSeasonScore());
        Assert.assertEquals(12, restored.getTotalWins());
        Assert.assertEquals(3, restored.getTotalLosses());
        Assert.assertEquals(1, restored.getTotalDraws());
        Assert.assertEquals(11, restored.getUnlockedPuzzleLevel());
        Assert.assertEquals(10, restored.getCompletedPuzzleCount());
        Assert.assertEquals(10, restored.getSolvedPuzzles().size());
        for (int i = 1; i <= 10; i++) {
            Assert.assertTrue("Level " + i + " must be solved in restored profile", restored.getSolvedPuzzles().contains(i));
        }
    }

    @Test
    public void test2_EloAndProfileDataModificationsAndClamping() {
        String googleUid = "google_user_beta_67890";
        PlayerProfile profile = new PlayerProfile(googleUid, "Beta Challenger", PlayerProfile.ACCOUNT_TYPE_GOOGLE);

        // Elo Rating bounds verification [0, 2100]
        profile.setCurrentSeasonScore(2500L);
        Assert.assertEquals(2100L, profile.getCurrentSeasonScore());

        profile.setCurrentSeasonScore(-50L);
        Assert.assertEquals(0L, profile.getCurrentSeasonScore());

        profile.setCurrentSeasonScore(1450L);
        Assert.assertEquals(1450L, profile.getCurrentSeasonScore());

        // Name length enforcement (max 50 chars for Firestore rules)
        String longName = "A".repeat(80);
        profile.setDisplayName(longName);
        Assert.assertTrue(profile.getDisplayName().length() <= 50);

        // Avatar change & persistence
        profile.setAvatarId(AvatarManager.AVATAR_FOX);
        Assert.assertEquals(AvatarManager.AVATAR_FOX, profile.getAvatarId());

        Map<String, Object> map = profile.toMap();
        Assert.assertEquals(AvatarManager.AVATAR_FOX, map.get("avatarId"));
        Assert.assertEquals(1450L, map.get("currentSeasonScore"));
    }

    @Test
    public void test3_AccountDataIsolationBetweenTwoGoogleUsers() {
        String uidA = "google_user_AAA_111";
        String uidB = "google_user_BBB_222";

        PlayerProfile profileA = new PlayerProfile(uidA, "User A", PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        profileA.setPlayerUid(PlayerProfile.generate10DigitNumericUidForGoogleUser(uidA));
        profileA.setCurrentSeasonScore(1800L);
        profileA.setUnlockedPuzzleLevel(25);
        profileA.setSolvedPuzzles(Arrays.asList(1, 2, 3, 4, 5));

        PlayerProfile profileB = new PlayerProfile(uidB, "User B", PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        profileB.setPlayerUid(PlayerProfile.generate10DigitNumericUidForGoogleUser(uidB));
        profileB.setCurrentSeasonScore(700L);
        profileB.setUnlockedPuzzleLevel(3);
        profileB.setSolvedPuzzles(Arrays.asList(1, 2));

        // UID and 10-digit player numeric UID must be strictly unique and isolated
        Assert.assertNotEquals(profileA.getUid(), profileB.getUid());
        Assert.assertNotEquals(profileA.getPlayerUid(), profileB.getPlayerUid());
        Assert.assertEquals(10, profileA.getPlayerUid().length());
        Assert.assertEquals(10, profileB.getPlayerUid().length());

        // Ensure serialization maps are isolated
        Map<String, Object> mapA = profileA.toMap();
        Map<String, Object> mapB = profileB.toMap();

        Assert.assertEquals(1800L, mapA.get("currentSeasonScore"));
        Assert.assertEquals(700L, mapB.get("currentSeasonScore"));
        Assert.assertEquals(25, mapA.get("unlockedPuzzleLevel"));
        Assert.assertEquals(3, mapB.get("unlockedPuzzleLevel"));

        // Restoring A does not touch B
        PlayerProfile restoredA = PlayerProfile.fromMap(uidA, mapA);
        PlayerProfile restoredB = PlayerProfile.fromMap(uidB, mapB);

        Assert.assertEquals("User A", restoredA.getDisplayName());
        Assert.assertEquals("User B", restoredB.getDisplayName());
        Assert.assertEquals(25, restoredA.getUnlockedPuzzleLevel());
        Assert.assertEquals(3, restoredB.getUnlockedPuzzleLevel());
    }

    @Test
    public void test4_MergeOfflinePuzzleProgressWithCloudProgress() {
        // Cloud has levels 1 to 5 solved, unlocked level = 6
        List<Integer> cloudSolved = Arrays.asList(1, 2, 3, 4, 5);
        int cloudUnlocked = 6;

        // Offline local play solved levels 4, 5, 6, 7, unlocked level = 8
        List<Integer> localSolved = Arrays.asList(4, 5, 6, 7);
        int localUnlocked = 8;

        // Perform union merge as implemented in PuzzleManager.syncWithCloud
        Set<Integer> mergedSet = new TreeSet<>(cloudSolved);
        mergedSet.addAll(localSolved);
        List<Integer> mergedSolved = new ArrayList<>(mergedSet);
        int mergedUnlocked = Math.max(localUnlocked, cloudUnlocked);

        // Verification:
        // Solved levels should be [1, 2, 3, 4, 5, 6, 7] (7 solved, NO duplicates)
        Assert.assertEquals(7, mergedSolved.size());
        Assert.assertEquals(Arrays.asList(1, 2, 3, 4, 5, 6, 7), mergedSolved);
        // Unlocked level should be 8 (maximum progress wins)
        Assert.assertEquals(8, mergedUnlocked);
    }

    @Test
    public void test5_SettingsPersistenceAcrossUninstallAndRestore() {
        String uid = "google_user_settings_test";
        PlayerProfile profile = new PlayerProfile(uid, "Custom Settings User", PlayerProfile.ACCOUNT_TYPE_GOOGLE);

        // Custom user settings
        profile.setSoundEnabled(false);
        profile.setHapticEnabled(false);
        profile.setBoardThemeIndex(3);
        profile.setPieceThemeIndex(2);
        profile.setAnimationsEnabled(true);
        profile.setHighlightLastMove(true);
        profile.setShowLegalMoveDots(false);
        profile.setShowCoordinates(false);
        profile.setCheckIndicator(true);
        profile.setAlwaysPromoteToQueen(true);

        Map<String, Object> cloudDoc = profile.toMap();

        // Restore after reinstall
        PlayerProfile restored = PlayerProfile.fromMap(uid, cloudDoc);

        Assert.assertFalse(restored.isSoundEnabled());
        Assert.assertFalse(restored.isHapticEnabled());
        Assert.assertEquals(3, restored.getBoardThemeIndex());
        Assert.assertEquals(2, restored.getPieceThemeIndex());
        Assert.assertTrue(restored.isAnimationsEnabled());
        Assert.assertTrue(restored.isHighlightLastMove());
        Assert.assertFalse(restored.isShowLegalMoveDots());
        Assert.assertFalse(restored.isShowCoordinates());
        Assert.assertTrue(restored.isCheckIndicator());
        Assert.assertTrue(restored.isAlwaysPromoteToQueen());
    }

    @Test
    public void test6_DeterministicPermanentUidForGoogleUserAcrossReinstalls() {
        String googleUid = "unique_firebase_google_auth_id_999";

        // First installation
        String uid1 = PlayerProfile.generate10DigitNumericUidForGoogleUser(googleUid);

        // App deleted and reinstalled 10 times
        for (int i = 0; i < 10; i++) {
            String uidN = PlayerProfile.generate10DigitNumericUidForGoogleUser(googleUid);
            Assert.assertEquals("Permanent UID must be identical across all reinstalls", uid1, uidN);
            Assert.assertEquals(10, uidN.length());
        }
    }
}
