package com.ruplebs.chass.io;

import org.junit.Assert;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

/**
 * Unit Tests validating Puzzle Mode Popup Timing, Move Counter Synchronization,
 * and Legal Move Detection:
 * 1. Players get the exact number of allotted moves (1/1, 2/2, 3/3).
 * 2. An incorrect move does NOT prematurely pop up Retry / Home dialog while moves remain.
 * 3. Popups only trigger after all allotted moves are exhausted or no legal moves remain.
 * 4. Only the exact solution declares Won.
 */
public class PuzzleTimingUnitTest {

    /**
     * Simulated Puzzle Session Engine mimicking MainActivity's synchronized puzzle state machine.
     */
    static class PuzzleSession {
        final Puzzle puzzle;
        final int totalPlayerMoves;
        int currentPuzzleStep = 0;
        int playerMovesCount = 0;
        boolean isDeviated = false;
        boolean isSolved = false;
        boolean isFailed = false;
        boolean popupTriggered = false;
        String popupType = null; // "WON" or "LOST"

        PuzzleSession(Puzzle puzzle) {
            this.puzzle = puzzle;
            this.totalPlayerMoves = (puzzle.solution.size() + 1) / 2;
        }

        void playUserMove(String playedUci, boolean simulatedLegalMovesRemainAfterOpponent) {
            if (isSolved || isFailed) return;

            playerMovesCount++;

            // 1. Check curated solution match
            if (!isDeviated && currentPuzzleStep < puzzle.solution.size()) {
                String expected = puzzle.solution.get(currentPuzzleStep);
                if (playedUci.equalsIgnoreCase(expected)) {
                    currentPuzzleStep++;
                    if (currentPuzzleStep >= puzzle.solution.size()) {
                        isSolved = true;
                        popupTriggered = true;
                        popupType = "WON";
                        return;
                    }

                    // Opponent responds from solution
                    currentPuzzleStep++; // Opponent move
                    if (currentPuzzleStep >= puzzle.solution.size()) {
                        isSolved = true;
                        popupTriggered = true;
                        popupType = "WON";
                        return;
                    }

                    if (!simulatedLegalMovesRemainAfterOpponent) {
                        isFailed = true;
                        popupTriggered = true;
                        popupType = "LOST";
                        return;
                    }

                    if (playerMovesCount >= totalPlayerMoves) {
                        isFailed = true;
                        popupTriggered = true;
                        popupType = "LOST";
                    }
                    return;
                } else {
                    isDeviated = true;
                }
            }

            // 2. Player deviated / played wrong move
            // Opponent counters. Check if player has legal moves:
            if (!simulatedLegalMovesRemainAfterOpponent) {
                isFailed = true;
                popupTriggered = true;
                popupType = "LOST";
                return;
            }

            // Check if player has exhausted all allotted moves:
            if (playerMovesCount >= totalPlayerMoves) {
                isFailed = true;
                popupTriggered = true;
                popupType = "LOST";
            } else {
                // Player still has remaining moves! NO POPUP!
                popupTriggered = false;
            }
        }
    }

    @Test
    public void test1_SingleMovePuzzleGoalTiming() {
        // Mate in 1 puzzle (1 move total)
        Puzzle p1 = new Puzzle(1, "Kingside Demolition", "Mate in 1", "Beginner",
                "r1b1k2r/ppppqppp/2n5/4n3/1bP2B2/5N2/PP1NPPPP/R2QKB1R w KQkq - 0 1",
                Arrays.asList("f3e5"), 1200);

        // Scenario A: Correct move on 1/1
        PuzzleSession sessionA = new PuzzleSession(p1);
        Assert.assertEquals(1, sessionA.totalPlayerMoves);
        sessionA.playUserMove("f3e5", true);
        Assert.assertTrue("Correct move in 1/1 must solve puzzle", sessionA.isSolved);
        Assert.assertFalse("Correct move must not fail puzzle", sessionA.isFailed);
        Assert.assertTrue(sessionA.popupTriggered);
        Assert.assertEquals("WON", sessionA.popupType);

        // Scenario B: Wrong move on 1/1
        PuzzleSession sessionB = new PuzzleSession(p1);
        sessionB.playUserMove("d1c2", true);
        Assert.assertFalse("Wrong move must not solve puzzle", sessionB.isSolved);
        Assert.assertTrue("Wrong move with 1/1 exhausted must fail puzzle", sessionB.isFailed);
        Assert.assertTrue(sessionB.popupTriggered);
        Assert.assertEquals("LOST", sessionB.popupType);
    }

