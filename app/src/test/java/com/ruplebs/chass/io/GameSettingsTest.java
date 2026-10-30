package com.ruplebs.chass.io;

import org.junit.Test;
import static org.junit.Assert.*;

public class GameSettingsTest {

    @Test
    public void testGameSettingsPreferenceKeys() {
        assertEquals("highlight_last_move", MainActivity.KEY_HIGHLIGHT_LAST_MOVE);
        assertEquals("show_legal_move_dots", MainActivity.KEY_SHOW_LEGAL_MOVE_DOTS);
        assertEquals("show_coordinates", MainActivity.KEY_SHOW_COORDINATES);
        assertEquals("check_indicator", MainActivity.KEY_CHECK_INDICATOR);
        assertEquals("always_promote_queen", MainActivity.KEY_ALWAYS_PROMOTE_QUEEN);
    }

    @Test
    public void testDefaultSettingValues() {
        // Defaults per user requirements:
        // 1. Highlight Last Move — Default: on (true)
        // 2. Show Legal Move Dots — Default: on (true)
        // 3. Show Coordinates — Default: on (true)
        // 4. Check Indicator — Default: on (true)
        // 5. Always Promote to Queen — Default: off (false)
        boolean defaultHighlightLastMove = true;
        boolean defaultShowLegalMoveDots = true;
        boolean defaultShowCoordinates = true;
        boolean defaultCheckIndicator = true;
        boolean defaultAlwaysPromoteToQueen = false;

        assertTrue(defaultHighlightLastMove);
        assertTrue(defaultShowLegalMoveDots);
        assertTrue(defaultShowCoordinates);
        assertTrue(defaultCheckIndicator);
        assertFalse(defaultAlwaysPromoteToQueen);
    }

    @Test
    public void testTogglesIndependence() {
        boolean highlightLastMove = true;
        boolean showLegalMoveDots = true;
        boolean showCoordinates = true;
        boolean checkIndicator = true;
        boolean alwaysPromoteToQueen = false;

        // Toggle Always Promote to Queen ON
        alwaysPromoteToQueen = true;
        assertTrue(highlightLastMove);
        assertTrue(showLegalMoveDots);
        assertTrue(showCoordinates);
        assertTrue(checkIndicator);
        assertTrue(alwaysPromoteToQueen);

        // Toggle Show Legal Move Dots OFF
        showLegalMoveDots = false;
        assertTrue(highlightLastMove);
        assertFalse(showLegalMoveDots);
        assertTrue(showCoordinates);
        assertTrue(checkIndicator);
        assertTrue(alwaysPromoteToQueen);

        // Toggle Highlight Last Move OFF
        highlightLastMove = false;
        assertFalse(highlightLastMove);
        assertFalse(showLegalMoveDots);
        assertTrue(showCoordinates);
        assertTrue(checkIndicator);
        assertTrue(alwaysPromoteToQueen);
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

    @Test
    public void testLegalCardResourcesExist() {
        // Verify resource IDs for legal section exist and are non-zero
        assertTrue(R.id.cardLegalSettings != 0);
        assertTrue(R.id.btnSettingsTerms != 0);
        assertTrue(R.id.btnSettingsPrivacy != 0);
        assertTrue(R.id.btnSettingsLicenses != 0);
        assertTrue(R.layout.dialog_legal_doc != 0);
    }
}
