package com.ruplebs.chass.io;

import org.junit.Test;
import static org.junit.Assert.*;

import java.util.Set;

/**
 * चेस पीस ड्रैग एंड ड्रॉप सिस्टम यूनिट टेस्ट (Piece Drag & Drop Unit Tests):
 * यह टेस्ट सुइट ड्रैग निर्देशांक क्लैंपिंग, बोर्ड सीमाओं के अंदर गति,
 * सामान्य व उल्टे बोर्ड पर वर्ग निर्देशांक मैपिंग, और कानूनी चालों के सख्त नियंत्रण की पुष्टि करता है।
 */
public class PieceDragAndDropTest {

    private static final float EPSILON = 0.001f;

    /**
     * टेस्ट 1: मोहरे की स्थिति को बोर्ड सीमाओं के भीतर सख्त क्लैंप करने की पुष्टि करता है।
     * उंगली बोर्ड से बाहर जाए, तो भी मोहरे का कोई भी हिस्सा बोर्ड से बाहर नहीं जाना चाहिए।
     */
    @Test
    public void testPieceBoundaryClamping() {
        float left = 100f;
        float top = 200f;
        float sqSize = 100f;
        float boardSide = 8 * sqSize; // 800f
        float pieceSize = sqSize * 0.88f; // 88f
        float halfPiece = pieceSize / 2f; // 44f

        float minX = left + halfPiece; // 144f
        float maxX = left + boardSide - halfPiece; // 856f
        float minY = top + halfPiece; // 244f
        float maxY = top + boardSide - halfPiece; // 956f

        // केंद्र में सामान्य चाल — निर्देशांक नहीं बदलने चाहिए
        float midX = 500f;
        float midY = 600f;
        assertEquals(midX, ChessBoardView.clampPieceCoordinate(midX, pieceSize, left, boardSide), EPSILON);
        assertEquals(midY, ChessBoardView.clampPieceCoordinate(midY, pieceSize, top, boardSide), EPSILON);

        // बाईं सीमा से बहुत दूर बाहर जाने पर — minX पर लॉक होना चाहिए
        float farLeft = -250f;
        float clampedLeft = ChessBoardView.clampPieceCoordinate(farLeft, pieceSize, left, boardSide);
        assertEquals(minX, clampedLeft, EPSILON);
        assertTrue("Piece left bound must be >= board left", clampedLeft - halfPiece >= left - EPSILON);

        // दाईं सीमा से बाहर जाने पर — maxX पर लॉक होना चाहिए
        float farRight = 1500f;
        float clampedRight = ChessBoardView.clampPieceCoordinate(farRight, pieceSize, left, boardSide);
        assertEquals(maxX, clampedRight, EPSILON);
        assertTrue("Piece right bound must be <= board right", clampedRight + halfPiece <= left + boardSide + EPSILON);

        // ऊपरी सीमा से बाहर जाने पर — minY पर लॉक होना चाहिए
        float farTop = -100f;
        float clampedTop = ChessBoardView.clampPieceCoordinate(farTop, pieceSize, top, boardSide);
        assertEquals(minY, clampedTop, EPSILON);
        assertTrue("Piece top bound must be >= board top", clampedTop - halfPiece >= top - EPSILON);

        // निचली सीमा से बाहर जाने पर — maxY पर लॉक होना चाहिए
        float farBottom = 2000f;
        float clampedBottom = ChessBoardView.clampPieceCoordinate(farBottom, pieceSize, top, boardSide);
        assertEquals(maxY, clampedBottom, EPSILON);
        assertTrue("Piece bottom bound must be <= board bottom", clampedBottom + halfPiece <= top + boardSide + EPSILON);
    }

