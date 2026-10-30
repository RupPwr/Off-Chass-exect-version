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
        // Test all steps from 100 to 2100 in 100 increments (20 steps)
        for (int step = 0; step <= MainActivity.ELO_STEPS_COUNT; step++) {
            int expectedElo = MainActivity.MIN_ELO + step * MainActivity.ELO_STEP;
            assertEquals(expectedElo, MainActivity.progressToElo(step));
            assertEquals(step, MainActivity.eloToProgress(expectedElo));
        }

        // Test boundary clamping
        assertEquals(100, MainActivity.progressToElo(-5));
        assertEquals(2100, MainActivity.progressToElo(99));
        assertEquals(0, MainActivity.eloToProgress(0));
        assertEquals(1, MainActivity.eloToProgress(200));
        assertEquals(MainActivity.ELO_STEPS_COUNT, MainActivity.eloToProgress(2500));

        // Test rounding of intermediate values
        assertEquals(1400, MainActivity.progressToElo(MainActivity.eloToProgress(1430)));
        assertEquals(1500, MainActivity.progressToElo(MainActivity.eloToProgress(1460)));
    }

    @Test
    public void testCapturedPiecesTrackingAndSynchronization() {
        ChessGame game = new ChessGame();
        assertTrue(game.getCapturedWhitePieces().isEmpty());
        assertTrue(game.getCapturedBlackPieces().isEmpty());

        // 1. e4 d5
        game.tryUciMove("e2e4");
        game.tryUciMove("d7d5");
        // 2. exd5 (White captures black pawn)
        game.tryUciMove("e4d5");

        // White has captured 1 Black pawn ('p')
        List<Character> capturedBlack = game.getCapturedBlackPieces();
        assertEquals(1, capturedBlack.size());
        assertEquals(Character.valueOf('p'), capturedBlack.get(0));
        assertTrue(game.getCapturedWhitePieces().isEmpty());

        // 2... Qxd5 (Black captures white pawn)
        game.tryUciMove("d8d5");

        // Black has captured 1 White pawn ('P')
        List<Character> capturedWhite = game.getCapturedWhitePieces();
        assertEquals(1, capturedWhite.size());
        assertEquals(Character.valueOf('P'), capturedWhite.get(0));

        // Test game reset clears captured pieces
        game.reset();
        assertTrue(game.getCapturedWhitePieces().isEmpty());
        assertTrue(game.getCapturedBlackPieces().isEmpty());
    }

    @Test
    public void testPieceDrawableResMapping() {
        assertEquals(R.drawable.neo_wp, MainActivity.getPieceDrawableRes('P'));
        assertEquals(R.drawable.neo_bp, MainActivity.getPieceDrawableRes('p'));
        assertEquals(R.drawable.neo_wn, MainActivity.getPieceDrawableRes('N'));
        assertEquals(R.drawable.neo_bn, MainActivity.getPieceDrawableRes('n'));
        assertEquals(R.drawable.neo_wb, MainActivity.getPieceDrawableRes('B'));
        assertEquals(R.drawable.neo_bb, MainActivity.getPieceDrawableRes('b'));
        assertEquals(R.drawable.neo_wr, MainActivity.getPieceDrawableRes('R'));
        assertEquals(R.drawable.neo_br, MainActivity.getPieceDrawableRes('r'));
        assertEquals(R.drawable.neo_wq, MainActivity.getPieceDrawableRes('Q'));
        assertEquals(R.drawable.neo_bq, MainActivity.getPieceDrawableRes('q'));
        assertEquals(R.drawable.neo_wk, MainActivity.getPieceDrawableRes('K'));
        assertEquals(R.drawable.neo_bk, MainActivity.getPieceDrawableRes('k'));
        assertEquals(0, MainActivity.getPieceDrawableRes('x'));
    }

    @Test
    public void testCaptureDetectionAndPieceTargeting() {
        ChessGame game = new ChessGame();
        // 1. e4 d5
        int e2 = ChessGame.parse("e2");
        int e4 = ChessGame.parse("e4");
        // Non-capture move
        assertEquals(ChessGame.EMPTY, game.getCapturedPieceForMove(e2, e4));
        assertEquals(-1, game.getCapturedSquareForMove(e2, e4));
        game.tryUciMove("e2e4");

        int d7 = ChessGame.parse("d7");
        int d5 = ChessGame.parse("d5");
        game.tryUciMove("d7d5");

        // 2. White Pawn captures Black pawn: e4 -> d5
        assertEquals('p', game.getCapturedPieceForMove(e4, d5));
        assertEquals(d5, game.getCapturedSquareForMove(e4, d5));
        game.tryUciMove("e4d5");

        // 2... Black Queen captures White pawn: d8 -> d5
        int d8 = ChessGame.parse("d8");
        assertEquals('P', game.getCapturedPieceForMove(d8, d5));
        assertEquals(d5, game.getCapturedSquareForMove(d8, d5));
        game.tryUciMove("d8d5");

        // 3. Nc3 (White Knight develops to attack queen)
        int b1 = ChessGame.parse("b1");
        int c3 = ChessGame.parse("c3");
        game.tryUciMove("b1c3");

        // 3... Qe5+ (Black Queen checks)
        int e5 = ChessGame.parse("e5");
        game.tryUciMove("d5e5");

        // 4. Be2 (White Bishop develops)
        int f1 = ChessGame.parse("f1");
        int e2sq = ChessGame.parse("e2");
        game.tryUciMove("f1e2");

        // 4... Nf6
        game.tryUciMove("g8f6");

        // 5. Nf3 (White Knight attacks Queen)
        int g1 = ChessGame.parse("g1");
        int f3 = ChessGame.parse("f3");
        game.tryUciMove("g1f3");

        // 5... Qa5
        int a5 = ChessGame.parse("a5");
        game.tryUciMove("e5a5");

        // 6. d4
        game.tryUciMove("d2d4");
        // 6... Bg4
        int c8 = ChessGame.parse("c8");
        int g4 = ChessGame.parse("g4");
        game.tryUciMove("c8g4");

        // White Knight captures Bishop at g4 (Knight capture)
        assertEquals('b', game.getCapturedPieceForMove(f3, g4));
        assertEquals(g4, game.getCapturedSquareForMove(f3, g4));
    }

    @Test
    public void testEnPassantCaptureDetection() {
        ChessGame game = new ChessGame();
        // 1. e4 a6 2. e5 d5
        game.tryUciMove("e2e4");
        game.tryUciMove("a7a6");
        game.tryUciMove("e4e5");
        game.tryUciMove("d7d5");

        // En passant square is d6. Captured pawn is at d5.
        int e5 = ChessGame.parse("e5");
        int d6 = ChessGame.parse("d6");
        int d5 = ChessGame.parse("d5");

        assertEquals('p', game.getCapturedPieceForMove(e5, d6));
        assertEquals(d5, game.getCapturedSquareForMove(e5, d6));
    }
}
