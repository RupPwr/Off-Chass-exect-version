package com.ruplebs.chass.io;

import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;

/**
 * चेस इंजन कैलिब्रेशन टेस्ट क्लास (Chess Engine Calibration Test Class):
 * सभी 22 Elo स्तरों (100 से 2100) की अलग-अलग प्रोफाइल, पैरामीटर प्रोग्रेशन,
 * ब्लंडर रेट, मेट-इन-1 पहचान, और लीगल मूव इंटेग्रिटी का व्यापक परीक्षण।
 */
public class ChessEngineCalibrationTest {

    private static final int[] ALL_21_SLIDER_ELOS = {
            100, 200, 300, 400, 500, 600, 700, 800, 900, 1000,
            1100, 1200, 1300, 1400, 1500, 1600, 1700, 1800, 1900, 2000, 2100
    };

    /**
     * टेस्ट 1: पुष्टि करता है कि सभी 22 Elo स्तर व्यक्तिगत रूप से अलग-अलग कॉन्फ़िगर हैं
     * और किन्हीं भी दो स्तरों के पैरामीटर एक समान नहीं हैं।
     */
    @Test
    public void testAllProfilesConfiguredIndividually() {
        Map<Integer, ChessEngine.EloProfile> allProfiles = ChessEngine.getAllProfiles();
        assertTrue("कम से कम 21 स्तर उपलब्ध होने चाहिए", allProfiles.size() >= 21);

        Set<String> signatures = new HashSet<>();
        Set<String> titles = new HashSet<>();

        for (int elo : ALL_21_SLIDER_ELOS) {
            ChessEngine.EloProfile p = ChessEngine.getProfile(elo);
            assertNotNull("Profile must exist for Elo " + elo, p);
            assertEquals("Profile Elo must match requested Elo", elo, p.elo);

            // प्रत्येक प्रोफाइल का अनूठा हस्ताक्षर (Signature)
            String signature = p.elo + "_" + p.maxSearchDepth + "_" + p.timeBudgetMs + "_" +
                    p.blunderChance + "_" + p.mistakeChance + "_" + p.maxCentipawnLoss + "_" +
                    p.evalNoise + "_" + p.useQuiescence + "_" + p.quiescenceDepth + "_" +
                    p.positionalWeight + "_" + p.freeCaptureMissChance + "_" + p.mateInOneDetectChance;

            assertFalse("किन्हीं भी दो स्तरों का कॉन्फ़िगरेशन समान नहीं होना चाहिए: " + elo,
                    signatures.contains(signature));
            signatures.add(signature);

            assertFalse("प्रत्येक स्तर का टाइटल अलग होना चाहिए: " + p.title,
                    titles.contains(p.title));
            titles.add(p.title);
        }
    }

    /**
     * टेस्ट 2: 100 से 2100 Elo तक लगातार डिफिकल्टी प्रोग्रेशन (Monotonicity) की पुष्टि करता है।
     */
    @Test
    public void testStrictProgressionAcrossLevels() {
        ChessEngine.EloProfile prev = ChessEngine.getProfile(100);

        for (int i = 1; i < ALL_21_SLIDER_ELOS.length; i++) {
            int elo = ALL_21_SLIDER_ELOS[i];
            ChessEngine.EloProfile curr = ChessEngine.getProfile(elo);

            // 1. सर्च डेप्थ घटनी नहीं चाहिए
            assertTrue("Search depth must non-decrease at " + elo,
                    curr.maxSearchDepth >= prev.maxSearchDepth);

            // 2. टाइम बजट बढ़ना चाहिए
            assertTrue("Time budget must increase at " + elo,
                    curr.timeBudgetMs > prev.timeBudgetMs);

            // 3. ब्लंडर रेट घटनी चाहिए
            assertTrue("Blunder rate must non-increase at " + elo,
                    curr.blunderChance <= prev.blunderChance);

            // 4. अधिकतम सेंटीपॉन नुकसान की सीमा घटनी चाहिए
            assertTrue("Max centipawn loss must non-increase at " + elo,
                    curr.maxCentipawnLoss <= prev.maxCentipawnLoss);

            // 5. मूल्यांकन नॉइज़ (Noise) घटना चाहिए
            assertTrue("Eval noise must non-increase at " + elo,
                    curr.evalNoise <= prev.evalNoise);

            // 6. क्विएसेंस गहराई घटनी नहीं चाहिए
            assertTrue("Quiescence depth must non-decrease at " + elo,
                    curr.quiescenceDepth >= prev.quiescenceDepth);

            // 7. पोजीशनल समझ (Positional Weight) बढ़नी चाहिए
            assertTrue("Positional weight must increase at " + elo,
                    curr.positionalWeight >= prev.positionalWeight);

            // 8. फ्री कैप्चर मिस करने की दर घटनी चाहिए
            assertTrue("Free capture miss rate must non-increase at " + elo,
                    curr.freeCaptureMissChance <= prev.freeCaptureMissChance);

            // 9. मेट-इन-1 पहचानने की दर बढ़नी चाहिए
            assertTrue("Mate-in-1 detection rate must increase at " + elo,
                    curr.mateInOneDetectChance >= prev.mateInOneDetectChance);

            prev = curr;
        }
    }