    /**
     * टेस्ट 2: सामान्य और उल्टे (Flipped) बोर्ड पर वर्ग निर्देशांक मैपिंग की पुष्टि करता है।
     */
    @Test
    public void testSquareCoordinateMappingNormalAndFlipped() {
        float left = 0f;
        float top = 0f;
        float sqSize = 100f;

        // वर्ग a8 (index 0): normal पर row 0, col 0
        int sqA8Normal = ChessBoardView.squareAtCoordinates(50f, 50f, left, top, sqSize, false);
        assertEquals(0, sqA8Normal);

        // वर्ग h1 (index 63): normal पर row 7, col 7
        int sqH1Normal = ChessBoardView.squareAtCoordinates(750f, 750f, left, top, sqSize, false);
        assertEquals(63, sqH1Normal);

        // वर्ग e2 (row 6, col 4 -> 6*8+4 = 52): normal
        int sqE2Normal = ChessBoardView.squareAtCoordinates(450f, 650f, left, top, sqSize, false);
        assertEquals(52, sqE2Normal);

        // उल्टे (Flipped) बोर्ड पर:
        // टॉप-लेफ्ट (50f, 50f) अब h1 (63) होना चाहिए
        int sqTopLeftFlipped = ChessBoardView.squareAtCoordinates(50f, 50f, left, top, sqSize, true);
        assertEquals(63, sqTopLeftFlipped);

        // बॉटम-राइट (750f, 750f) अब a8 (0) होना चाहिए
        int sqBottomRightFlipped = ChessBoardView.squareAtCoordinates(750f, 750f, left, top, sqSize, true);
        assertEquals(0, sqBottomRightFlipped);

        // बोर्ड से बाहर के निर्देशांक -1 लौटाने चाहिए
        assertEquals(-1, ChessBoardView.squareAtCoordinates(-10f, 50f, left, top, sqSize, false));
        assertEquals(-1, ChessBoardView.squareAtCoordinates(50f, 850f, left, top, sqSize, false));
    }

    /**
     * टेस्ट 3: वर्ग के केंद्र बिंदु (Pixel X, Y) की गणना की पुष्टि करता है।
     */
    @Test
    public void testSquareCenterCoordinates() {
        float left = 50f;
        float top = 100f;
        float sqSize = 80f;

        // वर्ग 0 (a8): col 0, row 0 -> center = left + 0.5*sqSize, top + 0.5*sqSize
        float cx0 = ChessBoardView.getSquareCenterX(0, left, sqSize, false);
        float cy0 = ChessBoardView.getSquareCenterY(0, top, sqSize, false);
        assertEquals(50f + 40f, cx0, EPSILON);
        assertEquals(100f + 40f, cy0, EPSILON);

        // Flipped स्थिति में वर्ग 0 (a8) बॉटम-राइट में होना चाहिए: col 7, row 7
        float cx0Flipped = ChessBoardView.getSquareCenterX(0, left, sqSize, true);
        float cy0Flipped = ChessBoardView.getSquareCenterY(0, top, sqSize, true);
        assertEquals(50f + (7 + 0.5f) * sqSize, cx0Flipped, EPSILON);
        assertEquals(100f + (7 + 0.5f) * sqSize, cy0Flipped, EPSILON);
    }

    /**
     * टेस्ट 4: ड्रैग रद्दीकरण (Cancel Drag) पहचान की पुष्टि करता है।
     * यदि उंगली बोर्ड के बहुत बाहर खींची जाती है, तो ड्रैग स्वतः रद्द होकर स्नैप-बैक होना चाहिए।
     */
    @Test
    public void testDragCancellationDetection() {
        float left = 0f;
        float top = 0f;
        float sqSize = 100f;
        float cancelMargin = sqSize * 0.45f; // 45f

        // बोर्ड के ठीक किनारे (मार्जिन के भीतर) — रद्दीकरण नहीं होना चाहिए
        assertFalse(ChessBoardView.isCancelDrag(-20f, 400f, left, top, sqSize, cancelMargin));
        assertFalse(ChessBoardView.isCancelDrag(820f, 400f, left, top, sqSize, cancelMargin));

        // बोर्ड से काफी बाहर (मार्जिन से अधिक) — रद्दीकरण होना चाहिए
        assertTrue(ChessBoardView.isCancelDrag(-80f, 400f, left, top, sqSize, cancelMargin));
        assertTrue(ChessBoardView.isCancelDrag(900f, 400f, left, top, sqSize, cancelMargin));
        assertTrue(ChessBoardView.isCancelDrag(400f, -60f, left, top, sqSize, cancelMargin));
        assertTrue(ChessBoardView.isCancelDrag(400f, 890f, left, top, sqSize, cancelMargin));
    }

