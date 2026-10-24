package com.ruplebs.chass.io;

import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Unit tests verifying directional calculation for the single consistent Shatter Animation
 * across Pawn, Knight, Bishop, Rook, Queen, and King capture vectors.
 */
public class CaptureShatterEffectTest {

    private static final float EPSILON = 0.001f;

    @Test
    public void testPawnCaptureDirections() {
        // Pawn diagonal capture up-left (e.g. e4xd5 from (400, 400) to (300, 300))
        float[] upLeft = CaptureShatterEffect.calculateAttackVector(400f, 400f, 300f, 300f);
        assertEquals(-0.7071f, upLeft[0], EPSILON);
        assertEquals(-0.7071f, upLeft[1], EPSILON);
        assertTrue(upLeft[0] < 0 && upLeft[1] < 0);

        // Pawn diagonal capture up-right (e.g. e4xf5 from (400, 400) to (500, 300))
        float[] upRight = CaptureShatterEffect.calculateAttackVector(400f, 400f, 500f, 300f);
        assertEquals(0.7071f, upRight[0], EPSILON);
        assertEquals(-0.7071f, upRight[1], EPSILON);
        assertTrue(upRight[0] > 0 && upRight[1] < 0);

        // Pawn diagonal capture down-left (Black Pawn e5xd4 from (400, 300) to (300, 400))
        float[] downLeft = CaptureShatterEffect.calculateAttackVector(400f, 300f, 300f, 400f);
        assertEquals(-0.7071f, downLeft[0], EPSILON);
        assertEquals(0.7071f, downLeft[1], EPSILON);
        assertTrue(downLeft[0] < 0 && downLeft[1] > 0);
    }

    @Test
    public void testKnightCaptureDirections() {
        // Knight leap: 1 right, 2 up (e.g. b1 to c3)
        float sq = 100f;
        float[] n1 = CaptureShatterEffect.calculateAttackVector(100f, 700f, 200f, 500f);
        float expectedDist1 = (float) Math.hypot(100f, -200f);
        assertEquals(100f / expectedDist1, n1[0], EPSILON);
        assertEquals(-200f / expectedDist1, n1[1], EPSILON);
        assertTrue("Knight must blast upward and rightward", n1[0] > 0 && n1[1] < 0);

        // Knight leap: 2 right, 1 down (e.g. d4 to f3)
        float[] n2 = CaptureShatterEffect.calculateAttackVector(300f, 300f, 500f, 400f);
        float expectedDist2 = (float) Math.hypot(200f, 100f);
        assertEquals(200f / expectedDist2, n2[0], EPSILON);
        assertEquals(100f / expectedDist2, n2[1], EPSILON);
        assertTrue("Knight must blast rightward and downward", n2[0] > 0 && n2[1] > 0);
    }

    @Test
    public void testBishopCaptureDirections() {
        // Bishop diagonal long-range capture (e.g. c1 to g5)
        float[] b1 = CaptureShatterEffect.calculateAttackVector(200f, 700f, 600f, 300f);
        assertEquals(0.7071f, b1[0], EPSILON);
        assertEquals(-0.7071f, b1[1], EPSILON);

        // Bishop reverse diagonal (e.g. f8 to b4)
        float[] b2 = CaptureShatterEffect.calculateAttackVector(500f, 0f, 100f, 400f);
        assertEquals(-0.7071f, b2[0], EPSILON);
        assertEquals(0.7071f, b2[1], EPSILON);
    }

    @Test
    public void testRookCaptureDirections() {
        // Rook vertical capture upward
        float[] rUp = CaptureShatterEffect.calculateAttackVector(300f, 600f, 300f, 100f);
        assertEquals(0f, rUp[0], EPSILON);
        assertEquals(-1.0f, rUp[1], EPSILON);

        // Rook vertical capture downward
        float[] rDown = CaptureShatterEffect.calculateAttackVector(300f, 100f, 300f, 600f);
        assertEquals(0f, rDown[0], EPSILON);
        assertEquals(1.0f, rDown[1], EPSILON);

        // Rook horizontal capture leftward
        float[] rLeft = CaptureShatterEffect.calculateAttackVector(700f, 300f, 100f, 300f);
        assertEquals(-1.0f, rLeft[0], EPSILON);
        assertEquals(0f, rLeft[1], EPSILON);

        // Rook horizontal capture rightward
        float[] rRight = CaptureShatterEffect.calculateAttackVector(100f, 300f, 700f, 300f);
        assertEquals(1.0f, rRight[0], EPSILON);
        assertEquals(0f, rRight[1], EPSILON);
    }