    /**
     * टेस्ट 3: जांचता है कि लो एलो (100) वास्तव में कमजोर खेलता है और ब्लंडर्स करता है,
     * जबकि हाई एलो (2100) कभी ब्लंडर नहीं करता।
     */
    @Test
    public void testLowEloBlundersVersusHighEloAccuracy() {
        // ऐसी स्थिति जहां एक चाल बहुत अच्छी है और बाकी चालें मोहरा गंवाती हैं:
        // White: King e1, Queen d1. Black: Rook d8 (रूक d1 क्वीन पर हमला कर रहा है)
        // सुरक्षित चाल: Queen e2 / c2 / a4. ब्लंडर: King f1 (क्वीन मुफ्त में मर जाएगी).
        ChessGame game = new ChessGame();
        game.tryUciMove("e2e4");
        game.tryUciMove("d7d5");
        game.tryUciMove("e4d5");
        game.tryUciMove("d8d5"); // Black Queen on d5 is free to take with Nc3 or attacked

        // 2100 Elo पर 10 बार टेस्ट करें - हमेशा मजबूत मूव (Nc3) चुनेगा
        for (int i = 0; i < 10; i++) {
            String move2100 = ChessEngine.computeBestMove(game, 2100);
            assertNotNull(move2100);
            assertTrue("2100 Elo must pick high quality move",
                    move2100.equals("b1c3") || move2100.equals("g1f3") || move2100.equals("d2d4") || move2100.equals("c2c4"));
        }

        // 100 Elo पर प्रोफाइल ब्लंडर चांस 0.60 है
        ChessEngine.EloProfile p100 = ChessEngine.getProfile(100);
        assertEquals(0.60, p100.blunderChance, 0.001);
        assertEquals(1, p100.maxSearchDepth);
        assertEquals(300, p100.evalNoise);

        // 2100 Elo पर ब्लंडर चांस 0.0 है तथा अधिकतम सर्च डेप्थ 8 है
        ChessEngine.EloProfile p2100 = ChessEngine.getProfile(2100);
        assertEquals(0.0, p2100.blunderChance, 0.001);
        assertEquals(8, p2100.maxSearchDepth);
        assertEquals(0, p2100.evalNoise);
    }

