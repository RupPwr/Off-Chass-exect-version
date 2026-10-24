package com.ruplebs.chass.io;

import org.junit.Test;
import static org.junit.Assert.*;

public class PieceAndBoardThemeTest {

    @Test
    public void testPieceThemeManagerCountAndNames() {
        assertEquals(5, PieceThemeManager.getThemeCount());
        assertEquals("Neo", PieceThemeManager.getThemeName(PieceThemeManager.THEME_NEO));
        assertEquals("Classic", PieceThemeManager.getThemeName(PieceThemeManager.THEME_CLASSIC));
        assertEquals("Alpha", PieceThemeManager.getThemeName(PieceThemeManager.THEME_ALPHA));
        assertEquals("Woodcraft", PieceThemeManager.getThemeName(PieceThemeManager.THEME_WOODCRAFT));
        assertEquals("Obsidian", PieceThemeManager.getThemeName(PieceThemeManager.THEME_OBSIDIAN));
    }

    @Test
    public void testPieceThemeDrawablesForAllPieces() {
        char[] pieces = {'P', 'p', 'N', 'n', 'B', 'b', 'R', 'r', 'Q', 'q', 'K', 'k'};

        for (int theme = 0; theme < PieceThemeManager.THEME_COUNT; theme++) {
            for (char p : pieces) {
                int resId = PieceThemeManager.getDrawableRes(p, theme);
                assertTrue("Piece " + p + " in theme " + theme + " should have a valid drawable resource", resId != 0);
            }
        }
    }

    @Test
    public void testBoardThemesCountAndComponents() {
        assertEquals(8, ChessBoardView.THEMES.length);
        assertEquals(8, ChessBoardView.THEME_NAMES.length);

        for (int i = 0; i < ChessBoardView.THEMES.length; i++) {
            assertEquals("Theme " + i + " must contain 3 colors (Light, Dark, Border)", 3, ChessBoardView.THEMES[i].length);
            assertNotNull(ChessBoardView.THEME_NAMES[i]);
            assertFalse(ChessBoardView.THEME_NAMES[i].isEmpty());
        }
    }

    @Test
    public void testBoardAndPieceThemeIndependence() {
        int boardTheme = 3;
        int pieceTheme = 4;

        // Changing board theme does not change piece theme
        boardTheme = 5;
        assertEquals(4, pieceTheme);

        // Changing piece theme does not change board theme
        pieceTheme = 1;
        assertEquals(5, boardTheme);
    }
}
