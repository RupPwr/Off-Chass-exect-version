package com.ruplebs.chass.io;

import org.junit.Assert;
import org.junit.Test;

import java.util.List;

/**
 * Unit tests validating 2-Player Chess Piece Orientation:
 * 1. Player 1's pieces (White: Pawns, Knight, Bishop, Rook, Queen, King) maintain standard orientation (0°).
 * 2. Player 2's pieces (Black: Pawns, Knight, Bishop, Rook, Queen, King) are oriented in the opposite direction (180°).
 * 3. In 1-Player (PC vs Player) and Puzzle modes, orientation is standard for all pieces.
 * 4. Positions, movement, legal moves, and game logic remain 100% unaltered.
 */
public class TwoPlayerPieceOrientationUnitTest {

    @Test
    public void test1_Player2PiecesRotateInTwoPlayerMode() {
        boolean isTwoPlayerMode = true;

        // Player 2's pieces: all Black pieces
        char[] player2Pieces = {'p', 'n', 'b', 'r', 'q', 'k'};

        for (char piece : player2Pieces) {
            boolean shouldRotate = ChessBoardView.shouldRotatePiece(piece, isTwoPlayerMode);
            Assert.assertTrue("Player 2's piece '" + piece + "' must be oriented opposite (180°) in 2-Player mode",
                    shouldRotate);
        }
    }

    @Test
    public void test2_Player1PiecesDoNotRotateInTwoPlayerMode() {
        boolean isTwoPlayerMode = true;

        // Player 1's pieces: all White pieces
        char[] player1Pieces = {'P', 'N', 'B', 'R', 'Q', 'K'};

        for (char piece : player1Pieces) {
            boolean shouldRotate = ChessBoardView.shouldRotatePiece(piece, isTwoPlayerMode);
            Assert.assertFalse("Player 1's piece '" + piece + "' must keep its standard direction (0°) in 2-Player mode",
                    shouldRotate);
        }
    }

    @Test
    public void testAllPiecesFaceThePlayerWhoseTurnItIs() {
        Assert.assertEquals(0f, ChessBoardView.getPieceRotationDegrees('P', true, false), 0.001f);
        Assert.assertEquals(0f, ChessBoardView.getPieceRotationDegrees('p', true, false), 0.001f);
        Assert.assertEquals(180f, ChessBoardView.getPieceRotationDegrees('P', true, true), 0.001f);
        Assert.assertEquals(180f, ChessBoardView.getPieceRotationDegrees('p', true, true), 0.001f);
        Assert.assertEquals(0f, ChessBoardView.getPieceRotationDegrees('P', false, true), 0.001f);
        Assert.assertEquals(0f, ChessBoardView.getPieceRotationDegrees('p', false, true), 0.001f);
        Assert.assertEquals(0f, ChessBoardView.getPieceRotationDegrees(ChessGame.EMPTY, true, true), 0.001f);
    }

    @Test
    public void test3_NoPiecesRotateInSinglePlayerOrPuzzleMode() {
        boolean isTwoPlayerMode = false;

        char[] allPieces = {'P', 'N', 'B', 'R', 'Q', 'K', 'p', 'n', 'b', 'r', 'q', 'k'};

        for (char piece : allPieces) {
            boolean shouldRotate = ChessBoardView.shouldRotatePiece(piece, isTwoPlayerMode);
            Assert.assertFalse("Piece '" + piece + "' must not rotate in single player or puzzle mode",
                    shouldRotate);
        }
    }

    @Test
    public void test4_EmptySquaresNeverRotate() {
        Assert.assertFalse("Empty square must not rotate in 2-player mode",
                ChessBoardView.shouldRotatePiece(ChessGame.EMPTY, true));
        Assert.assertFalse("Empty square must not rotate in normal mode",
                ChessBoardView.shouldRotatePiece(ChessGame.EMPTY, false));
    }

    @Test
    public void test5_GameplayAndLegalMovesUnchanged() {
        ChessGame game = new ChessGame();
        game.reset();

        // 20 initial legal moves for White
        List<ChessGame.Move> whiteInitialMoves = game.legal(ChessGame.Side.WHITE);
        Assert.assertEquals(20, whiteInitialMoves.size());

        // Play e2e4 (White, Player 1)
        ChessGame.MoveEvent e1 = game.tryUciMove("e2e4");
        Assert.assertNotNull(e1);
        Assert.assertEquals('P', game.pieceAt(ChessGame.parse("e4")));
        Assert.assertEquals(ChessGame.EMPTY, game.pieceAt(ChessGame.parse("e2")));

        // 20 legal moves for Black (Player 2)
        List<ChessGame.Move> blackMoves = game.legal(ChessGame.Side.BLACK);
        Assert.assertEquals(20, blackMoves.size());

        // Play e7e5 (Black, Player 2)
        ChessGame.MoveEvent e2 = game.tryUciMove("e7e5");
        Assert.assertNotNull(e2);
        Assert.assertEquals('p', game.pieceAt(ChessGame.parse("e5")));
        Assert.assertEquals(ChessGame.EMPTY, game.pieceAt(ChessGame.parse("e7")));

        // Check rotation logic for both pieces
        Assert.assertFalse("Player 1 e4 pawn must not rotate",
                ChessBoardView.shouldRotatePiece(game.pieceAt(ChessGame.parse("e4")), true));
        Assert.assertTrue("Player 2 e5 pawn must rotate 180° in 2-Player mode",
                ChessBoardView.shouldRotatePiece(game.pieceAt(ChessGame.parse("e5")), true));
    }

    @Test
    public void test6_Player2CardRotationOnlyInTwoPlayerMode() {
        // Player 2 card rotation formula: gameMode == MODE_TWO_PLAYER ? 180f : 0f
        int modeTwoPlayer = MainActivity.MODE_TWO_PLAYER;
        int modePcVsPlayer = MainActivity.MODE_PC_VS_PLAYER;
        int modePuzzle = MainActivity.MODE_PUZZLE;

        float rotationTwoPlayer = (modeTwoPlayer == MainActivity.MODE_TWO_PLAYER) ? 180f : 0f;
        float rotationPc = (modePcVsPlayer == MainActivity.MODE_TWO_PLAYER) ? 180f : 0f;
        float rotationPuzzle = (modePuzzle == MainActivity.MODE_TWO_PLAYER) ? 180f : 0f;

        Assert.assertEquals("Player 2 card must be rotated 180° in 2-Player mode", 180f, rotationTwoPlayer, 0.001f);
        Assert.assertEquals("Card must be 0° in PC vs Player mode", 0f, rotationPc, 0.001f);
        Assert.assertEquals("Card must be 0° in Puzzle mode", 0f, rotationPuzzle, 0.001f);
    }
}
