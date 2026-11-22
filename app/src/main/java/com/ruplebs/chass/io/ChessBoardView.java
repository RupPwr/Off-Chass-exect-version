package com.ruplebs.chass.io;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * चेस बोर्ड व्यू (ChessBoardView):
 * कैनवास आधारित आधुनिक व सुगम चेस बोर्ड।
 * इसमें वास्तविक समय में अंगुली के साथ स्मूथ पीस ड्रैग-एंड-ड्रॉप,
 * बोर्ड सीमाओं के अंदर सख्त क्लैंपिंग, अवैध चाल पर सुचारू स्नैप-बैक एनीमेशन,
 * और कैप्चर शैटर इफ़ेक्ट शामिल हैं।
 */
public final class ChessBoardView extends View {

    /**
     * बोर्ड घटनाओं (चाल पूर्ण होना या प्रमोशन अनुरोध) का लिसनर इंटरफ़ेस।
     */
    public interface BoardListener {
        /**
         * चाल सफलतापूर्वक पूरी होने पर ट्रिगर होता है।
         */
        void onMoveCompleted(ChessGame.MoveEvent event);

        /**
         * प्यादे के प्रमोशन की आवश्यकता होने पर ट्रिगर होता है।
         */
        void onPromotionRequested(int from, int to);
    }

    private ChessGame game;
    private BoardListener listener;

    private final Paint pSquare = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pPiece = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pPieceStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pHighlight = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pDot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pLabel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pArrow = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Map<Character, Drawable> pieceDrawables = new HashMap<>();

    private int selected = -1;
    private int touchStart = -1;
    private Set<Integer> targets = Collections.emptySet();
    private boolean wasSelectedBeforeDown = false;
    private int targetTouchDownSquare = -1;

    // ड्रैग एंड ड्रॉप स्थिति प्रबंधन (Piece Drag & Drop State Management)
    private boolean isDragging = false;
    private int draggedSquare = -1;
    private char draggedPiece = ChessGame.EMPTY;
    private float dragX = 0f;
    private float dragY = 0f;
    private float touchDownX = 0f;
    private float touchDownY = 0f;
    private float touchSlop = 0f;
    private int hoveredSquare = -1;

    // अवैध चाल या रद्दीकरण पर मूल वर्ग में सुचारू स्नैप-बैक एनीमेशन
    private boolean isSnappingBack = false;
    private int snapBackSquare = -1;
    private char snapBackPiece = ChessGame.EMPTY;
    private float snapStartX = 0f;
    private float snapStartY = 0f;
    private float snapTargetX = 0f;
    private float snapTargetY = 0f;
    private float snapFraction = 1.0f;
    private ValueAnimator snapBackAnimator;

    // कस्टम एनीमेशन निर्देशांक (ड्रैग रिलीज़ से गंतव्य केंद्र तक स्मूथ सेटलमेंट)
    private boolean hasCustomStartCoords = false;
    private float customStartX = 0f;
    private float customStartY = 0f;

    private boolean isFlipped = false;
    private boolean isTwoPlayerMode = false;
    private boolean automaticPieceOrientationEnabled = false;
    private boolean automaticBlackToMove = false;
    private boolean automaticTurnInitialized = false;
    private boolean isPieceRotationAnimating = false;
    private float turnPieceRotationDegrees = 0f;
    private float pieceRotationTargetDegrees = 0f;
    private ValueAnimator pieceRotationAnimator;
    private boolean inputEnabled = true;
    private int themeIndex = 0; // 0 to 7
    private int pieceThemeIndex = 0; // 0 to 4
    private boolean animationsEnabled = true;
    private boolean showTrajectoryArrow = false;

    // Game settings options
    private boolean highlightLastMove = true;
    private boolean showLegalMoveDots = true;
    private boolean showCoordinates = true;
    private boolean showCheckIndicator = true;
    private boolean alwaysPromoteToQueen = false;

    private float left, top, sqSize;

    // Smooth piece move animation
    private boolean isAnimating = false;
    private int animFromSq = -1;
    private int animToSq = -1;
    private char animPiece = ChessGame.EMPTY;
    private float animFraction = 1.0f;
    private ValueAnimator moveAnimator;

    // बोर्ड इनवर्ड प्रेस एनीमेशन स्थिरांक (Normal Move: Inward Press -> Normal Position)
    public static final long PRESS_DURATION_MS = 95L; // 90–100 ms अवधि
    public static final float PRESS_MIN_SCALE = 0.988f; // ~1.2% सूक्ष्म इनवर्ड कम्प्रेशन

    // बोर्ड प्रभाव स्थिति (Board Effects State: Scaling Offset)
    private float boardScale = 1.0f;
    private ValueAnimator pressAnimator;

    // हैप्टिक फीडबैक प्रबंधक संदर्भ (Haptic Feedback Manager Reference)
    private HapticManager hapticManager;

    // Board theme colors (Light, Dark, Border)
    public static final int[][] THEMES = {
            {0xFFEEEED2, 0xFF769656, 0xFF4B6037}, // 0: Tournament
            {0xFFF0D9B5, 0xFFB58863, 0xFF8A6649}, // 1: Walnut
            {0xFFCED2D9, 0xFF4D6475, 0xFF2D3C48}, // 2: Slate Navy
            {0xFFE0E0E0, 0xFF616161, 0xFF424242}, // 3: Charcoal
            {0xFFE2E8F0, 0xFF3B82F6, 0xFF1E40AF}, // 4: Royal Blue
            {0xFFFEE2E2, 0xFFC2410C, 0xFF9A3412}, // 5: Crimson
            {0xFFFEF3C7, 0xFFD97706, 0xFF92400E}, // 6: Amber
            {0xFF64748B, 0xFF1E293B, 0xFF0F172A}, // 7: Midnight
            {0xFFE8F5E9, 0xFF2E7D32, 0xFF1B5E20}, // 8: Emerald
            {0xFFEDE7F6, 0xFF7E57C2, 0xFF512DA8}, // 9: Amethyst
            {0xFFE0F7FA, 0xFF00838F, 0xFF006064}, // 10: Ocean Teal
            {0xFFECE0D1, 0xFF4A2C1D, 0xFF271306}  // 11: Espresso
    };

    public static final String[] THEME_NAMES = {
            "Tournament", "Walnut", "Slate Navy", "Charcoal",
            "Royal Blue", "Crimson", "Amber", "Midnight",
            "Emerald", "Amethyst", "Ocean Teal", "Espresso"
    };

    /**
     * केवल संदर्भ के साथ बोर्ड व्यू का कंस्ट्रक्टर।
     */
    public ChessBoardView(Context context) {
        this(context, null);
    }