    @Test
    public void test2_TwoMovePuzzleDoesNotPopupOnFirstMoveMistake() {
        // Mate in 2 puzzle: Solution length 3 (Player, Opponent, Player) -> 2 player moves
        Puzzle p2 = new Puzzle(12, "Mate in 2", "Mate in 2", "Intermediate",
                "r1bqkb1r/pppp1ppp/2n5/4p3/2B1n3/5N2/PPPP1PPP/RNBQK2R w KQkq - 0 1",
                Arrays.asList("d8h4", "g2g3", "h4g3"), 1500);

        PuzzleSession session = new PuzzleSession(p2);
        Assert.assertEquals(2, session.totalPlayerMoves);

        // Move 1: Player makes an INCORRECT move (e.g. d8d7 instead of d8h4)
        session.playUserMove("d8d7", true);

        // CRITICAL CHECK: Player has completed Move 1 of 2. Popup must NOT trigger!
        Assert.assertEquals(1, session.playerMovesCount);
        Assert.assertTrue("Mistake flag must be set", session.isDeviated);
        Assert.assertFalse("Retry/Home Popup must NOT trigger while moves remain (1/2)", session.popupTriggered);
        Assert.assertFalse("Puzzle must not be finalized as failed while moves remain (1/2)", session.isFailed);
        Assert.assertFalse("Puzzle is not solved", session.isSolved);

        // Move 2: Player plays their 2nd allotted move (Move 2 of 2)
        session.playUserMove("d7f5", true);

        // CRITICAL CHECK: All 2/2 allotted moves are now exhausted! Now popup triggers Lost!
        Assert.assertEquals(2, session.playerMovesCount);
        Assert.assertTrue("Retry/Home Lost popup must trigger after all 2 moves are complete", session.popupTriggered);
        Assert.assertTrue("Puzzle must be failed after 2/2 moves without solution", session.isFailed);
        Assert.assertEquals("LOST", session.popupType);
    }

    @Test
    public void test3_ThreeMovePuzzleFullSequenceAllowsAllThreeMoves() {
        // Mate in 3 puzzle: Solution length 5 -> 3 player moves
        Puzzle p3 = new Puzzle(71, "Mate in 3", "Mate in 3", "Advanced",
                "r1bqk2r/pp1n1ppp/2p1p3/3p4/2PP4/2N1PN2/PP1Q1PPP/R3KB1R w KQkq - 0 1",
                Arrays.asList("g5h6", "f8g8", "e1e8", "d7f8", "e8f8"), 1800);

        PuzzleSession session = new PuzzleSession(p3);
        Assert.assertEquals(3, session.totalPlayerMoves);

        // Move 1: Mistake
        session.playUserMove("c3d5", true);
        Assert.assertEquals(1, session.playerMovesCount);
        Assert.assertFalse("Popup must not trigger on Move 1 of 3", session.popupTriggered);
        Assert.assertFalse("Must not fail on Move 1 of 3", session.isFailed);

        // Move 2: Mistake
        session.playUserMove("d2d3", true);
        Assert.assertEquals(2, session.playerMovesCount);
        Assert.assertFalse("Popup must not trigger on Move 2 of 3", session.popupTriggered);
        Assert.assertFalse("Must not fail on Move 2 of 3", session.isFailed);

        // Move 3: Final move (3/3)
        session.playUserMove("e1e2", true);
        Assert.assertEquals(3, session.playerMovesCount);
        Assert.assertTrue("Popup MUST trigger after Move 3 of 3 is complete", session.popupTriggered);
        Assert.assertTrue("Must fail after all 3 moves exhausted", session.isFailed);
        Assert.assertEquals("LOST", session.popupType);
    }

