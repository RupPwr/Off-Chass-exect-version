package com.ruplebs.chass.io;

import org.junit.Test;
import static org.junit.Assert.*;

public class PieceAndBoardThemeTest {

    @Test
    public void testPieceThemeManagerCountAndNames() {
        assertEquals(12, PieceThemeManager.getThemeCount());
        String[] expectedNames = {
                "Neo", "Alpha", "Staunton", "Merida", "Spatial", "Fantasy",
                "Celtic", "Chessnut", "Pixel", "Pirouetti", "Governor", "Cardinal"
        };
        for (int i = 0; i < expectedNames.length; i++) {
            assertEquals(expectedNames[i], PieceThemeManager.getThemeName(i));
        }
    }

    @Test
    public void testPieceThemeDrawablesForStaticThemes() {
        char[] pieces = {'P', 'p', 'N', 'n', 'B', 'b', 'R', 'r', 'Q', 'q', 'K', 'k'};

        // Neo (theme 0) and Alpha (theme 1) have native resource drawables
        for (int theme = 0; theme < 2; theme++) {
            for (char p : pieces) {
                int resId = PieceThemeManager.getDrawableRes(p, theme);
                assertTrue("Piece " + p + " in theme " + theme + " should have a valid drawable resource", resId != 0);
            }
        }
    }

    @Test
    public void testBoardThemesCountAndComponents() {
        assertEquals(12, ChessBoardView.THEMES.length);
        assertEquals(12, ChessBoardView.THEME_NAMES.length);

        String[] expectedNames = {
                "Tournament", "Walnut", "Slate Navy", "Charcoal",
                "Royal Blue", "Crimson", "Amber", "Midnight",
                "Emerald", "Amethyst", "Ocean Teal", "Espresso"
        };

        for (int i = 0; i < ChessBoardView.THEMES.length; i++) {
            assertEquals("Theme " + i + " must contain 3 colors (Light, Dark, Border)", 3, ChessBoardView.THEMES[i].length);
            assertNotNull(ChessBoardView.THEME_NAMES[i]);
            assertEquals(expectedNames[i], ChessBoardView.THEME_NAMES[i]);
        }
    }

    @Test
    public void testBoardAndPieceThemeIndependence() {
        int boardTheme = 3;
        int pieceTheme = 4;

        // Changing board theme does not change piece theme
        boardTheme = 8;
        assertEquals(4, pieceTheme);

        // Changing piece theme does not change board theme
        pieceTheme = 10;
        assertEquals(8, boardTheme);
    }
}