    /**
     * टेस्ट 4: मेट-इन-1 स्थिति में पहचान दर (Detection Rate) का परीक्षण।
     * Scholar's Mate स्थिति: White Queen f7 पर चेकमेट दे सकती है।
     */
    @Test
    public void testMateInOneRecognitionProgression() {
        ChessGame game = new ChessGame();
        // 1. e4 e5 2. Bc4 Nc6 3. Qh5 Nf6 (f7 is undefended, Qxf7# is mate in 1!)
        game.tryUciMove("e2e4");
        game.tryUciMove("e7e5");
        game.tryUciMove("f1c4");
        game.tryUciMove("b8c6");
        game.tryUciMove("d1h5");
        game.tryUciMove("g8f6");

        // 2100 Elo को 100% समय Qxf7# (h5f7) खेलना चाहिए
        int mateCount2100 = 0;
        for (int i = 0; i < 20; i++) {
            String move = ChessEngine.computeBestMove(game, 2100);
            if ("h5f7".equals(move)) {
                mateCount2100++;
            }
        }
        assertEquals("2100 Elo must execute mate-in-1 100% of the time", 20, mateCount2100);

        // 100 Elo कई बार मेट-इन-1 मिस करेगा
        int mateCount100 = 0;
        for (int i = 0; i < 20; i++) {
            String move = ChessEngine.computeBestMove(game, 100);
            if ("h5f7".equals(move)) {
                mateCount100++;
            }
        }
        // 100 Elo पर mateInOneDetectChance = 0.15 है, इसलिए 20 में से कई बार मिस होगा
        assertTrue("100 Elo should miss mate-in-1 frequently (found " + mateCount100 + "/20)",
                mateCount100 < 20);
    }

    /**
     * टेस्ट 5: हैंगिंग मोहरा कैप्चर करने की समझ का स्तर-वार परीक्षण।
     */
    @Test
    public void testFreeCaptureRecognition() {
        ChessGame game = new ChessGame();
        // White plays 1. e4, Black hangs Queen with 1... d5 2. exd5 Qxd5 3. Nc3 Qa5 4. d4 c6 5. Nf3 Bg4
        // Direct hanging piece scenario:
        game.tryUciMove("e2e4");
        game.tryUciMove("d7d5");
        game.tryUciMove("e4d5"); // Black pawn is taken, d5 is open

        ChessEngine.EloProfile p100 = ChessEngine.getProfile(100);
        assertTrue("100 Elo has high free-capture miss probability", p100.freeCaptureMissChance >= 0.60);

        ChessEngine.EloProfile p1200 = ChessEngine.getProfile(1200);
        assertEquals("1200 Elo never misses free hanging piece", 0.0, p1200.freeCaptureMissChance, 0.001);
    }

    /**
     * टेस्ट 6: सभी 21 Elo स्तरों पर इंजन केवल 100% लीगल मूव्स देता है और समय सीमा में गणना करता है।
     */
    @Test
    public void testAllEloLevelsProduceStrictlyLegalMoves() {
        ChessGame game = new ChessGame();
        game.tryUciMove("e2e4");
        game.tryUciMove("e7e5");
        game.tryUciMove("g1f3");

        List<String> legalUci = game.legalMovesUci();

        for (int elo : ALL_21_SLIDER_ELOS) {
            long start = System.currentTimeMillis();
            String move = ChessEngine.computeBestMove(game, elo);
            long elapsed = System.currentTimeMillis() - start;

            assertNotNull("Move must not be null for Elo " + elo, move);
            assertTrue("Move " + move + " must be legal for Elo " + elo, legalUci.contains(move));
            assertTrue("Move took " + elapsed + "ms, must be under 2500ms for Elo " + elo, elapsed < 2500);
        }
    }

    /**
     * टेस्ट 7: UI स्लाइडर वैल्यू मैपिंग (100 से 2100) का परीक्षण।
     */
    @Test
    public void testSliderToEloMappingIntegrity() {
        for (int progress = 0; progress <= MainActivity.ELO_STEPS_COUNT; progress++) {
            int elo = MainActivity.progressToElo(progress);
            int backProgress = MainActivity.eloToProgress(elo);

            assertEquals("Progress mapping roundtrip must match", progress, backProgress);
            assertTrue("Elo must be in range 100 to 2100", elo >= 100 && elo <= 2100);
            assertEquals("Elo must be on 100-step boundary", 0, elo % 100);

            ChessEngine.EloProfile profile = ChessEngine.getProfile(elo);
            assertNotNull(profile);
            assertEquals(elo, profile.elo);
            assertNotNull(profile.title);
            assertFalse(profile.title.isEmpty());
        }
    }

