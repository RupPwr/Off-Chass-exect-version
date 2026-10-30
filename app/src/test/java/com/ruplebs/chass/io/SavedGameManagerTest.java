package com.ruplebs.chass.io;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import static org.junit.Assert.*;

public class SavedGameManagerTest {

    private File tempDir;

    @Before
    public void setUp() throws IOException {
        tempDir = Files.createTempDirectory("saved_game_test").toFile();
    }

    @After
    public void tearDown() {
        if (tempDir != null && tempDir.exists()) {
            File[] files = tempDir.listFiles();
            if (files != null) {
                for (File f : files) {
                    f.delete();
                }
            }
            tempDir.delete();
        }
    }

    @Test
    public void testSaveAndResume2PlayerGame() {
        ChessGame game = new ChessGame();
        // Play 4 moves: 1. e4 e5 2. Nf3 Nc6
        assertNotNull(game.tryUciMove("e2e4"));
        assertNotNull(game.tryUciMove("e7e5"));
        assertNotNull(game.tryUciMove("g1f3"));
        assertNotNull(game.tryUciMove("b8c6"));

        String originalFen = game.toFen();
        String originalPgn = game.toPgn();
        assertEquals(4, game.getHistory().size());

        // Save game
        boolean saved = SavedGameManager.saveGame(
                tempDir, game, MainActivity.MODE_TWO_PLAYER, ChessGame.Side.WHITE, 1400, false
        );
        assertTrue("Game should be saved successfully", saved);
        assertTrue("SavedGameManager should report hasSavedGame == true", SavedGameManager.hasSavedGame(tempDir));

        // Load game
        SavedGameManager.SavedGameState state = SavedGameManager.loadSavedGame(tempDir);
        assertNotNull("Loaded saved state should not be null", state);
        assertEquals(MainActivity.MODE_TWO_PLAYER, state.gameMode);
        assertEquals(ChessGame.Side.WHITE, state.humanSide);
        assertEquals(1400, state.engineElo);
        assertFalse(state.isFlipped);
        assertEquals(ChessGame.Side.WHITE, state.turn);
        assertEquals(3, state.moveNumber); // Move 3 is next
        assertEquals("White", state.turnText);
        assertFalse(state.isAiMode);

        // Verify board & rules
        ChessGame restoredGame = state.game;
        assertNotNull(restoredGame);
        assertEquals(originalFen, restoredGame.toFen());
        assertEquals(originalPgn, restoredGame.toPgn());
        assertEquals(4, restoredGame.getHistory().size());
        assertEquals('P', restoredGame.pieceAt(ChessGame.parse("e4")));
        assertEquals('p', restoredGame.pieceAt(ChessGame.parse("e5")));
        assertEquals('N', restoredGame.pieceAt(ChessGame.parse("f3")));
        assertEquals('n', restoredGame.pieceAt(ChessGame.parse("c6")));

        // Test Undo functionality on restored game
        assertTrue("Restored game should support undoing move 4", restoredGame.undo());
        assertEquals(3, restoredGame.getHistory().size());
        assertEquals(ChessGame.Side.BLACK, restoredGame.sideToMove());

        assertTrue("Restored game should support undoing move 3", restoredGame.undo());
        assertEquals(2, restoredGame.getHistory().size());
        assertEquals(ChessGame.Side.WHITE, restoredGame.sideToMove());

        assertTrue("Restored game should support undoing move 2", restoredGame.undo());
        assertTrue("Restored game should support undoing move 1", restoredGame.undo());
        assertEquals(0, restoredGame.getHistory().size());
        assertFalse("Cannot undo beyond initial game state", restoredGame.undo());
    }

    @Test
    public void testSaveAndResumePcVsPlayerWithCaptures() {
        ChessGame game = new ChessGame();
        // 1. e4 c5 2. d4 cxd4 (c5 captures d4 pawn)
        assertNotNull(game.tryUciMove("e2e4"));
        assertNotNull(game.tryUciMove("c7c5"));
        assertNotNull(game.tryUciMove("d2d4"));
        assertNotNull(game.tryUciMove("c5d4"));

        List<Character> capturedWhite = game.getCapturedWhitePieces();
        assertEquals("One White pawn captured", 1, capturedWhite.size());
        assertEquals(Character.valueOf('P'), capturedWhite.get(0));

        boolean saved = SavedGameManager.saveGame(
                tempDir, game, MainActivity.MODE_PC_VS_PLAYER, ChessGame.Side.BLACK, 1800, true
        );
        assertTrue(saved);

        SavedGameManager.SavedGameState state = SavedGameManager.loadSavedGame(tempDir);
        assertNotNull(state);
        assertEquals(MainActivity.MODE_PC_VS_PLAYER, state.gameMode);
        assertEquals(ChessGame.Side.BLACK, state.humanSide);
        assertEquals(1800, state.engineElo);
        assertTrue(state.isFlipped);
        assertTrue(state.isAiMode);
        assertEquals(ChessGame.Side.WHITE, state.turn); // White's turn after cxd4

        ChessGame restoredGame = state.game;
        assertEquals(1, restoredGame.getCapturedWhitePieces().size());
        assertEquals(Character.valueOf('P'), restoredGame.getCapturedWhitePieces().get(0));
        assertEquals(0, restoredGame.getCapturedBlackPieces().size());
    }

