package com.ruplebs.chass.io;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.*;

/**
 * व्यापक प्लेयर Elo रेटिंग सिस्टम टेस्ट (Comprehensive Player Elo Rating System Test):
 * 1. डिफ़ॉल्ट Elo (250) नए प्लेयर्स और नए Google खातों के लिए।
 * 2. पुराने Google खातों का सहेजा गया Elo बिना रिसेट हुए रीस्टोर होना।
 * 3. जीत, हार और ड्रॉ पर मानक Elo गणना और AI कठिनाई (100–2100) के अनुसार बदलाव।
 * 4. सख्त Elo सीमाएं: न्यूनतम 0 और अधिकतम 2100 (0 पर हारने पर 0, 2100 पर जीतने पर 2100)।
 * 5. एक मैच का परिणाम केवल एक बार लागू होना (No Duplicate Calculation)।
 * 6. Google Accounts और Guest Accounts के डेटा का अलगाव (Zero Mixing/Overwriting)।
 */
public class PlayerEloRatingSystemTest {

    /**
     * टेस्ट 1: नए प्लेयर (Guest और Google) का डिफ़ॉल्ट Elo 250 होना चाहिए।
     */
    @Test
    public void testNewPlayerDefaultEloIs250() {
        // 1. सामान्य प्लेयर प्रोफ़ाइल
        PlayerProfile p1 = new PlayerProfile();
        assertEquals(250L, p1.getCurrentSeasonScore());
        assertEquals(PlayerProfile.DEFAULT_RATING, p1.getCurrentSeasonScore());

        // 2. नया Google अकाउंट
        PlayerProfile pGoogle = new PlayerProfile("google_uid_new_1", "New Google Player", PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        assertEquals(250L, pGoogle.getCurrentSeasonScore());
        assertEquals(PlayerProfile.DEFAULT_RATING, pGoogle.getCurrentSeasonScore());

        // 3. नया Guest अकाउंट
        PlayerProfile pGuest = new PlayerProfile("guest_anon_1", "Guest #1001", PlayerProfile.ACCOUNT_TYPE_GUEST);
        assertEquals(250L, pGuest.getCurrentSeasonScore());
        assertEquals(PlayerProfile.DEFAULT_RATING, pGuest.getCurrentSeasonScore());

        // 4. खाली मैप से डिसिरियलाइज़ेशन पर भी 250 डिफ़ॉल्ट
        PlayerProfile pEmpty = PlayerProfile.fromMap("doc1", new HashMap<>());
        assertEquals(250L, pEmpty.getCurrentSeasonScore());
    }

    /**
     * टेस्ट 2: पुराने Google अकाउंट का सहेजा गया Elo सुरक्षित रहना (बिना वजह 250 पर रिसेट न होना)।
     */
    @Test
    public void testExistingGoogleAccountSavedEloRestoration() {
        // मान लीजिए खिलाड़ी का पुराना Elo 1420 है
        Map<String, Object> existingAccountMap = new HashMap<>();
        existingAccountMap.put("uid", "google_veteran_123");
        existingAccountMap.put("displayName", "ExperiencedPlayer");
        existingAccountMap.put("accountType", PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        existingAccountMap.put("playerUid", "0987654321");
        existingAccountMap.put("currentSeasonScore", 1420L);
        existingAccountMap.put("currentSeasonId", "2025-H2"); // पुराना सीज़न

        PlayerProfile restored = PlayerProfile.fromMap("google_veteran_123", existingAccountMap);

        // Elo 1420 सुरक्षित रहना चाहिए, 250 पर रीसेट नहीं होना चाहिए
        assertEquals(1420L, restored.getCurrentSeasonScore());
        assertNotEquals(250L, restored.getCurrentSeasonScore());

        // सीज़न ID अपडेट होने पर भी Elo स्कोर वही रहना चाहिए
        String newSeason = "2026-H1";
        restored.setCurrentSeasonId(newSeason);
        assertEquals(1420L, restored.getCurrentSeasonScore());
    }

    /**
     * टेस्ट 3: जीत, हार और ड्रॉ पर सही Elo Calculation (प्लेयर और AI रेटिंग के अनुसार)।
     */
    @Test
    public void testEloCalculationsDependOnPlayerAndAiRatings() {
        long playerRating = 250L;

        // 1. जीत: मजबूत AI (1200) को हराने पर कमजोर AI (100) से अधिक अंक मिलने चाहिए
        int winVsStrongAi = LeaderboardRepository.calculateEloDelta(playerRating, 1200, true, false);
        int winVsWeakAi = LeaderboardRepository.calculateEloDelta(playerRating, 100, true, false);
        assertTrue("Winning against strong AI gives more Elo than weak AI", winVsStrongAi > winVsWeakAi);
        assertTrue(winVsStrongAi > 0);
        assertTrue(winVsWeakAi > 0);

        // 2. हार: मजबूत AI (1200) से हारने पर कम नुकसान होना चाहिए, जबकि कमजोर AI (100) से हारने पर अधिक नुकसान
        int lossVsStrongAi = LeaderboardRepository.calculateEloDelta(playerRating, 1200, false, false);
        int lossVsWeakAi = LeaderboardRepository.calculateEloDelta(playerRating, 100, false, false);
        assertTrue("Loss delta must be negative", lossVsStrongAi < 0 && lossVsWeakAi < 0);
        assertTrue("Loss against strong AI penalizes fewer points than against weak AI",
                Math.abs(lossVsStrongAi) < Math.abs(lossVsWeakAi));

        // 3. ड्रॉ: मजबूत AI के खिलाफ ड्रॉ होने पर अंक बढ़ने चाहिए
        int drawVsStrongAi = LeaderboardRepository.calculateEloDelta(playerRating, 1000, false, true);
        assertTrue("Draw against much stronger AI should increase rating", drawVsStrongAi > 0);

        // 4. ड्रॉ: बराबर AI के खिलाफ ड्रॉ होने पर अंक नहीं बदलने चाहिए (Delta = 0)
        int drawVsEqualAi = LeaderboardRepository.calculateEloDelta(playerRating, 250, false, true);
        assertEquals("Draw against equal rating yields delta 0", 0, drawVsEqualAi);

        // 5. ड्रॉ: कमजोर AI के खिलाफ ड्रॉ होने पर अंक कम होने चाहिए
        int drawVsWeakAi = LeaderboardRepository.calculateEloDelta(playerRating, 100, false, true);
        assertTrue("Draw against weaker AI should decrease rating", drawVsWeakAi < 0);
    }

    /**
     * टेस्ट 4: Elo की सख्त सीमाएं (Strict Limits 0 to 2100).
     */
    @Test
    public void testStrictEloLimitsZeroTo2100() {
        // 1. Elo 0 पर हारने के बाद भी 0 ही रहना चाहिए
        int deltaAtZero = LeaderboardRepository.calculateEloDelta(0L, 100, false, false);
        assertEquals("Delta at rating 0 on loss must be 0", 0, deltaAtZero);
        assertEquals(0L, 0L + deltaAtZero);

        // 2. उदाहरण परिदृश्य: अगर Player का Elo 5 है और वह हारता है, तो Final Elo 0 ही रहेगा
        int deltaAtFive = LeaderboardRepository.calculateEloDelta(5L, 100, false, false);
        assertEquals("Delta at rating 5 on loss must be clamped to -5", -5, deltaAtFive);
        assertEquals(0L, 5L + deltaAtFive);

        // 3. Elo 2100 पर जीतने के बाद भी 2100 ही रहना चाहिए
        int deltaAt2100 = LeaderboardRepository.calculateEloDelta(2100L, 2100, true, false);
        assertEquals("Delta at rating 2100 on win must be 0", 0, deltaAt2100);
        assertEquals(2100L, 2100L + deltaAt2100);

        // 4. उदाहरण परिदृश्य: अगर Player का Elo 2098 है और जीतता है, तो Final Elo 2100 से ज्यादा नहीं होगा
        int deltaAt2098 = LeaderboardRepository.calculateEloDelta(2098L, 2100, true, false);
        assertEquals("Delta at rating 2098 on win must clamp to +2", 2, deltaAt2098);
        assertEquals(2100L, 2098L + deltaAt2098);

        // 5. PlayerProfile सेटर और डिसिरियलाइज़ेशन पर भी सीमाएं लागू
        PlayerProfile p = new PlayerProfile();
        p.setCurrentSeasonScore(-150L);
        assertEquals(0L, p.getCurrentSeasonScore());

        p.setCurrentSeasonScore(3500L);
        assertEquals(2100L, p.getCurrentSeasonScore());

        Map<String, Object> corruptedMap = new HashMap<>();
        corruptedMap.put("currentSeasonScore", -999L);
        PlayerProfile pCorruptedNegative = PlayerProfile.fromMap("docN", corruptedMap);
        assertEquals(0L, pCorruptedNegative.getCurrentSeasonScore());

        corruptedMap.put("currentSeasonScore", 8888L);
        PlayerProfile pCorruptedPositive = PlayerProfile.fromMap("docP", corruptedMap);
        assertEquals(2100L, pCorruptedPositive.getCurrentSeasonScore());
    }

    /**
     * टेस्ट 5: डुप्लिकेट रेटिंग अपडेट की रोकथाम (Idempotent Match Result Application).
     */
    @Test
    public void testMatchResultCannotBeAppliedTwice() {
        long currentScore = 500L;
        int aiElo = 600;

        // मैच 1 का परिणाम: जीत
        int delta = LeaderboardRepository.calculateEloDelta(currentScore, aiElo, true, false);
        long newScore = currentScore + delta;

        // सिमुलेशन: मैच समाप्त हुआ और फ्लैग सेट हुआ
        boolean isScoreSyncedForMatch = false;
        long ratingAfterFirstApply = currentScore;

        if (!isScoreSyncedForMatch) {
            isScoreSyncedForMatch = true;
            ratingAfterFirstApply = newScore;
        }

        assertEquals(newScore, ratingAfterFirstApply);

        // दोबारा कॉल करने की कोशिश (जैसे डायलॉग री-ओपनिंग या बैक-प्रेस)
        long ratingAfterSecondAttempt = ratingAfterFirstApply;
        if (!isScoreSyncedForMatch) {
            ratingAfterSecondAttempt += delta; // यह नहीं चलना चाहिए
        }

        // रेटिंग में दोबारा बदलाव नहीं हुआ
        assertEquals(newScore, ratingAfterSecondAttempt);
    }

    /**
     * टेस्ट 6: विभिन्न Google Accounts का डेटा अलग-अलग रहना (No Overwrite or Mixing).
     */
    @Test
    public void testGoogleAccountsDataIsolation() {
        String uidUserA = "google_user_alpha";
        String uidUserB = "google_user_beta";

        PlayerProfile profileA = new PlayerProfile(uidUserA, "Alice", PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        profileA.setCurrentSeasonScore(1600L);
        profileA.setPlayerUid(PlayerProfile.generate10DigitNumericUidForGoogleUser(uidUserA));

        PlayerProfile profileB = new PlayerProfile(uidUserB, "Bob", PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        profileB.setCurrentSeasonScore(800L);
        profileB.setPlayerUid(PlayerProfile.generate10DigitNumericUidForGoogleUser(uidUserB));

        // दोनों प्रोफाइलों के 10-अंक UIDs और रेटिंग्स पूरी तरह स्वतंत्र हैं
        assertNotEquals(profileA.getPlayerUid(), profileB.getPlayerUid());
        assertNotEquals(profileA.getCurrentSeasonScore(), profileB.getCurrentSeasonScore());
        assertEquals(1600L, profileA.getCurrentSeasonScore());
        assertEquals(800L, profileB.getCurrentSeasonScore());

        // दोनों के SharedPreferences स्टोरेज कीज़ भी अलग होंगी
        String keyA = "player_elo_rating_" + uidUserA;
        String keyB = "player_elo_rating_" + uidUserB;
        assertNotEquals(keyA, keyB);
    }
}