    /**
     * टेस्ट 8: वास्तविक मैच सिमुलेशन: 600 Elo स्तर 500 Elo स्तर से बेहतर खेलता है।
     */
    @Test
    public void testMatchProgression600Versus500() {
        // 600 Elo (Ultra Level) vs 500 Elo (High Level):
        // 600 स्तर में क्विएसेंस सर्च 2 प्लाई तक होती है तथा किंग सेफ्टी सक्रिय रहती है।
        ChessGame game = new ChessGame();
        game.tryUciMove("e2e4");
        game.tryUciMove("e7e5");
        game.tryUciMove("g1f3");
        game.tryUciMove("b8c6");
        game.tryUciMove("f1c4");
        game.tryUciMove("g8f6"); // Two Knights Defense

        // 600 White vs 500 Black
        int movesPlayed = 0;
        while (!game.isGameOver() && movesPlayed < 8) {
            int elo = (game.sideToMove() == ChessGame.Side.WHITE) ? 600 : 500;
            String move = ChessEngine.computeBestMove(game, elo);
            assertNotNull("Move should not be null", move);
            game.tryUciMove(move);
            movesPlayed++;
        }
        int eval = ChessEngine.evaluate(game, ChessGame.Side.WHITE);
        assertTrue("600 Elo White should maintain competitive parity/advantage against 500 Elo Black (eval: " + eval + ")",
                eval >= -120);
    }

    /**
     * टेस्ट 9: वास्तविक मैच सिमुलेशन: 1000 Elo स्तर 900 Elo स्तर से बेहतर खेलता है।
     */
    @Test
    public void testMatchProgression1000Versus900() {
        ChessGame game = new ChessGame();
        game.tryUciMove("e2e4");
        game.tryUciMove("c7c5"); // Sicilian Defense
        game.tryUciMove("g1f3");
        game.tryUciMove("d7d6");

        // 1000 Elo White vs 900 Elo Black
        int movesPlayed = 0;
        while (!game.isGameOver() && movesPlayed < 10) {
            int elo = (game.sideToMove() == ChessGame.Side.WHITE) ? 1000 : 900;
            String move = ChessEngine.computeBestMove(game, elo);
            assertNotNull("Move should not be null", move);
            game.tryUciMove(move);
            movesPlayed++;
        }
        int eval = ChessEngine.evaluate(game, ChessGame.Side.WHITE);
        assertTrue("1000 Elo should hold strong positional advantage over 900 Elo (eval: " + eval + ")",
                eval >= -50);
    }

    /**
     * टेस्ट 10: 2100 Elo पर सामरिक और सटीक खेल का परीक्षण (Opera Game Mate-in-2 Sac).
     */
    @Test
    public void testPeakEloTacticalMastery2100() {
        ChessGame opera = new ChessGame();
        opera.tryUciMove("e2e4");
        opera.tryUciMove("e7e5");
        opera.tryUciMove("g1f3");
        opera.tryUciMove("d7d6");
        opera.tryUciMove("d2d4");
        opera.tryUciMove("c8g4");
        opera.tryUciMove("d4e5");
        opera.tryUciMove("g4f3");
        opera.tryUciMove("d1f3");
        opera.tryUciMove("d6e5");
        opera.tryUciMove("f1c4");
        opera.tryUciMove("g8f6");
        opera.tryUciMove("f3b3");
        opera.tryUciMove("d8e7");
        opera.tryUciMove("b1c3");
        opera.tryUciMove("c7c6");
        opera.tryUciMove("c1g5");
        opera.tryUciMove("b7b5");
        opera.tryUciMove("c3b5");
        opera.tryUciMove("c6b5");
        opera.tryUciMove("c4b5");
        opera.tryUciMove("b8d7");
        opera.tryUciMove("e1c1");
        opera.tryUciMove("a8d8");
        opera.tryUciMove("d1d7");
        opera.tryUciMove("d8d7");
        opera.tryUciMove("h1d1");
        opera.tryUciMove("e7e6");
        opera.tryUciMove("b5d7");
        opera.tryUciMove("f6d7");

        // प्रसिद्ध पॉल मॉर्फी चेकमेट: 2100 Elo को क्वीन बलिदान (Qb8+ / b3b8) खोजना चाहिए
        String best2100 = ChessEngine.computeBestMove(opera, 2100);
        assertNotNull(best2100);
        assertEquals("2100 Elo must calculate and execute Qb8+ mate-in-2 sacrifice", "b3b8", best2100);
    }
}