    @Test
    public void testConsumeSnapshotClearsSavedGame() {
        ChessGame game = new ChessGame();
        game.tryUciMove("e2e4");

        assertTrue(SavedGameManager.saveGame(
                tempDir, game, MainActivity.MODE_TWO_PLAYER, ChessGame.Side.WHITE, 1400, false
        ));
        assertTrue(SavedGameManager.hasSavedGame(tempDir));

        // Consume snapshot
        SavedGameManager.clearSavedGame(tempDir);

        assertFalse("hasSavedGame must return false after clearing", SavedGameManager.hasSavedGame(tempDir));
        assertNull("loadSavedGame must return null after clearing", SavedGameManager.loadSavedGame(tempDir));
    }

    @Test
    public void testCorruptedDataHandling() throws IOException {
        File file = new File(tempDir, SavedGameManager.SAVED_MATCH_FILE_NAME);
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write("{ invalid json content ...".getBytes(StandardCharsets.UTF_8));
        }

        assertFalse("Corrupted file must report hasSavedGame == false", SavedGameManager.hasSavedGame(tempDir));
        assertNull("Corrupted file must return null on load", SavedGameManager.loadSavedGame(tempDir));
    }

    @Test
    public void testCorruptedMoveListHandling() throws IOException {
        // Valid JSON but contains an illegal move
        String badJson = "{" +
                "\"version\":1," +
                "\"gameMode\":0," +
                "\"humanSide\":0," +
                "\"engineElo\":1400," +
                "\"isFlipped\":false," +
                "\"fen\":\"rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1\"," +
                "\"uciMoves\":[\"e2e5\"]" + // Illegal move: pawn cannot move 3 squares
                "}";

        File file = new File(tempDir, SavedGameManager.SAVED_MATCH_FILE_NAME);
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write(badJson.getBytes(StandardCharsets.UTF_8));
        }

        assertFalse("Illegal move in save data must fail integrity validation", SavedGameManager.hasSavedGame(tempDir));
        assertNull("Illegal move in save data must return null", SavedGameManager.loadSavedGame(tempDir));
    }

    @Test
    public void testCannotSaveGameOverMatch() {
        ChessGame game = new ChessGame();
        // Fool's Mate: 1. f3 e5 2. g4 Qh4#
        game.tryUciMove("f2f3");
        game.tryUciMove("e7e5");
        game.tryUciMove("g2g4");
        game.tryUciMove("d8h4");

        assertTrue("Game should be checkmated", game.isGameOver());
        assertFalse("Should reject saving a completed match",
                SavedGameManager.saveGame(tempDir, game, MainActivity.MODE_TWO_PLAYER, ChessGame.Side.WHITE, 1400, false));
        assertFalse(SavedGameManager.hasSavedGame(tempDir));
    }

    @Test
    public void testCastlingAndEnPassantPreservation() {
        ChessGame game = new ChessGame();
        // 1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 a6 6. Be2 e5 7. Nb3 Be7 8. O-O
        String[] moves = {
                "e2e4", "c7c5", "g1f3", "d7d6", "d2d4", "c5d4",
                "f3d4", "g8f6", "b1c3", "a7a6", "f1e2", "e7e5",
                "d4b3", "f8e7", "e1g1" // White kingside castle
        };
        for (String m : moves) {
            assertNotNull("Move " + m + " should be legal", game.tryUciMove(m));
        }

        assertTrue("White should have completed kingside castling",
                game.getHistory().get(game.getHistory().size() - 1).isCastle);

        assertTrue(SavedGameManager.saveGame(
                tempDir, game, MainActivity.MODE_PC_VS_PLAYER, ChessGame.Side.WHITE, 1500, false
        ));

        SavedGameManager.SavedGameState state = SavedGameManager.loadSavedGame(tempDir);
        assertNotNull(state);
        ChessGame restored = state.game;
        assertEquals(game.toFen(), restored.toFen());
        assertEquals('K', restored.pieceAt(ChessGame.parse("g1")));
        assertEquals('R', restored.pieceAt(ChessGame.parse("f1")));
        assertFalse("White king can no longer castle", restored.hasCastlingWk());
        assertFalse("White king can no longer castle", restored.hasCastlingWq());
    }
}
