package com.ruplebs.chass.io;

import org.junit.Test;
import static org.junit.Assert.*;

import java.util.List;

public class ChessTest {

    @Test
    public void testInitialPositionLegalMoves() {
        ChessGame game = new ChessGame();
        assertEquals(20, game.legalMoveCount());
        assertFalse(game.isGameOver());
        assertFalse(game.isCheck());
        assertEquals(ChessGame.Side.WHITE, game.sideToMove());
    }

    @Test
    public void testPawnMovesAndHistory() {
        ChessGame game = new ChessGame();
        // 1. e4
        ChessGame.MoveEvent e1 = game.tryUciMove("e2e4");
        assertNotNull(e1);
        assertEquals(ChessGame.MoveEvent.NORMAL, e1);
        assertEquals(ChessGame.Side.BLACK, game.sideToMove());
        assertEquals(1, game.getHistory().size());
        assertEquals("e4", game.getHistory().get(0).san);

        // 1... e5
        ChessGame.MoveEvent e2 = game.tryUciMove("e7e5");
        assertNotNull(e2);
        assertEquals("e5", game.getHistory().get(1).san);
    }

    @Test
    public void testScholarsMate() {
        ChessGame game = new ChessGame();
        // 1. e4 e5
        game.tryUciMove("e2e4");
        game.tryUciMove("e7e5");
        // 2. Qh5 Nc6
        game.tryUciMove("d1h5");
        game.tryUciMove("b8c6");
        // 3. Bc4 Nf6
        game.tryUciMove("f1c4");
        game.tryUciMove("g8f6");
        // 4. Qxf7#
        ChessGame.MoveEvent event = game.tryUciMove("h5f7");
        assertEquals(ChessGame.MoveEvent.CHECKMATE, event);
        assertTrue(game.isGameOver());
        assertEquals(ChessGame.Outcome.WHITE_WINS, game.getOutcome());
        assertTrue(game.getHistory().get(6).san.endsWith("#"));
    }

    @Test
    public void testCastlingKingside() {
        ChessGame game = new ChessGame();
        game.tryUciMove("e2e4");
        game.tryUciMove("e7e5");
        game.tryUciMove("g1f3");
        game.tryUciMove("b8c6");
        game.tryUciMove("f1c4");
        game.tryUciMove("f8c5");
        // White castles: e1g1
        ChessGame.MoveEvent event = game.tryUciMove("e1g1");
        assertNotNull(event);
        assertEquals(ChessGame.MoveEvent.CASTLE, event);
        assertEquals('K', game.pieceAt(ChessGame.parse("g1")));
        assertEquals('R', game.pieceAt(ChessGame.parse("f1")));
        assertEquals(ChessGame.EMPTY, game.pieceAt(ChessGame.parse("e1")));
        assertEquals(ChessGame.EMPTY, game.pieceAt(ChessGame.parse("h1")));
    }

    @Test
    public void testUndo() {
        ChessGame game = new ChessGame();
        game.tryUciMove("e2e4");
        assertEquals(1, game.getHistory().size());
        assertTrue(game.undo());
        assertEquals(0, game.getHistory().size());
        assertEquals(ChessGame.Side.WHITE, game.sideToMove());
        assertEquals('P', game.pieceAt(ChessGame.parse("e2")));
        assertEquals(ChessGame.EMPTY, game.pieceAt(ChessGame.parse("e4")));
    }

    @Test
    public void testEngineProducesLegalMovesAcrossEloLevels() {
        ChessGame game = new ChessGame();
        game.tryUciMove("e2e4");
        game.tryUciMove("e7e5");

        int[] elos = {0, 300, 750, 1200, 1600, 2100};
        for (int elo : elos) {
            long start = System.currentTimeMillis();
            String uci = ChessEngine.computeBestMove(game, elo);
            long elapsed = System.currentTimeMillis() - start;
            assertNotNull("Move should not be null for Elo " + elo, uci);
            assertTrue("Move " + uci + " must be legal for Elo " + elo, game.legalMovesUci().contains(uci));
            assertTrue("Engine should compute under 2000ms (took " + elapsed + "ms)", elapsed < 2000);
        }
    }

    @Test
    public void testResignWhite() {
        ChessGame game = new ChessGame();
        assertFalse(game.isGameOver());
        game.resign(ChessGame.Side.WHITE);
        assertTrue(game.isGameOver());
        assertTrue(game.isResigned());
        assertEquals(ChessGame.Side.WHITE, game.getResignedSide());
        assertEquals(ChessGame.Outcome.BLACK_WINS, game.getOutcome());
        assertEquals("White resigned — Black wins!", game.describePosition());
    }

    @Test
    public void testResignBlack() {
        ChessGame game = new ChessGame();
        game.tryUciMove("e2e4");
        game.resign(ChessGame.Side.BLACK);
        assertTrue(game.isGameOver());
        assertTrue(game.isResigned());
        assertEquals(ChessGame.Side.BLACK, game.getResignedSide());
        assertEquals(ChessGame.Outcome.WHITE_WINS, game.getOutcome());
        assertEquals("Black resigned — White wins!", game.describePosition());
    }

    @Test
    public void testElo100Increments() {
        // Test all 21 steps from 100 to 2100 in 100 increments
        for (int step = 0; step <= 20; step++) {
            int expectedElo = 100 + step * 100;
            assertEquals(expectedElo, MainActivity.progressToElo(step));
            assertEquals(step, MainActivity.eloToProgress(expectedElo));
        }

        // Test boundary clamping
        assertEquals(100, MainActivity.progressToElo(-5));
        assertEquals(2100, MainActivity.progressToElo(99));
        assertEquals(0, MainActivity.eloToProgress(0));
        assertEquals(0, MainActivity.eloToProgress(50));
        assertEquals(20, MainActivity.eloToProgress(2500));

        // Test rounding of intermediate values
        assertEquals(1400, MainActivity.progressToElo(MainActivity.eloToProgress(1430)));
        assertEquals(1500, MainActivity.progressToElo(MainActivity.eloToProgress(1460)));
    }
}
