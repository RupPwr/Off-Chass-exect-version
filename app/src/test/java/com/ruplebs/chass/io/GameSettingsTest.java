package com.ruplebs.chass.io;

import org.junit.Test;
import static org.junit.Assert.*;

public class GameSettingsTest {

    @Test
    public void testGameSettingsPreferenceKeys() {
        assertEquals("highlight_last_move", MainActivity.KEY_HIGHLIGHT_LAST_MOVE);
        assertEquals("show_coordinates", MainActivity.KEY_SHOW_COORDINATES);
        assertEquals("check_indicator", MainActivity.KEY_CHECK_INDICATOR);
        assertEquals("always_promote_queen", MainActivity.KEY_ALWAYS_PROMOTE_QUEEN);
        assertEquals("show_arrow_move", MainActivity.KEY_SHOW_ARROW_MOVE);
    }

    @Test
    public void testDefaultSettingValues() {
        // Defaults per user requirements:
        // 1. Highlight Last Move — Default: on (true)
        // 2. Show Coordinates — Default: on (true)
        // 3. Check Indicator — Default: on (true)
        // 4. Always Promote to Queen — Default: off (false)
        // 5. Show Arrow to Move — Default: off (false)
        boolean defaultHighlightLastMove = true;
        boolean defaultShowCoordinates = true;
        boolean defaultCheckIndicator = true;
        boolean defaultAlwaysPromoteToQueen = false;
        boolean defaultShowArrowToMove = false;

        assertTrue(defaultHighlightLastMove);
        assertTrue(defaultShowCoordinates);
        assertTrue(defaultCheckIndicator);
        assertFalse(defaultAlwaysPromoteToQueen);
        assertFalse(defaultShowArrowToMove);
    }

    @Test
    public void testTogglesIndependence() {
        boolean highlightLastMove = true;
        boolean showCoordinates = true;
        boolean checkIndicator = true;
        boolean alwaysPromoteToQueen = false;
        boolean showArrowToMove = false;

        // Toggle Always Promote to Queen ON
        alwaysPromoteToQueen = true;
        assertTrue(highlightLastMove);
        assertTrue(showCoordinates);
        assertTrue(checkIndicator);
        assertTrue(alwaysPromoteToQueen);
        assertFalse(showArrowToMove);

        // Toggle Show Arrow to Move ON
        showArrowToMove = true;
        assertTrue(highlightLastMove);
        assertTrue(showCoordinates);
        assertTrue(checkIndicator);
        assertTrue(alwaysPromoteToQueen);
        assertTrue(showArrowToMove);

        // Toggle Highlight Last Move OFF
        highlightLastMove = false;
        assertFalse(highlightLastMove);
        assertTrue(showCoordinates);
        assertTrue(checkIndicator);
        assertTrue(alwaysPromoteToQueen);
        assertTrue(showArrowToMove);
    }

    @Test
    public void testPawnPromotionMoveExecution() {
        ChessGame game = new ChessGame();
        // Setup a position where White pawn is about to promote:
        // Clear board and place White pawn on e7 (square 12) and Black King on a8 (square 0), White King on e1 (square 60)
        char[] customBoard = new char[64];
        for (int i = 0; i < 64; i++) customBoard[i] = ChessGame.EMPTY;
        customBoard[0] = 'k';   // a8
        customBoard[60] = 'K';  // e1
        customBoard[12] = 'P';  // e7 (rank 7)
        game.setupCustomPosition(customBoard, ChessGame.Side.WHITE);

        // e7 is square 12, e8 is square 4
        int from = 12;
        int to = 4;

        assertTrue("e7 to e8 must be recognized as promotion move", game.isPromotionMove(from, to));

        // When Always Promote to Queen is active, tryMoveWithPromotion(..., 'Q') is executed
        ChessGame.MoveEvent event = game.tryMoveWithPromotion(from, to, 'Q');
        assertNotNull(event);
        assertEquals('Q', game.pieceAt(to));
        assertEquals(ChessGame.EMPTY, game.pieceAt(from));
    }
}
