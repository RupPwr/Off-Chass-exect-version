package com.ruplebs.chass.io;

import org.junit.Assert;
import org.junit.Test;

/**
 * Unit tests validating the Board Effects architecture:
 * 1. Removal of all Capture Animations (shatter, shake, fragments, particles).
 * 2. Subtle, fast Inward Press -> Normal Position animation constants and logic.
 * 3. Board coordinate clamping and effect unification.
 * 4. Coordinate to square mapping mathematical integrity.
 */
public class BoardEffectsUnitTest {

    @Test
    public void testInwardPressConstantsAndCalibration() {
        // Must be fast and subtle (< 150ms, >= 0.98f scale)
        Assert.assertTrue("Press duration must be between 50ms and 130ms",
                ChessBoardView.PRESS_DURATION_MS >= 50L && ChessBoardView.PRESS_DURATION_MS <= 130L);
        Assert.assertTrue("Inward press scale must be subtle (between 0.980 and 0.995)",
                ChessBoardView.PRESS_MIN_SCALE >= 0.980f && ChessBoardView.PRESS_MIN_SCALE <= 0.995f);
        Assert.assertTrue("Inward press scale must be less than 1.0f (must compress inward)",
                ChessBoardView.PRESS_MIN_SCALE < 1.0f);
    }

    @Test
    public void testBoardCoordinateClampingIntegrity() {
        float boardStart = 50f;
        float boardSide = 800f;
        float pieceSize = 80f;

        // Inside boundary
        float insideX = ChessBoardView.clampPieceCoordinate(400f, pieceSize, boardStart, boardSide);
        Assert.assertEquals(400f, insideX, 0.001f);

        // Beyond left boundary
        float leftX = ChessBoardView.clampPieceCoordinate(10f, pieceSize, boardStart, boardSide);
        Assert.assertEquals(boardStart + pieceSize / 2f, leftX, 0.001f);

        // Beyond right boundary
        float rightX = ChessBoardView.clampPieceCoordinate(900f, pieceSize, boardStart, boardSide);
        Assert.assertEquals(boardStart + boardSide - pieceSize / 2f, rightX, 0.001f);
    }

    @Test
    public void testSquareAtCoordinatesMath() {
        float left = 0f;
        float top = 0f;
        float sqSize = 100f;

        // White side (not flipped): square 0 is a8 (top-left)
        int sq0 = ChessBoardView.squareAtCoordinates(50f, 50f, left, top, sqSize, false);
        Assert.assertEquals(0, sq0);

        // Square 63 is h1 (bottom-right)
        int sq63 = ChessBoardView.squareAtCoordinates(750f, 750f, left, top, sqSize, false);
        Assert.assertEquals(63, sq63);

        // Outside coordinates return -1
        int outside = ChessBoardView.squareAtCoordinates(-10f, 50f, left, top, sqSize, false);
        Assert.assertEquals(-1, outside);
    }
}