    /**
     * XML एट्रिब्यूट्स के साथ बोर्ड व्यू का कंस्ट्रक्टर।
     */
    public ChessBoardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    /**
     * बोर्ड के पेंट्स, जेस्चर थ्रेशोल्ड और ड्रॉएबल्स को इनिशियलाइज़ करता है।
     */
    private void init() {
        pPiece.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        pPiece.setTextAlign(Paint.Align.CENTER);

        pPieceStroke.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        pPieceStroke.setTextAlign(Paint.Align.CENTER);
        pPieceStroke.setStyle(Paint.Style.STROKE);

        pLabel.setTypeface(Typeface.DEFAULT_BOLD);
        pLabel.setTextAlign(Paint.Align.CENTER);

        pArrow.setAntiAlias(true);

        touchSlop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
        if (touchSlop <= 0) {
            touchSlop = 16f;
        }

        loadPieceDrawables();
    }

    /**
     * चयनित थीम के अनुसार सभी 12 मोहरों के वेक्टर ड्रॉएबल्स लोड करता है।
     */
    private void loadPieceDrawables() {
        Context c = getContext();
        char[] pieces = {'P', 'p', 'N', 'n', 'B', 'b', 'R', 'r', 'Q', 'q', 'K', 'k'};
        for (char p : pieces) {
            Drawable d = PieceThemeManager.getDrawable(c, p, pieceThemeIndex);
            if (d != null) {
                pieceDrawables.put(p, d);
            }
        }
    }

    /**
     * बोर्ड के लिए वर्तमान गेम इंस्टेंस सेट करता है और सभी चल रहे एनीमेशन व ड्रैग रीसेट करता है।
     */
    public void setGame(ChessGame game) {
        this.game = game;
        cancelPieceRotation();
        turnPieceRotationDegrees = 0f;
        automaticTurnInitialized = false;
        if (moveAnimator != null && moveAnimator.isRunning()) {
            moveAnimator.cancel();
        }
        if (snapBackAnimator != null && snapBackAnimator.isRunning()) {
            snapBackAnimator.cancel();
        }
        cancelBoardEffects();
        isAnimating = false;
        isDragging = false;
        isSnappingBack = false;
        draggedSquare = -1;
        draggedPiece = ChessGame.EMPTY;
        hoveredSquare = -1;
        clearSelection();
        invalidate();
    }

    /**
     * बोर्ड चाल और प्रमोशन घटनाओं के लिए लिसनर सेट करता है।
     */
    public void setBoardListener(BoardListener listener) {
        this.listener = listener;
    }

    /**
     * हैप्टिक फीडबैक प्रबंधक (HapticManager) सेट करता है।
     */
    public void setHapticManager(HapticManager hapticManager) {
        this.hapticManager = hapticManager;
    }

    /**
     * खिलाड़ी के टच इनपुट को सक्षम या अक्षम करता है (AI चाल या गेम ओवर के समय सुरक्षित)।
     */
    public void setInputEnabled(boolean enabled) {
        this.inputEnabled = enabled;
        if (!enabled) {
            if (isDragging && !isSnappingBack) {
                isDragging = false;
                draggedSquare = -1;
                draggedPiece = ChessGame.EMPTY;
                hoveredSquare = -1;
            }
            targetTouchDownSquare = -1;
            clearSelection();
        }
    }

    /**
     * बोर्ड के दृश्य को ब्लैक खिलाड़ी के परिप्रेक्ष्य के लिए उल्टा (Flip) करता है।
     */
    public void setFlipped(boolean flipped) {
        this.isFlipped = flipped;
        invalidate();
    }

    /**
     * जाँचता है कि क्या बोर्ड वर्तमान में उल्टा (Flipped) है।
     */
    public boolean isFlipped() {
        return isFlipped;
    }

    /**
     * 2-प्लेयर मैच मोड सेट करता है, जिससे प्लेयर 2 के सभी मोहरे विपरीत दिशा (180°) में उन्मुख होते हैं।
     */
    public void setTwoPlayerMode(boolean twoPlayerMode) {
        if (this.isTwoPlayerMode != twoPlayerMode) {
            this.isTwoPlayerMode = twoPlayerMode;
            if (!twoPlayerMode) {
                cancelPieceRotation();
                turnPieceRotationDegrees = 0f;
                automaticPieceOrientationEnabled = false;
                automaticTurnInitialized = false;
            }
            invalidate();
        }
    }

