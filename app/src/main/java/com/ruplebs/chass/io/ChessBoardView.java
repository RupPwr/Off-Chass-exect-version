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
import android.view.animation.DecelerateInterpolator;

import androidx.core.content.ContextCompat;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Modern, human-friendly Canvas-based Chessboard view.
 * Features:
 * - Unique XML Vector Drawables for all 12 chess pieces
 * - Smooth piece glide/slide animation for every move (human and AI)
 * - Directional trajectory arrow for last move
 * - Distinctive legal target markers (empty dots vs capture rings)
 * - King-in-check pulsing red highlight
 * - Multi-theme support (Tournament Green, Walnut Wood, Slate Navy)
 */
public final class ChessBoardView extends View {

    public interface BoardListener {
        void onMoveCompleted(ChessGame.MoveEvent event);
        void onPromotionRequested(int from, int to);
    }

    private ChessGame game;
    private BoardListener listener;

    private final Paint pSquare = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pPiece = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pPieceStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pHighlight = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pDot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pLabel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pArrow = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Map<Character, Drawable> pieceDrawables = new HashMap<>();

    private int selected = -1;
    private int touchStart = -1;
    private Set<Integer> targets = Collections.emptySet();

    private boolean isFlipped = false;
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
    private boolean showArrowToMove = false;
    private int hintFromSq = -1;
    private int hintToSq = -1;

    private float left, top, sqSize;

    // Smooth piece move animation
    private boolean isAnimating = false;
    private int animFromSq = -1;
    private int animToSq = -1;
    private char animPiece = ChessGame.EMPTY;
    private float animFraction = 1.0f;
    private ValueAnimator moveAnimator;

    // Realistic Capture Shatter / Smash Effect
    private final CaptureShatterEffect captureShatterEffect = new CaptureShatterEffect();

    // Board theme colors (Light, Dark, Border)
    public static final int[][] THEMES = {
            {0xFFEEEED2, 0xFF769656, 0xFF4B6037}, // 0: Tournament Green
            {0xFFF0D9B5, 0xFFB58863, 0xFF8A6649}, // 1: Walnut Wood
            {0xFFCED2D9, 0xFF4D6475, 0xFF2D3C48}, // 2: Slate Navy
            {0xFFE0E0E0, 0xFF616161, 0xFF424242}, // 3: Classic Charcoal
            {0xFFE2E8F0, 0xFF3B82F6, 0xFF1E40AF}, // 4: Royal Blue
            {0xFFFEE2E2, 0xFFC2410C, 0xFF9A3412}, // 5: Crimson Coral
            {0xFFFEF3C7, 0xFFD97706, 0xFF92400E}, // 6: Amber Maple
            {0xFF64748B, 0xFF1E293B, 0xFF0F172A}  // 7: Midnight Obsidian
    };

    public static final String[] THEME_NAMES = {
            "Tournament", "Walnut", "Slate Navy", "Charcoal",
            "Royal Blue", "Crimson", "Amber Maple", "Midnight"
    };

    public ChessBoardView(Context context) {
        this(context, null);
    }

    public ChessBoardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        pPiece.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        pPiece.setTextAlign(Paint.Align.CENTER);

        pPieceStroke.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        pPieceStroke.setTextAlign(Paint.Align.CENTER);
        pPieceStroke.setStyle(Paint.Style.STROKE);

        pLabel.setTypeface(Typeface.DEFAULT_BOLD);
        pLabel.setTextAlign(Paint.Align.CENTER);

        pArrow.setAntiAlias(true);