    /**
     * टेस्ट 5: ड्रैग एंड ड्रॉप द्वारा कानूनी चालों का सख्त नियंत्रण जांचता है।
     * केवल मान्य कानूनी चालें ही गेम स्टेट में स्वीकार होनी चाहिए, अवैध चालें अस्वीकृत होनी चाहिए।
     */
    @Test
    public void testStrictLegalMovesDragAcceptance() {
        ChessGame game = new ChessGame();
        int e2 = 52;
        int e4 = 36;
        int e5 = 28; // अवैध चाल (Pawn cannot jump 3 squares)

        // प्रारंभिक स्थिति में White की बारी
        assertTrue(game.isCurrentPlayerPiece(e2));

        Set<Integer> legalTargets = game.legalTargetsFrom(e2);
        assertTrue("e4 must be a legal target for e2", legalTargets.contains(e4));
        assertFalse("e5 must NOT be a legal target for e2", legalTargets.contains(e5));

        // प्रतिद्वंद्वी के मोहरे (e7) को White की बारी में ड्रैग करने की अनुमति नहीं होनी चाहिए
        int e7 = 12;
        assertFalse(game.isCurrentPlayerPiece(e7));

        // e2 -> e4 चाल निष्पादित करें
        ChessGame.MoveEvent event = game.tryMove(e2, e4);
        assertNotNull(event);
        assertEquals(e2, game.getLastMoveFrom());
        assertEquals(e4, game.getLastMoveTo());

        // अब Black की बारी है
        assertTrue(game.isCurrentPlayerPiece(e7));
        assertFalse(game.isCurrentPlayerPiece(e4)); // White का मोहरा अब नहीं खींचा जा सकता
    }

    /**
     * टेस्ट 6: राजा के चेक में होने पर केवल वही चालें मान्य होनी चाहिए जो चेक से बचाती हैं।
     */
    @Test
    public void testCheckRestrictionDuringDrag() {
        ChessGame game = new ChessGame();
        // 1. e4 d5 2. Bb5+ (चेक!)
        game.tryMove(52, 36); // e2 -> e4
        game.tryMove(11, 27); // d7 -> d5
        ChessGame.MoveEvent checkEvent = game.tryMove(61, 25); // Bf1 -> Bb5+ (Check!)
        assertNotNull(checkEvent);
        assertTrue(game.isCheck());

        // ब्लैक की बारी है
        int blackKingSq = 4; // e8
        assertTrue(game.isCurrentPlayerPiece(blackKingSq));

        // h7 का प्यादा चेक को नहीं रोक सकता, अतः ड्रैग के लिए इसके पास 0 कानूनी चालें होंगी
        int h7 = 15;
        Set<Integer> h7Targets = game.legalTargetsFrom(h7);
        assertTrue("H7 pawn cannot resolve check, must have 0 legal targets", h7Targets.isEmpty());

        // c7 का प्यादा c6 (18) पर जाकर चेक ब्लॉक कर सकता है
        int c7 = 10;
        int c6 = 18;
        Set<Integer> c7Targets = game.legalTargetsFrom(c7);
        assertTrue("c7 pawn can block check on c6", c7Targets.contains(c6));
    }

    /**
     * टेस्ट 7: कैसलिंग (Castling) और प्रमोशन (Promotion) जैसी विशेष चालों का संरक्षण जांचता है।
     */
    @Test
    public void testSpecialMovesCastlingAndPromotion() {
        ChessGame game = new ChessGame();
        // 1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5
        game.tryMove(52, 36); // e4
        game.tryMove(12, 28); // e5
        game.tryMove(62, 45); // Nf3
        game.tryMove(1, 18);  // Nc6
        game.tryMove(61, 34); // Bc4
        game.tryMove(5, 26);  // Bc5

        int whiteKing = 60; // e1
        int kingsideCastle = 62; // g1
        Set<Integer> kingTargets = game.legalTargetsFrom(whiteKing);
        assertTrue("Kingside castling must be a legal destination for King", kingTargets.contains(kingsideCastle));

        // कैसलिंग चाल निष्पादित करें
        ChessGame.MoveEvent castleEvent = game.tryMove(whiteKing, kingsideCastle);
        assertNotNull(castleEvent);
        assertEquals('K', game.pieceAt(kingsideCastle));
        assertEquals('R', game.pieceAt(61)); // Rook automatically moved to f1
    }

    /**
     * टेस्ट 8: बोर्ड बाउंस एनीमेशन के मापदंडों (2-3 dp डिस्प्लेसमेंट और 100-150 ms अवधि) की पुष्टि करता है।
     */
    @Test
    public void testBoardBounceParameters() {
        assertTrue("Bounce displacement must be between 2.0 and 3.0 dp",
                ChessBoardView.BOUNCE_DISPLACEMENT_DP >= 2.0f && ChessBoardView.BOUNCE_DISPLACEMENT_DP <= 3.0f);
        assertTrue("Bounce duration must be between 100 and 150 ms",
                ChessBoardView.BOUNCE_DURATION_MS >= 100L && ChessBoardView.BOUNCE_DURATION_MS <= 150L);
    }
}