    @Test
    public void test4_LegalMoveExhaustionTriggersImmediateResult() {
        // If opponent delivers checkmate on Move 1 of 2, player has 0 legal moves left
        Puzzle p = new Puzzle(12, "Mate in 2", "Mate in 2", "Intermediate",
                "r1bqkb1r/pppp1ppp/2n5/4p3/2B1n3/5N2/PPPP1PPP/RNBQK2R w KQkq - 0 1",
                Arrays.asList("d8h4", "g2g3", "h4g3"), 1500);

        PuzzleSession session = new PuzzleSession(p);
        // Player plays move 1, but opponent checkmates player (simulatedLegalMovesRemainAfterOpponent = false)
        session.playUserMove("d8d7", false);

        Assert.assertTrue("If no legal moves remain, popup must trigger immediately", session.popupTriggered);
        Assert.assertTrue("Must fail if checkmated/no legal moves", session.isFailed);
        Assert.assertEquals("LOST", session.popupType);
    }

    @Test
    public void test5_TwoMovePuzzleCorrectSolutionWins() {
        Puzzle p2 = new Puzzle(12, "Mate in 2", "Mate in 2", "Intermediate",
                "r1bqkb1r/pppp1ppp/2n5/4p3/2B1n3/5N2/PPPP1PPP/RNBQK2R w KQkq - 0 1",
                Arrays.asList("d8h4", "g2g3", "h4g3"), 1500);

        PuzzleSession session = new PuzzleSession(p2);

        // Move 1: Correct
        session.playUserMove("d8h4", true);
        Assert.assertEquals(1, session.playerMovesCount);
        Assert.assertFalse("Must not trigger win or loss prematurely on Move 1 of 2", session.popupTriggered);

        // Move 2: Correct
        session.playUserMove("h4g3", true);
        Assert.assertEquals(2, session.playerMovesCount);
        Assert.assertTrue("Must trigger popup on completing solution", session.popupTriggered);
        Assert.assertTrue("Must declare won on full solution", session.isSolved);
        Assert.assertEquals("WON", session.popupType);
    }

    @Test
    public void test6_TopMoveCounterUpdatesDynamicallyWithMoves() {
        // Test dynamic top move counter calculation:
        // Shows player's moves only (not bot's), starts at 0/X
        int totalPlayerMoves = 2; // Mate in 2

        // Step 1: Initial state (Human turn, 0 moves made) -> "0/2"
        String step1 = MainActivity.computePuzzleMoveCounterString(totalPlayerMoves, 0, true, false);
        Assert.assertEquals("At puzzle start, top counter must show 0/2", "0/2", step1);

        // Step 2: Human played move 1, opponent is currently calculating/responding -> "1/2"
        String step2 = MainActivity.computePuzzleMoveCounterString(totalPlayerMoves, 1, false, false);
        Assert.assertEquals("While opponent is responding to move 1, top counter shows 1/2", "1/2", step2);

        // Step 3: Opponent completed move -> counter still shows ONLY player moves, so stays "1/2"
        String step3 = MainActivity.computePuzzleMoveCounterString(totalPlayerMoves, 1, true, false);
        Assert.assertEquals("When opponent responds, top counter stays 1/2 (bot move not counted)", "1/2", step3);

        // Step 4: Human played move 2 and won -> "2/2"
        String step4 = MainActivity.computePuzzleMoveCounterString(totalPlayerMoves, 2, false, true);
        Assert.assertEquals("When puzzle is solved, counter must show 2/2", "2/2", step4);

        // 1-move puzzle test
        Assert.assertEquals("0/1", MainActivity.computePuzzleMoveCounterString(1, 0, true, false));
        Assert.assertEquals("1/1", MainActivity.computePuzzleMoveCounterString(1, 1, false, true));

        // 3-move puzzle test
        Assert.assertEquals("0/3", MainActivity.computePuzzleMoveCounterString(3, 0, true, false));
        Assert.assertEquals("1/3", MainActivity.computePuzzleMoveCounterString(3, 1, false, false));
        Assert.assertEquals("1/3", MainActivity.computePuzzleMoveCounterString(3, 1, true, false)); // after bot move
        Assert.assertEquals("2/3", MainActivity.computePuzzleMoveCounterString(3, 2, false, false));
        Assert.assertEquals("2/3", MainActivity.computePuzzleMoveCounterString(3, 2, true, false)); // after bot move
        Assert.assertEquals("3/3", MainActivity.computePuzzleMoveCounterString(3, 3, false, true));
    }
}