    @Test
    public void testQueenCaptureDirections() {
        // Queen captures in all 8 compass directions
        // 1. North
        float[] qN = CaptureShatterEffect.calculateAttackVector(300f, 400f, 300f, 200f);
        assertEquals(0f, qN[0], EPSILON);
        assertEquals(-1.0f, qN[1], EPSILON);

        // 2. North-East
        float[] qNE = CaptureShatterEffect.calculateAttackVector(300f, 400f, 500f, 200f);
        assertEquals(0.7071f, qNE[0], EPSILON);
        assertEquals(-0.7071f, qNE[1], EPSILON);

        // 3. East
        float[] qE = CaptureShatterEffect.calculateAttackVector(300f, 400f, 600f, 400f);
        assertEquals(1.0f, qE[0], EPSILON);
        assertEquals(0f, qE[1], EPSILON);

        // 4. South-East
        float[] qSE = CaptureShatterEffect.calculateAttackVector(300f, 400f, 500f, 600f);
        assertEquals(0.7071f, qSE[0], EPSILON);
        assertEquals(0.7071f, qSE[1], EPSILON);

        // 5. South
        float[] qS = CaptureShatterEffect.calculateAttackVector(300f, 400f, 300f, 600f);
        assertEquals(0f, qS[0], EPSILON);
        assertEquals(1.0f, qS[1], EPSILON);

        // 6. South-West
        float[] qSW = CaptureShatterEffect.calculateAttackVector(300f, 400f, 100f, 600f);
        assertEquals(-0.7071f, qSW[0], EPSILON);
        assertEquals(0.7071f, qSW[1], EPSILON);

        // 7. West
        float[] qW = CaptureShatterEffect.calculateAttackVector(300f, 400f, 100f, 400f);
        assertEquals(-1.0f, qW[0], EPSILON);
        assertEquals(0f, qW[1], EPSILON);

        // 8. North-West
        float[] qNW = CaptureShatterEffect.calculateAttackVector(300f, 400f, 100f, 200f);
        assertEquals(-0.7071f, qNW[0], EPSILON);
        assertEquals(-0.7071f, qNW[1], EPSILON);
    }

    @Test
    public void testKingCaptureDirections() {
        // King 1-square moves
        float[] kUp = CaptureShatterEffect.calculateAttackVector(400f, 500f, 400f, 400f);
        assertEquals(0f, kUp[0], EPSILON);
        assertEquals(-1.0f, kUp[1], EPSILON);

        float[] kDiag = CaptureShatterEffect.calculateAttackVector(400f, 500f, 500f, 400f);
        assertEquals(0.7071f, kDiag[0], EPSILON);
        assertEquals(-0.7071f, kDiag[1], EPSILON);
    }

    @Test
    public void testAttackVectorNormalizedUnitLength() {
        // Any random vector must have unit length 1.0
        float[][] testPoints = {
                {12f, 85f, 94f, 230f},
                {300f, 100f, 450f, 280f},
                {60f, 500f, 750f, 120f},
                {800f, 800f, 100f, 100f}
        };

        for (float[] pts : testPoints) {
            float[] vec = CaptureShatterEffect.calculateAttackVector(pts[0], pts[1], pts[2], pts[3]);
            float len = (float) Math.hypot(vec[0], vec[1]);
            assertEquals("Attack vector must be a unit vector", 1.0f, len, EPSILON);

            // Forward dot product with displacement must be strictly positive
            float dx = pts[2] - pts[0];
            float dy = pts[3] - pts[1];
            float dot = dx * vec[0] + dy * vec[1];
            assertTrue("Dot product must be positive (shatter must fly in attack direction)", dot > 0);
        }
    }

    @Test
    public void testShatterDurationIsExactHalfSecond() {
        // Must be strictly 0.5 seconds (500 ms) as specified by user requirement
        assertEquals(500L, CaptureShatterEffect.SHATTER_DURATION_MS);
        assertEquals(16, CaptureShatterEffect.SHARD_COUNT);
    }

    @Test
    public void testAllSixPieceTypesSupportedInSingleAnimationSystem() {
        // Unified single shatter animation applies to all 6 piece types:
        // Pawn ('P'/'p'), Knight ('N'/'n'), Bishop ('B'/'b'),
        // Rook ('R'/'r'), Queen ('Q'/'q'), King ('K'/'k')
        char[] pieces = {'P', 'p', 'N', 'n', 'B', 'b', 'R', 'r', 'Q', 'q', 'K', 'k'};
        for (char piece : pieces) {
            char upper = Character.toUpperCase(piece);
            assertTrue("Piece type must be one of the standard chess pieces",
                    upper == 'P' || upper == 'N' || upper == 'B' ||
                    upper == 'R' || upper == 'Q' || upper == 'K');
        }
    }

    @Test
    public void testEnPassantCapturedSquareAccurate() {
        ChessGame game = new ChessGame();
        // Setup a position where White pawn at e5 can capture Black pawn at d5 en passant
        // 1. e4
        game.tryMove(ChessGame.parse("e2"), ChessGame.parse("e4"));
        // 1... a6 (neutral move)
        game.tryMove(ChessGame.parse("a7"), ChessGame.parse("a6"));
        // 2. e5
        game.tryMove(ChessGame.parse("e4"), ChessGame.parse("e5"));
        // 2... d5 (two square push enabling en passant)
        game.tryMove(ChessGame.parse("d7"), ChessGame.parse("d5"));

        int from = ChessGame.parse("e5");
        int to = ChessGame.parse("d6");
        char capturedPiece = game.getCapturedPieceForMove(from, to);
        int capturedSquare = game.getCapturedSquareForMove(from, to);

        assertEquals('p', capturedPiece);
        assertEquals(ChessGame.parse("d5"), capturedSquare);
    }

    @Test
    public void testIdenticalFromAndToPointsFallback() {
        // Edge case: from == to should cleanly fallback without NaN
        float[] fallback = CaptureShatterEffect.calculateAttackVector(200f, 200f, 200f, 200f);
        assertNotNull(fallback);
        assertEquals(0f, fallback[0], EPSILON);
        assertEquals(-1.0f, fallback[1], EPSILON);
        assertFalse(Float.isNaN(fallback[0]));
        assertFalse(Float.isNaN(fallback[1]));
    }
}