    /**
     * केवल मोहरों को वर्तमान खिलाड़ी की दिशा में घुमाता है; बोर्ड और coordinates स्थिर रहते हैं।
     */
    public void setAutomaticPieceOrientation(boolean enabled, boolean blackToMove, boolean animate) {
        enabled = enabled && isTwoPlayerMode;
        if (!enabled) {
            cancelPieceRotation();
            turnPieceRotationDegrees = 0f;
            pieceRotationTargetDegrees = 0f;
            automaticPieceOrientationEnabled = false;
            automaticTurnInitialized = false;
            invalidate();
            return;
        }

        float targetDegrees = blackToMove ? 180f : 0f;
        if (automaticPieceOrientationEnabled && automaticBlackToMove == blackToMove
                && (isPieceRotationAnimating || turnPieceRotationDegrees == targetDegrees)) {
            return;
        }

        boolean animateTurnChange = animate && automaticTurnInitialized;
        cancelPieceRotation();
        automaticPieceOrientationEnabled = true;
        automaticBlackToMove = blackToMove;
        automaticTurnInitialized = true;
        pieceRotationTargetDegrees = targetDegrees;
        if (!animateTurnChange || !animationsEnabled) {
            turnPieceRotationDegrees = targetDegrees;
            invalidate();
            return;
        }

        clearSelection();
        isDragging = false;
        draggedSquare = -1;
        draggedPiece = ChessGame.EMPTY;
        hoveredSquare = -1;
        targetTouchDownSquare = -1;
        touchStart = -1;
        isPieceRotationAnimating = true;

        pieceRotationAnimator = ValueAnimator.ofFloat(turnPieceRotationDegrees, targetDegrees);
        pieceRotationAnimator.setDuration(520L);
        pieceRotationAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        pieceRotationAnimator.addUpdateListener(animation -> {
            turnPieceRotationDegrees = (float) animation.getAnimatedValue();
            invalidate();
        });
        pieceRotationAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (!isPieceRotationAnimating) {
                    return;
                }
                turnPieceRotationDegrees = pieceRotationTargetDegrees;
                isPieceRotationAnimating = false;
                invalidate();
            }
        });
        pieceRotationAnimator.start();
    }

    private void cancelPieceRotation() {
        isPieceRotationAnimating = false;
        if (pieceRotationAnimator != null && pieceRotationAnimator.isRunning()) {
            pieceRotationAnimator.cancel();
        }
    }

    public boolean isTwoPlayerMode() {
        return isTwoPlayerMode;
    }

    /**
     * निर्धारित करता है कि क्या दिए गए मोहरे को 2-प्लेयर मोड में विपरीत दिशा (180°) में उन्मुख (rotate) करना है।
     * केवल 2-प्लेयर मोड में प्लेयर 2 (ब्लैक) के सभी मोहरों (Pawns, Knight, Bishop, Rook, Queen, King)
     * को 180° घुमाया जाता है, जबकि प्लेयर 1 (व्हाइट) के मोहरे सामान्य स्थिति (0°) में रहते हैं।
     */
    public static boolean shouldRotatePiece(char piece, boolean isTwoPlayerMode) {
        return isTwoPlayerMode && piece != ChessGame.EMPTY && !ChessGame.isWhite(piece);
    }

    /**
     * Keeps the opposing side's pieces facing the player at the bottom of the board.
     */
    public static boolean shouldRotatePiece(char piece, boolean isTwoPlayerMode, boolean isFlipped) {
        return isTwoPlayerMode && piece != ChessGame.EMPTY
                && (isFlipped ? ChessGame.isWhite(piece) : !ChessGame.isWhite(piece));
    }

    public static float getPieceRotationDegrees(char piece, boolean isTwoPlayerMode,
                                                boolean blackToMove) {
        if (piece == ChessGame.EMPTY) {
            return 0f;
        }
        return isTwoPlayerMode && blackToMove ? 180f : 0f;
    }

    /**
     * अगले बोर्ड रंग थीम पर स्विच करता है।
     */
    public void toggleTheme() {
        themeIndex = (themeIndex + 1) % THEMES.length;
        invalidate();
    }

    /**
     * वर्तमान बोर्ड थीम इंडेक्स प्राप्त करता है।
     */
    public int getThemeIndex() {
        return themeIndex;
    }

    /**
     * नया बोर्ड थीम इंडेक्स सेट करता है।
     */
    public void setThemeIndex(int index) {
        if (index >= 0 && index < THEMES.length) {
            this.themeIndex = index;
            invalidate();
        }
    }

    /**
     * वर्तमान पीस थीम इंडेक्स प्राप्त करता है।
     */
    public int getPieceThemeIndex() {
        return pieceThemeIndex;
    }

    /**
     * नया पीस थीम इंडेक्स सेट करता है और ड्रॉएबल्स पुनः लोड करता है।
     */
    public void setPieceThemeIndex(int index) {
        if (index >= 0 && index < PieceThemeManager.THEME_COUNT) {
            this.pieceThemeIndex = index;
            loadPieceDrawables();
            invalidate();
        }
    }

    /**
     * जाँचता है कि क्या चाल एनीमेशन सक्षम हैं।
     */
    public boolean isAnimationsEnabled() {
        return animationsEnabled;
    }

    /**
     * चाल एनीमेशन को सक्षम या अक्षम करता है।
     */
    public void setAnimationsEnabled(boolean enabled) {
        this.animationsEnabled = enabled;
    }

    /**
     * जाँचता है कि क्या चाल प्रक्षेपवक्र तीर (Trajectory Arrow) दिखाना है।
     */
    public boolean isShowTrajectoryArrow() {
        return showTrajectoryArrow;
    }

    /**
     * प्रक्षेपवक्र तीर का प्रदर्शन टॉगल करता है।
     */
    public void setShowTrajectoryArrow(boolean show) {
        this.showTrajectoryArrow = show;
        invalidate();
    }

    /**
     * जाँचता है कि क्या अंतिम चाल वाले वर्गों को हाइलाइट करना है।
     */
    public boolean isHighlightLastMove() {
        return highlightLastMove;
    }

    /**
     * अंतिम चाल के हाइलाइट को सक्षम या अक्षम करता है।
     */
    public void setHighlightLastMove(boolean highlight) {
        this.highlightLastMove = highlight;
        invalidate();
    }

    /**
     * जाँचता है कि क्या कानूनी चालों के डॉट्स (Legal Move Dots) दिखाने हैं।
     */
    public boolean isShowLegalMoveDots() {
        return showLegalMoveDots;
    }

    /**
     * कानूनी चालों के डॉट्स का प्रदर्शन टॉगल करता है।
     */
    public void setShowLegalMoveDots(boolean show) {
        this.showLegalMoveDots = show;
        invalidate();
    }

    /**
     * जाँचता है कि क्या बोर्ड के निर्देशांक (Coordinates 1-8, a-h) दिखाने हैं।
     */
    public boolean isShowCoordinates() {
        return showCoordinates;
    }

    /**
     * निर्देशांकों का प्रदर्शन सक्षम या अक्षम करता है।
     */
    public void setShowCoordinates(boolean show) {
        this.showCoordinates = show;
        invalidate();
    }

    /**
     * जाँचता है कि क्या चेकमेट/चेक सूचक (Check Indicator) दिखाना है।
     */
    public boolean isShowCheckIndicator() {
        return showCheckIndicator;
    }

    /**
     * चेक सूचक का प्रदर्शन टॉगल करता है।
     */
    public void setShowCheckIndicator(boolean show) {
        this.showCheckIndicator = show;
        invalidate();
    }

    /**
     * जाँचता है कि क्या प्यादे को स्वतः वज़ीर (Queen) में प्रमोट करना है।
     */
    public boolean isAlwaysPromoteToQueen() {
        return alwaysPromoteToQueen;
    }

    /**
     * स्वतः वज़ीर में प्रमोशन विकल्प सेट करता है।
     */
    public void setAlwaysPromoteToQueen(boolean always) {
        this.alwaysPromoteToQueen = always;
    }

    /**
     * वर्तमान चयन और ड्रैग स्थिति को सुरक्षित रूप से साफ़ करता है।
     */
    public void clearSelection() {
        if (isDragging && !isSnappingBack) {
            isDragging = false;
            draggedSquare = -1;
            draggedPiece = ChessGame.EMPTY;
            hoveredSquare = -1;
        }
        targetTouchDownSquare = -1;
        selected = -1;
        touchStart = -1;
        targets = Collections.emptySet();
        invalidate();
    }

    /**
     * बोर्ड के वर्ग आकार को स्क्रीन चौड़ाई/ऊँचाई के अनुसार मापता है।
     */
    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        int side = (h == 0) ? w : Math.min(w, h);
        setMeasuredDimension(side, side);
    }

    /**
     * चेस बोर्ड, हाइलाइट्स, कानूनी मूव डॉट्स, मोहरों और ड्रैग/एनीमेशन की रेंडरिंग करता है।
     */
    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (game == null) return;

        float side = Math.min(getWidth(), getHeight());
        sqSize = side / 8f;
        left = (getWidth() - side) / 2f;
        top = (getHeight() - side) / 2f;

        float boardCenterX = left + side / 2f;
        float boardCenterY = top + side / 2f;

        canvas.save();
        if (boardScale != 1.0f) {
            canvas.scale(boardScale, boardScale, boardCenterX, boardCenterY);
        }
        int[] colors = THEMES[themeIndex];
        int colLight = colors[0];
        int colDark = colors[1];

        // 1. Draw 8x8 Board Squares
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                pSquare.setColor(((r + c) & 1) == 0 ? colLight : colDark);
                canvas.drawRect(rect(r, c), pSquare);
            }
        }

        // 2. Highlight Last Move Squares
        if (highlightLastMove && game.getLastMoveFrom() >= 0 && game.getLastMoveTo() >= 0) {
            int lastFrom = game.getLastMoveFrom();
            int lastTo = game.getLastMoveTo();

            // Amber gold highlight (Fill only, no border/outline)
            pHighlight.setColor(Color.argb(90, 245, 158, 11));
            drawSquareHighlight(canvas, lastFrom, pHighlight);

            pHighlight.setColor(Color.argb(130, 245, 158, 11));
            drawSquareHighlight(canvas, lastTo, pHighlight);
        }

        // 3. Highlight Checked King (Crimson Radiant Alert - Fill only, no border/outline)
        if (showCheckIndicator) {
            int checkedKing = game.getKingSquareInCheck();
            if (checkedKing >= 0) {
                pHighlight.setColor(Color.argb(190, 220, 38, 38));
                drawSquareHighlight(canvas, checkedKing, pHighlight);
            }
        }

        // 4. Highlight Selected Square (Fill Highlight only, no border/outline)
        if (selected >= 0) {
            pHighlight.setColor(Color.argb(110, 250, 204, 21));
            drawSquareHighlight(canvas, selected, pHighlight);
        }

        // 5. Draw Directional Arrow (when not in middle of animation)
        if (showTrajectoryArrow && !isAnimating) {
            if (game.getLastMoveFrom() >= 0 && game.getLastMoveTo() >= 0) {
                drawMoveArrow(canvas, game.getLastMoveFrom(), game.getLastMoveTo(), Color.argb(175, 245, 158, 11));
            }
        }

        // 6. Draw Legal Target Markers
        if (showLegalMoveDots) {
            for (int target : targets) {
                float cx = getSquareCenterX(target);
                float cy = getSquareCenterY(target);

                if (game.pieceAt(target) != ChessGame.EMPTY) {
                    // Enemy capture target: vivid red ring with center dot
                    pDot.setColor(Color.argb(200, 239, 68, 68));
                    pDot.setStyle(Paint.Style.STROKE);
                    pDot.setStrokeWidth(sqSize * 0.09f);
                    canvas.drawCircle(cx, cy, sqSize * 0.38f, pDot);

                    pDot.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(cx, cy, sqSize * 0.08f, pDot);
                } else {
                    // Empty destination: gentle green indicator dot
                    pDot.setColor(Color.argb(160, 34, 197, 94));
                    pDot.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(cx, cy, sqSize * 0.16f, pDot);
                }
            }
        }

        // 6.5. ड्रैग या होल्ड के दौरान कानूनी लक्ष्य वर्ग का हाइलाइट (Soft Emerald Wash - Fill only, no border/outline)
        if ((isDragging || targetTouchDownSquare >= 0) && hoveredSquare >= 0 && hoveredSquare != draggedSquare && targets.contains(hoveredSquare)) {
            pHighlight.setColor(Color.argb(80, 34, 197, 94));
            drawSquareHighlight(canvas, hoveredSquare, pHighlight);
        }

        // 7. Draw Coordinate Labels
        if (showCoordinates) {
            pLabel.setTextSize(sqSize * 0.16f);
            for (int n = 0; n < 8; n++) {
                // Rank labels (numbers 1-8)
                int rankNum = isFlipped ? n + 1 : 8 - n;
                int rankColor = (n & 1) == 0 ? colDark : colLight;
                pLabel.setColor(rankColor);
                canvas.drawText(String.valueOf(rankNum),
                        left + sqSize * 0.10f,
                        top + n * sqSize + sqSize * 0.22f, pLabel);

                // File labels (letters a-h)
                char fileChar = (char) (isFlipped ? 'h' - n : 'a' + n);
                int fileColor = ((n + 7) & 1) == 0 ? colDark : colLight;
                pLabel.setColor(fileColor);
                canvas.drawText(String.valueOf(fileChar),
                        left + (n + 1) * sqSize - sqSize * 0.12f,
                        top + 8 * sqSize - sqSize * 0.08f, pLabel);
            }
        }

        // 8. Draw Chess Pieces (using XML Vector Drawables)
        float pieceSize = sqSize * 0.88f;

        for (int sq = 0; sq < 64; sq++) {
            // यदि यह वर्ग अभी चाल एनीमेशन में है, तो इसे स्थिर न बनाएं
            if (isAnimating && sq == animFromSq) continue;

            // यदि यह मोहरा वर्तमान में ड्रैग किया जा रहा है, तो इसे मूल वर्ग पर न बनाएं (यह उंगली के साथ चलेगा)
            if (isDragging && sq == draggedSquare) continue;

            // यदि यह मोहरा स्नैप-बैक एनीमेशन में है, तो इसे स्थिर वर्ग पर न बनाएं
            if (isSnappingBack && sq == snapBackSquare) continue;

            char piece = game.pieceAt(sq);
            if (piece == ChessGame.EMPTY) continue;

            float cx = getSquareCenterX(sq);
            float cy = getSquareCenterY(sq);

            drawPiece(canvas, piece, cx, cy, pieceSize);
        }

        // 9. Draw Animating Moving Piece
        if (isAnimating && animPiece != ChessGame.EMPTY && animFromSq >= 0 && animToSq >= 0) {
            float startX = hasCustomStartCoords ? customStartX : getSquareCenterX(animFromSq);
            float startY = hasCustomStartCoords ? customStartY : getSquareCenterY(animFromSq);
            float endX = getSquareCenterX(animToSq);
            float endY = getSquareCenterY(animToSq);

            float curX = startX + (endX - startX) * animFraction;
            float curY = startY + (endY - startY) * animFraction;

            drawPiece(canvas, animPiece, curX, curY, pieceSize);
        }

        // 9.5. वर्तमान में ड्रैग किया जा रहा मोहरा (उंगली के साथ वास्तविक समय में, बोर्ड सीमाओं के भीतर क्लैम्प्ड)
        if (isDragging && draggedPiece != ChessGame.EMPTY) {
            float draggedSize = pieceSize * 1.08f;
            drawPiece(canvas, draggedPiece, dragX, dragY, draggedSize);
        }

        // 9.6. अवैध चाल पर मूल वर्ग पर लौट रहा स्नैप-बैक मोहरा
        if (isSnappingBack && snapBackPiece != ChessGame.EMPTY) {
            float curX = snapStartX + (snapTargetX - snapStartX) * snapFraction;
            float curY = snapStartY + (snapTargetY - snapStartY) * snapFraction;
            drawPiece(canvas, snapBackPiece, curX, curY, pieceSize);
        }

        canvas.restore();
    }

    /**
     * कैनवास पर दिए गए आकार और केंद्र बिंदु पर मोहरा चित्रित करता है।
     */
    private void drawPiece(Canvas canvas, char piece, float cx, float cy, float size) {
        float rotationDegrees;
        if (automaticPieceOrientationEnabled) {
            rotationDegrees = turnPieceRotationDegrees;
        } else {
            rotationDegrees = shouldRotatePiece(piece, isTwoPlayerMode, isFlipped) ? 180f : 0f;
        }
        if (rotationDegrees != 0f) {
            canvas.save();
            canvas.rotate(rotationDegrees, cx, cy);
        }

        Drawable d = pieceDrawables.get(piece);
        if (d != null) {
            float half = size / 2f;
            d.setBounds((int) (cx - half), (int) (cy - half), (int) (cx + half), (int) (cy + half));
            d.draw(canvas);
        } else {
            drawPieceGlyph(canvas, piece, cx, cy);
        }

        if (rotationDegrees != 0f) {
            canvas.restore();
        }
    }

    /**
     * यदि ड्रॉएबल उपलब्ध न हो तो टेक्स्ट ग्लिफ़ के रूप में मोहरा चित्रित करता है।
     */
    private void drawPieceGlyph(Canvas canvas, char piece, float px, float py) {
        boolean isWhite = ChessGame.isWhite(piece);
        String glyph = symbol(piece);

        pPiece.setTextSize(sqSize * 0.82f);
        pPieceStroke.setTextSize(sqSize * 0.82f);
        pPieceStroke.setStrokeWidth(sqSize * 0.035f);
        Paint.FontMetrics metrics = pPiece.getFontMetrics();
        float baselineOffset = -(metrics.ascent + metrics.descent) / 2f;

        // Contrast border stroke
        pPieceStroke.setColor(isWhite ? Color.rgb(30, 41, 59) : Color.rgb(240, 240, 240));
        canvas.drawText(glyph, px, py + baselineOffset, pPieceStroke);

        // Fill
        pPiece.setColor(isWhite ? Color.rgb(255, 255, 255) : Color.rgb(24, 28, 36));
        canvas.drawText(glyph, px, py + baselineOffset, pPiece);
    }

    /**
     * अंतिम चाल को दर्शाने वाला डिफ़ॉल्ट एम्बर एरो तीर बनाता है।
     */
    private void drawMoveArrow(Canvas canvas, int fromSq, int toSq) {
        drawMoveArrow(canvas, fromSq, toSq, Color.argb(175, 245, 158, 11));
    }

    /**
     * प्रारंभिक वर्ग से गंतव्य वर्ग तक दिशात्मक तीर (Directional Arrow) चित्रित करता है।
     */
    private void drawMoveArrow(Canvas canvas, int fromSq, int toSq, int arrowColor) {
        float x1 = getSquareCenterX(fromSq);
        float y1 = getSquareCenterY(fromSq);
        float x2 = getSquareCenterX(toSq);
        float y2 = getSquareCenterY(toSq);

        float dx = x2 - x1;
        float dy = y2 - y1;
        float dist = (float) Math.hypot(dx, dy);
        if (dist < 1f) return;

        float ux = dx / dist;
        float uy = dy / dist;
        float px = -uy;
        float py = ux;

        // Line starts slightly offset from center
        float startOffset = sqSize * 0.22f;
        float sx = x1 + ux * startOffset;
        float sy = y1 + uy * startOffset;

        // Arrow tip ends near edge of destination square
        float tipOffset = sqSize * 0.28f;
        float tipX = x2 - ux * tipOffset;
        float tipY = y2 - uy * tipOffset;

        // Shaft stops before arrowhead
        float headLen = sqSize * 0.26f;
        float headWidth = sqSize * 0.17f;
        float shaftEndX = tipX - ux * (headLen * 0.5f);
        float shaftEndY = tipY - uy * (headLen * 0.5f);

        pArrow.setColor(arrowColor);
        pArrow.setStrokeWidth(sqSize * 0.11f);
        pArrow.setStyle(Paint.Style.STROKE);
        pArrow.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(sx, sy, shaftEndX, shaftEndY, pArrow);

        // Arrowhead triangle
        Path headPath = new Path();
        headPath.moveTo(tipX, tipY);
        headPath.lineTo(tipX - ux * headLen + px * headWidth, tipY - uy * headLen + py * headWidth);
        headPath.lineTo(tipX - ux * headLen - px * headWidth, tipY - uy * headLen - py * headWidth);
        headPath.close();

        pArrow.setStyle(Paint.Style.FILL);
        canvas.drawPath(headPath, pArrow);
    }

    /**
     * दिए गए वर्ग पर हाइलाइट आयत बनाता है।
     */
    private void drawSquareHighlight(Canvas canvas, int square, Paint paint) {
        int r = square / 8;
        int c = square % 8;
        int displayR = isFlipped ? 7 - r : r;
        int displayC = isFlipped ? 7 - c : c;
        canvas.drawRect(rect(displayR, displayC), paint);
    }

    /**
     * डिस्प्ले पंक्ति और कॉलम के आधार पर वर्ग का RectF बनाता है।
     */
    private RectF rect(int r, int c) {
        float x = left + c * sqSize;
        float y = top + r * sqSize;
        return new RectF(x, y, x + sqSize, y + sqSize);
    }

    /**
     * उपयोगकर्ता के टच और ड्रैग जेस्चर को सटीकता व सहजता से संभालता है।
     */
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!inputEnabled || isPieceRotationAnimating || isAnimating || isSnappingBack || isBoardEffectRunning() || game == null || game.isGameOver()) {
            return true;
        }

        float pieceSize = sqSize * 0.88f;
        float draggedSize = pieceSize * 1.08f;

        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                touchDownX = e.getX();
                touchDownY = e.getY();
                int sq = squareAt(touchDownX, touchDownY);

                if (selected >= 0 && sq >= 0 && targets.contains(sq)) {
                    // पहले से चयनित मोहरे के लिए कानूनी लक्ष्य (Move Dot) पर टच:
                    // तुरंत मूव नहीं होना चाहिए! टच रिलीज होने तक प्रतीक्षा करें।
                    targetTouchDownSquare = sq;
                    touchStart = -1;
                    draggedSquare = -1;
                    draggedPiece = ChessGame.EMPTY;
                    isDragging = false;
                    hoveredSquare = sq;
                    invalidate();
                } else if (sq >= 0 && game.isCurrentPlayerPiece(sq)) {
                    targetTouchDownSquare = -1;
                    touchStart = sq;
                    draggedSquare = sq;
                    draggedPiece = game.pieceAt(sq);
                    isDragging = false;
                    dragX = clampPieceX(touchDownX, draggedSize);
                    dragY = clampPieceY(touchDownY, draggedSize);
                    hoveredSquare = sq;
                    wasSelectedBeforeDown = (selected == sq);

                    // मोहरा छूने/चयनित करने पर सूक्ष्म स्पर्शनीय टिक फीडबैक (Haptic Tick)
                    if (hapticManager != null) {
                        hapticManager.playTick();
                    }

                    // कानूनी चालें तुरंत प्रदर्शित करें
                    if (selected != sq) {
                        selected = sq;
                        targets = new HashSet<>(game.legalTargetsFrom(sq));
                    }
                    invalidate();
                } else {
                    // बोर्ड से बाहर या अमान्य वर्ग पर क्लिक — चयन साफ़ करें
                    targetTouchDownSquare = -1;
                    touchStart = -1;
                    draggedSquare = -1;
                    draggedPiece = ChessGame.EMPTY;
                    isDragging = false;
                    hoveredSquare = -1;
                    clearSelection();
                }
                return true;
            }

            case MotionEvent.ACTION_MOVE: {
                if (targetTouchDownSquare >= 0) {
                    // प्लेयर लीगल मूव डॉट पर टच करके होल्ड/मूव कर रहा है।
                    // किसी भी परिस्थिति में होल्ड या ड्रैग से चाल कमिट नहीं होनी चाहिए!
                    int currSq = squareAt(e.getX(), e.getY());
                    if (currSq != hoveredSquare) {
                        hoveredSquare = currSq;
                        invalidate();
                    }
                } else if (draggedSquare >= 0 && draggedPiece != ChessGame.EMPTY) {
                    float dx = e.getX() - touchDownX;
                    float dy = e.getY() - touchDownY;
                    float dist = (float) Math.hypot(dx, dy);

                    if (!isDragging && dist >= touchSlop) {
                        isDragging = true;
                    }

                    if (isDragging) {
                        dragX = clampPieceX(e.getX(), draggedSize);
                        dragY = clampPieceY(e.getY(), draggedSize);
                        hoveredSquare = squareAt(e.getX(), e.getY());
                        invalidate();
                    }
                }
                return true;
            }

            case MotionEvent.ACTION_UP: {
                if (targetTouchDownSquare >= 0) {
                    int releaseSquare = squareAt(e.getX(), e.getY());
                    int targetSq = targetTouchDownSquare;
                    targetTouchDownSquare = -1;
                    hoveredSquare = -1;

                    // केवल उसी Legal Destination Cell पर फिंगर रिलीज होने पर ही चाल निष्पादित करें।
                    // यदि फिंगर को दूसरे सेल या बोर्ड के बाहर ले जाकर रिलीज किया, तो चाल रद्द करें।
                    if (releaseSquare >= 0 && releaseSquare == targetSq && selected >= 0 && targets.contains(releaseSquare)) {
                        int from = selected;
                        attemptMove(from, releaseSquare);
                    } else {
                        // चाल रद्द (Cancel) — बोर्ड स्थिति, टर्न और गेम लॉजिक अपरिवर्तित
                        invalidate();
                    }
                    return true;
                }

                if (isDragging && draggedSquare >= 0) {
                    int destSquare = squareAt(e.getX(), e.getY());

                    if (destSquare >= 0 && destSquare != draggedSquare && targets.contains(destSquare)) {
                        // कानूनी वैध गंतव्य वर्ग पर मोहरा छोड़ा गया — चाल निष्पादित करें
                        int from = draggedSquare;
                        int to = destSquare;
                        float releaseX = dragX;
                        float releaseY = dragY;

                        isDragging = false;
                        draggedSquare = -1;
                        draggedPiece = ChessGame.EMPTY;
                        hoveredSquare = -1;

                        attemptMove(from, to, true, releaseX, releaseY);
                    } else {
                        // अवैध गंतव्य, समान वर्ग, या बोर्ड से बाहर — मोहरे को मूल वर्ग पर वापस लौटाएं
                        int originalSq = draggedSquare;
                        char pieceToRestore = draggedPiece;
                        float releaseX = dragX;
                        float releaseY = dragY;

                        isDragging = false;
                        draggedSquare = -1;
                        draggedPiece = ChessGame.EMPTY;
                        hoveredSquare = -1;

                        startSnapBackAnimation(originalSq, pieceToRestore, releaseX, releaseY);
                    }
                } else if (touchStart >= 0) {
                    // केवल एक टैप था (ड्रैग नहीं हुआ)
                    int end = squareAt(e.getX(), e.getY());
                    if (end >= 0) {
                        if (end == touchStart && wasSelectedBeforeDown) {
                            // उसी चयनित मोहरे पर दोबारा टैप करने से चयन हट जाएगा (Deselect)
                            clearSelection();
                        } else if (end != touchStart && game.isCurrentPlayerPiece(end)) {
                            // दूसरे अपने मोहरे पर टैप करने से नया मोहरा चयनित होगा
                            selectPiece(end);
                        }
                    }
                    isDragging = false;
                    draggedSquare = -1;
                    draggedPiece = ChessGame.EMPTY;
                    hoveredSquare = -1;
                }
                touchStart = -1;
                return true;
            }

            case MotionEvent.ACTION_CANCEL: {
                if (isDragging && draggedSquare >= 0) {
                    startSnapBackAnimation(draggedSquare, draggedPiece, dragX, dragY);
                }
                targetTouchDownSquare = -1;
                isDragging = false;
                draggedSquare = -1;
                draggedPiece = ChessGame.EMPTY;
                hoveredSquare = -1;
                touchStart = -1;
                invalidate();
                return true;
            }
        }

        return super.onTouchEvent(e);
    }

    /**
     * दिए गए वर्ग पर स्थित मोहरे का चयन करता है और कानूनी लक्ष्य लोड करता है।
     */
    private void selectPiece(int square) {
        if (game.isCurrentPlayerPiece(square)) {
            selected = square;
            targets = new HashSet<>(game.legalTargetsFrom(square));
        } else {
            clearSelection();
        }
        invalidate();
    }

    /**
     * किसी चाल को निष्पादित करने का प्रयास करता है (ड्रैग या टैप के लिए अनुकूलित)।
     */
    private void attemptMove(int from, int to, boolean fromDrag, float releaseX, float releaseY) {
        if (game.isPromotionMove(from, to)) {
            if (alwaysPromoteToQueen) {
                executePromotionMove(from, to, 'Q', fromDrag, releaseX, releaseY);
                return;
            }
            clearSelection();
            if (listener != null) {
                listener.onPromotionRequested(from, to);
            }
            return;
        }

        animateMove(from, to, fromDrag, releaseX, releaseY, () -> {
            ChessGame.MoveEvent event = game.tryMove(from, to);
            clearSelection();
            if (event != null && listener != null) {
                listener.onMoveCompleted(event);
            }
        });
    }

    /**
     * साधारण टैप या आंतरिक कॉल से चाल निष्पादित करता है।
     */
    private void attemptMove(int from, int to) {
        attemptMove(from, to, false, 0f, 0f);
    }

    /**
     * पदोन्नति (Promotion) चाल को ड्रैग निर्देशांकों के साथ निष्पादित करता है।
     */
    public void executePromotionMove(int from, int to, char promoPiece, boolean fromDrag, float startX, float startY) {
        animateMove(from, to, fromDrag, startX, startY, () -> {
            ChessGame.MoveEvent event = game.tryMoveWithPromotion(from, to, promoPiece);
            clearSelection();
            if (event != null && listener != null) {
                listener.onMoveCompleted(event);
            }
        });
    }

    /**
     * पदोन्नति चाल को सामान्य रूप से निष्पादित करता है।
     */
    public void executePromotionMove(int from, int to, char promoPiece) {
        executePromotionMove(from, to, promoPiece, false, 0f, 0f);
    }

    /**
     * AI (कंप्यूटर) द्वारा चली गई चाल के लिए सुचारू एनीमेशन चलाता है।
     */
    public void animateAiMove(int from, int to, Runnable onComplete) {
        animateMove(from, to, false, 0f, 0f, onComplete);
    }

    /**
     * चाल चलने के दौरान मोहरे का सुचारू एनीमेशन निष्पादित करता है।
     */
    private void animateMove(int from, int to, boolean fromDrag, float startXCustom, float startYCustom, Runnable onComplete) {
        if (!animationsEnabled) {
            if (onComplete != null) {
                onComplete.run();
            }
            invalidate();
            return;
        }

        if (moveAnimator != null && moveAnimator.isRunning()) {
            moveAnimator.cancel();
        }

        isAnimating = true;
        animFromSq = from;
        animToSq = to;
        animPiece = game.pieceAt(from);
        animFraction = 0f;

        hasCustomStartCoords = fromDrag;
        customStartX = startXCustom;
        customStartY = startYCustom;

        // ड्रैग रिलीज के बाद सेटलमेंट के लिए तेज़ एनीमेशन (90ms), सामान्य चाल के लिए 240ms
        long duration = fromDrag ? 90L : 240L;

        moveAnimator = ValueAnimator.ofFloat(0f, 1f);
        moveAnimator.setDuration(duration);
        moveAnimator.setInterpolator(new DecelerateInterpolator());
        moveAnimator.addUpdateListener(a -> {
            animFraction = (float) a.getAnimatedValue();
            invalidate();
        });
        moveAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                isAnimating = false;
                animFromSq = -1;
                animToSq = -1;
                animPiece = ChessGame.EMPTY;
                hasCustomStartCoords = false;

                if (onComplete != null) {
                    onComplete.run();
                }
                invalidate();

                // बोर्ड अपनी ही जगह पर सूक्ष्म इनवर्ड प्रेस -> सामान्य स्थिति एनीमेशन
                triggerInwardPress();
            }
        });
        moveAnimator.start();
    }

    /**
     * सामान्य चाल पूर्ण होने पर बोर्ड अपनी ही जगह पर रहते हुए बहुत हल्का और तेज़
     * इनवर्ड प्रेस (Inward Press → Normal Position) एनीमेशन निष्पादित करता है।
     * बोर्ड के सभी 64 वर्ग और मोहरे एक साथ बोर्ड के हिस्से की तरह यह प्रभाव दिखाते हैं।
     */
    public void triggerInwardPress() {
        if (!animationsEnabled) return;

        cancelBoardEffects();

        pressAnimator = ValueAnimator.ofFloat(1.0f, PRESS_MIN_SCALE, 1.0f);
        pressAnimator.setDuration(PRESS_DURATION_MS);
        pressAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        pressAnimator.addUpdateListener(a -> {
            boardScale = (float) a.getAnimatedValue();
            invalidate();
        });
        pressAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                boardScale = 1.0f;
                invalidate();
            }

            @Override
            public void onAnimationCancel(Animator animation) {
                boardScale = 1.0f;
                invalidate();
            }
        });
        pressAnimator.start();
    }

    /**
     * बोर्ड के सभी चल रहे इनवर्ड प्रेस एनीमेशन को रद्द करता है तथा स्केल रीसेट करता है।
     */
    public void cancelBoardEffects() {
        if (pressAnimator != null && pressAnimator.isRunning()) {
            pressAnimator.cancel();
        }
        boardScale = 1.0f;
    }

    /**
     * जाँचता है कि क्या कोई बोर्ड प्रभाव (इनवर्ड प्रेस) वर्तमान में चल रहा है।
     */
    public boolean isBoardEffectRunning() {
        return (pressAnimator != null && pressAnimator.isRunning());
    }

    /**
     * वर्तमान बोर्ड स्केल (इनवर्ड प्रेस प्रभाव के लिए)।
     */
    public float getBoardScale() {
        return boardScale;
    }

    /**
     * @deprecated पुराने बाउंस एनीमेशन के स्थान पर अब triggerInwardPress() का उपयोग किया जाता है।
     */
    @Deprecated
    public void triggerBoardBounce() {
        triggerInwardPress();
    }

    /**
     * सामान्य चाल एनीमेशन सहायक विधि।
     */
    private void animateMove(int from, int to, Runnable onComplete) {
        animateMove(from, to, false, 0f, 0f, onComplete);
    }

    /**
     * अवैध चाल या रद्दीकरण के मामले में मोहरे को उसके मूल वर्ग पर सुचारू रूप से लौटाने का एनीमेशन शुरू करता है।
     */
    private void startSnapBackAnimation(int square, char piece, float fromX, float fromY) {
        // अवैध चाल या रद्दीकरण पर सूक्ष्म त्रुटि वाइब्रेशन (Error Haptic)
        if (hapticManager != null) {
            hapticManager.playError();
        }

        if (!animationsEnabled) {
            isDragging = false;
            draggedSquare = -1;
            draggedPiece = ChessGame.EMPTY;
            hoveredSquare = -1;
            invalidate();
            return;
        }

        if (snapBackAnimator != null && snapBackAnimator.isRunning()) {
            snapBackAnimator.cancel();
        }

        isSnappingBack = true;
        snapBackSquare = square;
        snapBackPiece = piece;
        snapStartX = fromX;
        snapStartY = fromY;
        snapTargetX = getSquareCenterX(square);
        snapTargetY = getSquareCenterY(square);
        snapFraction = 0f;

        snapBackAnimator = ValueAnimator.ofFloat(0f, 1f);
        snapBackAnimator.setDuration(140);
        snapBackAnimator.setInterpolator(new DecelerateInterpolator());
        snapBackAnimator.addUpdateListener(a -> {
            snapFraction = (float) a.getAnimatedValue();
            invalidate();
        });
        snapBackAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                isSnappingBack = false;
                snapBackSquare = -1;
                snapBackPiece = ChessGame.EMPTY;
                isDragging = false;
                draggedSquare = -1;
                draggedPiece = ChessGame.EMPTY;
                hoveredSquare = -1;
                invalidate();
            }
        });
        snapBackAnimator.start();
    }

    /**
     * मोहरे के किसी भी निर्देशांक को बोर्ड की सीमाओं के भीतर सीमित (Clamp) करता है।
     */
    public static float clampPieceCoordinate(float coord, float pieceSize, float boardStart, float boardSide) {
        float half = pieceSize / 2f;
        float min = boardStart + half;
        float max = boardStart + boardSide - half;
        if (min > max) return boardStart + boardSide / 2f;
        return Math.max(min, Math.min(max, coord));
    }

    /**
     * ड्रैग किए जा रहे मोहरे की X स्थिति को बोर्ड सीमाओं के भीतर सीमित करता है।
     */
    private float clampPieceX(float x, float pieceSize) {
        return clampPieceCoordinate(x, pieceSize, left, 8 * sqSize);
    }

    /**
     * ड्रैग किए जा रहे मोहरे की Y स्थिति को बोर्ड सीमाओं के भीतर सीमित करता है।
     */
    private float clampPieceY(float y, float pieceSize) {
        return clampPieceCoordinate(y, pieceSize, top, 8 * sqSize);
    }

    /**
     * दिए गए निर्देशांक (x, y) के लिए बोर्ड वर्ग इंडेक्स (0-63) लौटाता है, या सीमा से बाहर होने पर -1 लौटाता है।
     */
    public static int squareAtCoordinates(float x, float y, float left, float top, float sqSize, boolean isFlipped) {
        if (sqSize <= 0 || x < left || y < top || x >= left + 8 * sqSize || y >= top + 8 * sqSize) {
            return -1;
        }
        int displayR = (int) ((y - top) / sqSize);
        int displayC = (int) ((x - left) / sqSize);
        int r = isFlipped ? 7 - displayR : displayR;
        int c = isFlipped ? 7 - displayC : displayC;
        return r * 8 + c;
    }

    /**
     * व्यू निर्देशांकों (x, y) के आधार पर वर्ग इंडेक्स प्राप्त करता है।
     */
    private int squareAt(float x, float y) {
        return squareAtCoordinates(x, y, left, top, sqSize, isFlipped);
    }

    /**
     * दिए गए वर्ग के लिए क्षैतिज केंद्र बिंदु (Pixel X) लौटाता है।
     */
    public static float getSquareCenterX(int square, float left, float sqSize, boolean isFlipped) {
        int c = square % 8;
        int displayC = isFlipped ? 7 - c : c;
        return left + (displayC + 0.5f) * sqSize;
    }

    /**
     * वर्तमान बोर्ड स्थिति के अनुसार वर्ग का क्षैतिज केंद्र बिंदु लौटाता है।
     */
    public float getSquareCenterX(int square) {
        return getSquareCenterX(square, left, sqSize, isFlipped);
    }

    /**
     * दिए गए वर्ग के लिए लंबवत केंद्र बिंदु (Pixel Y) लौटाता है।
     */
    public static float getSquareCenterY(int square, float top, float sqSize, boolean isFlipped) {
        int r = square / 8;
        int displayR = isFlipped ? 7 - r : r;
        return top + (displayR + 0.5f) * sqSize;
    }

    /**
     * वर्तमान बोर्ड स्थिति के अनुसार वर्ग का लंबवत केंद्र बिंदु लौटाता है।
     */
    public float getSquareCenterY(int square) {
        return getSquareCenterY(square, top, sqSize, isFlipped);
    }

    /**
     * जाँचता है कि क्या उंगली बोर्ड की सीमा से बाहर चली गई है (रद्दीकरण मार्जिन के साथ)।
     */
    public static boolean isCancelDrag(float x, float y, float left, float top, float sqSize, float cancelMargin) {
        return (x < left - cancelMargin || x > left + 8 * sqSize + cancelMargin ||
                y < top - cancelMargin || y > top + 8 * sqSize + cancelMargin);
    }

    /**
     * व्यू के विंडो से अलग होने पर सभी चल रहे एनीमेटर्स को साफ़ करता है।
     */
    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        cancelPieceRotation();
        if (moveAnimator != null && moveAnimator.isRunning()) {
            moveAnimator.cancel();
        }
        if (snapBackAnimator != null && snapBackAnimator.isRunning()) {
            snapBackAnimator.cancel();
        }
        cancelBoardEffects();
    }

    /**
     * मोहरे के कैरेक्टर के लिए फॉलबैक यूनिकोड सिंबल लौटाता है।
     */
    private static String symbol(char p) {
        switch (p) {
            case 'K': return "♔";
            case 'Q': return "♕";
            case 'R': return "♖";
            case 'B': return "♗";
            case 'N': return "♘";
            case 'P': return "♙";
            case 'k': return "♚";
            case 'q': return "♛";
            case 'r': return "♜";
            case 'b': return "♝";
            case 'n': return "♞";
            case 'p': return "♟";
            default: return "";
        }
    }
}