        captureShatterEffect.setOnInvalidateListener(this::invalidate);
        loadPieceDrawables();
    }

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

    public void setGame(ChessGame game) {
        this.game = game;
        if (moveAnimator != null && moveAnimator.isRunning()) {
            moveAnimator.cancel();
        }
        captureShatterEffect.cancel();
        isAnimating = false;
        clearSelection();
        invalidate();
    }

    public void setBoardListener(BoardListener listener) {
        this.listener = listener;
    }

    public void setInputEnabled(boolean enabled) {
        this.inputEnabled = enabled;
        if (!enabled) clearSelection();
    }

    public void setFlipped(boolean flipped) {
        this.isFlipped = flipped;
        invalidate();
    }

    public boolean isFlipped() {
        return isFlipped;
    }

    public void toggleTheme() {
        themeIndex = (themeIndex + 1) % THEMES.length;
        invalidate();
    }

    public int getThemeIndex() {
        return themeIndex;
    }

    public void setThemeIndex(int index) {
        if (index >= 0 && index < THEMES.length) {
            this.themeIndex = index;
            invalidate();
        }
    }

    public int getPieceThemeIndex() {
        return pieceThemeIndex;
    }

    public void setPieceThemeIndex(int index) {
        if (index >= 0 && index < PieceThemeManager.THEME_COUNT) {
            this.pieceThemeIndex = index;
            loadPieceDrawables();
            invalidate();
        }
    }

    public boolean isAnimationsEnabled() {
        return animationsEnabled;
    }

    public void setAnimationsEnabled(boolean enabled) {
        this.animationsEnabled = enabled;
    }

    public boolean isShowTrajectoryArrow() {
        return showTrajectoryArrow;
    }

    public void setShowTrajectoryArrow(boolean show) {
        this.showTrajectoryArrow = show;
        invalidate();
    }

    public boolean isHighlightLastMove() {
        return highlightLastMove;
    }

    public void setHighlightLastMove(boolean highlight) {
        this.highlightLastMove = highlight;
        invalidate();
    }

    public boolean isShowLegalMoveDots() {
        return showLegalMoveDots;
    }

    public void setShowLegalMoveDots(boolean show) {
        this.showLegalMoveDots = show;
        invalidate();
    }

    public boolean isShowCoordinates() {
        return showCoordinates;
    }

    public void setShowCoordinates(boolean show) {
        this.showCoordinates = show;
        invalidate();
    }

    public boolean isShowCheckIndicator() {
        return showCheckIndicator;
    }

    public void setShowCheckIndicator(boolean show) {
        this.showCheckIndicator = show;
        invalidate();
    }

    public boolean isAlwaysPromoteToQueen() {
        return alwaysPromoteToQueen;
    }

    public void setAlwaysPromoteToQueen(boolean always) {
        this.alwaysPromoteToQueen = always;
    }

    public boolean isShowArrowToMove() {
        return showArrowToMove;
    }

    public void setShowArrowToMove(boolean show) {
        this.showArrowToMove = show;
        this.showTrajectoryArrow = show;
        invalidate();
    }

    public void setHintMove(int from, int to) {
        this.hintFromSq = from;
        this.hintToSq = to;
        invalidate();
    }

    public void clearHintMove() {
        this.hintFromSq = -1;
        this.hintToSq = -1;
        invalidate();
    }

    public void clearSelection() {
        selected = -1;
        targets = Collections.emptySet();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        int side = (h == 0) ? w : Math.min(w, h);
        setMeasuredDimension(side, side);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (game == null) return;

        float side = Math.min(getWidth(), getHeight());
        sqSize = side / 8f;
        left = (getWidth() - side) / 2f;
        top = (getHeight() - side) / 2f;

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

            // Amber gold highlight
            pHighlight.setColor(Color.argb(90, 245, 158, 11));
            drawSquareHighlight(canvas, lastFrom, pHighlight);

            pHighlight.setColor(Color.argb(130, 245, 158, 11));
            drawSquareHighlight(canvas, lastTo, pHighlight);

            pStroke.setColor(Color.rgb(245, 158, 11));
            pStroke.setStyle(Paint.Style.STROKE);
            pStroke.setStrokeWidth(sqSize * 0.05f);
            drawSquareHighlight(canvas, lastTo, pStroke);
        }

        // 3. Highlight Checked King (Crimson Radiant Alert)
        if (showCheckIndicator) {
            int checkedKing = game.getKingSquareInCheck();
            if (checkedKing >= 0) {
                pHighlight.setColor(Color.argb(190, 220, 38, 38));
                drawSquareHighlight(canvas, checkedKing, pHighlight);

                pStroke.setColor(Color.rgb(254, 202, 202));
                pStroke.setStyle(Paint.Style.STROKE);
                pStroke.setStrokeWidth(sqSize * 0.08f);
                drawSquareHighlight(canvas, checkedKing, pStroke);
            }
        }

        // 4. Highlight Selected Square (Vibrant Gold Border & Fill)
        if (selected >= 0) {
            pHighlight.setColor(Color.argb(110, 250, 204, 21));
            drawSquareHighlight(canvas, selected, pHighlight);

            pStroke.setColor(Color.rgb(234, 179, 8));
            pStroke.setStyle(Paint.Style.STROKE);
            pStroke.setStrokeWidth(sqSize * 0.07f);
            drawSquareHighlight(canvas, selected, pStroke);
        }

        // 5. Draw Directional Arrow (when not in middle of animation)
        if ((showArrowToMove || showTrajectoryArrow) && !isAnimating) {
            if (hintFromSq >= 0 && hintToSq >= 0) {
                drawMoveArrow(canvas, hintFromSq, hintToSq, Color.argb(200, 16, 185, 129));
            } else if (game.getLastMoveFrom() >= 0 && game.getLastMoveTo() >= 0) {
                drawMoveArrow(canvas, game.getLastMoveFrom(), game.getLastMoveTo(), Color.argb(175, 245, 158, 11));
            }
        }

        // 6. Draw Legal Target Markers
        if (showLegalMoveDots) {
            for (int target : targets) {
                int displayR = isFlipped ? 7 - (target / 8) : target / 8;
                int displayC = isFlipped ? 7 - (target % 8) : target % 8;
                float cx = left + (displayC + 0.5f) * sqSize;
                float cy = top + (displayR + 0.5f) * sqSize;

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
            // If this square is currently being animated away, do not draw it stationary
            if (isAnimating && sq == animFromSq) continue;

            char piece = game.pieceAt(sq);
            if (piece == ChessGame.EMPTY) continue;

            // If this piece is currently shattering into fragments, skip drawing it stationary
            if (captureShatterEffect.shouldHideStationaryPiece(sq, piece)) continue;

            int r = sq / 8;
            int c = sq % 8;
            int displayR = isFlipped ? 7 - r : r;
            int displayC = isFlipped ? 7 - c : c;

            float cx = left + (displayC + 0.5f) * sqSize;
            float cy = top + (displayR + 0.5f) * sqSize;

            drawPiece(canvas, piece, cx, cy, pieceSize);
        }

        // 9. Draw Animating Moving Piece
        if (isAnimating && animPiece != ChessGame.EMPTY && animFromSq >= 0 && animToSq >= 0) {
            int fromR = animFromSq / 8;
            int fromC = animFromSq % 8;
            int fromDispR = isFlipped ? 7 - fromR : fromR;
            int fromDispC = isFlipped ? 7 - fromC : fromC;
            float startX = left + (fromDispC + 0.5f) * sqSize;
            float startY = top + (fromDispR + 0.5f) * sqSize;

            int toR = animToSq / 8;
            int toC = animToSq % 8;
            int toDispR = isFlipped ? 7 - toR : toR;
            int toDispC = isFlipped ? 7 - toC : toC;
            float endX = left + (toDispC + 0.5f) * sqSize;
            float endY = top + (toDispR + 0.5f) * sqSize;

            float curX = startX + (endX - startX) * animFraction;
            float curY = startY + (endY - startY) * animFraction;

            // Clean 2D piece movement with exact matching size and no artificial shadow or elevation offset
            drawPiece(canvas, animPiece, curX, curY, pieceSize);
        }

        // 10. Draw Realistic Capture Shatter Effect (shards flying in attack momentum direction)
        captureShatterEffect.draw(canvas, left, top, sqSize);
    }

    private void drawPiece(Canvas canvas, char piece, float cx, float cy, float size) {
        Drawable d = pieceDrawables.get(piece);
        if (d != null) {
            float half = size / 2f;
            d.setBounds((int) (cx - half), (int) (cy - half), (int) (cx + half), (int) (cy + half));
            d.draw(canvas);
        } else {
            drawPieceGlyph(canvas, piece, cx, cy);
        }
    }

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

    private void drawMoveArrow(Canvas canvas, int fromSq, int toSq) {
        drawMoveArrow(canvas, fromSq, toSq, Color.argb(175, 245, 158, 11));
    }

    private void drawMoveArrow(Canvas canvas, int fromSq, int toSq, int arrowColor) {
        int fromR = fromSq / 8;
        int fromC = fromSq % 8;
        int fromDispR = isFlipped ? 7 - fromR : fromR;
        int fromDispC = isFlipped ? 7 - fromC : fromC;
        float x1 = left + (fromDispC + 0.5f) * sqSize;
        float y1 = top + (fromDispR + 0.5f) * sqSize;

        int toR = toSq / 8;
        int toC = toSq % 8;
        int toDispR = isFlipped ? 7 - toR : toR;
        int toDispC = isFlipped ? 7 - toC : toC;
        float x2 = left + (toDispC + 0.5f) * sqSize;
        float y2 = top + (toDispR + 0.5f) * sqSize;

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

    private void drawSquareHighlight(Canvas canvas, int square, Paint paint) {
        int r = square / 8;
        int c = square % 8;
        int displayR = isFlipped ? 7 - r : r;
        int displayC = isFlipped ? 7 - c : c;
        canvas.drawRect(rect(displayR, displayC), paint);
    }

    private RectF rect(int r, int c) {
        float x = left + c * sqSize;
        float y = top + r * sqSize;
        return new RectF(x, y, x + sqSize, y + sqSize);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!inputEnabled || isAnimating || game == null || game.isGameOver()) return true;

        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            touchStart = squareAt(e.getX(), e.getY());
            return true;
        }

        if (e.getActionMasked() == MotionEvent.ACTION_UP) {
            int end = squareAt(e.getX(), e.getY());
            if (end >= 0) {
                if (touchStart >= 0 && touchStart != end && selected < 0 &&
                        game.isCurrentPlayerPiece(touchStart)) {
                    // Dragged move
                    attemptMove(touchStart, end);
                } else {
                    // Click/tap move
                    handleTap(end);
                }
            }
            touchStart = -1;
            return true;
        }
        return true;
    }

    private void handleTap(int square) {
        if (selected < 0) {
            selectPiece(square);
            return;
        }
        if (square == selected) {
            clearSelection();
            return;
        }
        if (targets.contains(square)) {
            attemptMove(selected, square);
            return;
        }
        selectPiece(square);
    }

    private void selectPiece(int square) {
        if (game.isCurrentPlayerPiece(square)) {
            selected = square;
            targets = new HashSet<>(game.legalTargetsFrom(square));
        } else {
            clearSelection();
        }
        invalidate();
    }

    private void attemptMove(int from, int to) {
        if (game.isPromotionMove(from, to)) {
            if (alwaysPromoteToQueen) {
                executePromotionMove(from, to, 'Q');
                return;
            }
            clearSelection();
            if (listener != null) {
                listener.onPromotionRequested(from, to);
            }
            return;
        }

        animateMove(from, to, () -> {
            ChessGame.MoveEvent event = game.tryMove(from, to);
            clearSelection();
            if (event != null && listener != null) {
                listener.onMoveCompleted(event);
            }
        });
    }

    public void executePromotionMove(int from, int to, char promoPiece) {
        animateMove(from, to, () -> {
            ChessGame.MoveEvent event = game.tryMoveWithPromotion(from, to, promoPiece);
            clearSelection();
            if (event != null && listener != null) {
                listener.onMoveCompleted(event);
            }
        });
    }

    public void animateAiMove(int from, int to, Runnable onComplete) {
        animateMove(from, to, onComplete);
    }

    private void animateMove(int from, int to, Runnable onComplete) {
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

        // Detect if this move is a capture
        char capturedPiece = (game != null) ? game.getCapturedPieceForMove(from, to) : ChessGame.EMPTY;
        int capturedSq = (game != null) ? game.getCapturedSquareForMove(from, to) : -1;
        boolean isCapture = (capturedPiece != ChessGame.EMPTY && capturedSq >= 0);
        boolean[] shatterTriggered = new boolean[]{false};

        moveAnimator = ValueAnimator.ofFloat(0f, 1f);
        moveAnimator.setDuration(240);
        moveAnimator.setInterpolator(new DecelerateInterpolator());
        moveAnimator.addUpdateListener(a -> {
            animFraction = (float) a.getAnimatedValue();

            // When attacker piece collides (65% of the trajectory), trigger shatter animation
            if (isCapture && !shatterTriggered[0] && animFraction >= 0.65f) {
                shatterTriggered[0] = true;
                triggerShatter(from, to, capturedPiece, capturedSq);
            }

            invalidate();
        });
        moveAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                // If capture wasn't triggered during flight (e.g. instant or short move), trigger now
                if (isCapture && !shatterTriggered[0]) {
                    shatterTriggered[0] = true;
                    triggerShatter(from, to, capturedPiece, capturedSq);
                }

                isAnimating = false;
                animFromSq = -1;
                animToSq = -1;
                animPiece = ChessGame.EMPTY;
                invalidate();
                if (onComplete != null) {
                    onComplete.run();
                }
            }
        });
        moveAnimator.start();
    }

    private void triggerShatter(int from, int to, char capturedPiece, int capturedSq) {
        float side = Math.min(getWidth(), getHeight());
        if (sqSize <= 0 && side > 0) {
            sqSize = side / 8f;
            left = (getWidth() - side) / 2f;
            top = (getHeight() - side) / 2f;
        }

        int fromR = from / 8;
        int fromC = from % 8;
        int fromDispR = isFlipped ? 7 - fromR : fromR;
        int fromDispC = isFlipped ? 7 - fromC : fromC;
        float startX = left + (fromDispC + 0.5f) * sqSize;
        float startY = top + (fromDispR + 0.5f) * sqSize;

        int capR = capturedSq / 8;
        int capC = capturedSq % 8;
        int capDispR = isFlipped ? 7 - capR : capR;
        int capDispC = isFlipped ? 7 - capC : capC;
        float targetX = left + (capDispC + 0.5f) * sqSize;
        float targetY = top + (capDispR + 0.5f) * sqSize;

        float pieceSize = sqSize * 0.88f;
        captureShatterEffect.trigger(getContext(), capturedPiece, pieceThemeIndex,
                startX, startY, targetX, targetY, capturedSq, pieceSize, sqSize);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (moveAnimator != null && moveAnimator.isRunning()) {
            moveAnimator.cancel();
        }
        captureShatterEffect.cancel();
    }

    private int squareAt(float x, float y) {
        if (sqSize <= 0 || x < left || y < top || x >= left + 8 * sqSize || y >= top + 8 * sqSize) {
            return -1;
        }
        int displayR = (int) ((y - top) / sqSize);
        int displayC = (int) ((x - left) / sqSize);
        int r = isFlipped ? 7 - displayR : displayR;
        int c = isFlipped ? 7 - displayC : displayC;
        return r * 8 + c;
    }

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
