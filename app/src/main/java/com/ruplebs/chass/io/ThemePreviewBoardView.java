package com.ruplebs.chass.io;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

/**
 * Live 5 columns x 4 rows chessboard preview for Settings.
 * Displays both board theme squares and pieces theme in action.
 */
public final class ThemePreviewBoardView extends View {

    private static final int ROWS = 4;
    private static final int COLS = 5;

    private static final char[][] PREVIEW_PIECES = {
            {'r', 'n', 'b', 'q', 'k'}, // Row 0: Black Officers (Rook, Knight, Bishop, Queen, King)
            {'p', 'p', 'p', 'p', 'p'}, // Row 1: Black Pawns
            {'P', 'P', 'P', 'P', 'P'}, // Row 2: White Pawns
            {'R', 'N', 'B', 'Q', 'K'}  // Row 3: White Officers (Rook, Knight, Bishop, Queen, King)
    };

    private final Paint pSquare = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clipPath = new Path();
    private final RectF boardRect = new RectF();
    private final Drawable[][] cachedDrawables = new Drawable[ROWS][COLS];

    private int boardThemeIndex = 0;
    private int pieceThemeIndex = 0;
    private int cachedPieceTheme = -1;
    private int cachedTargetSizePx = -1;
    private float density = 1f;

    public ThemePreviewBoardView(Context context) {
        this(context, null);
    }

    public ThemePreviewBoardView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        density = getResources().getDisplayMetrics().density;
        pBorder.setStyle(Paint.Style.STROKE);
        pBorder.setStrokeWidth(1.5f * density);
    }

    public void setBoardThemeIndex(int index) {
        if (index >= 0 && index < ChessBoardView.THEMES.length) {
            this.boardThemeIndex = index;
            invalidate();
        }
    }

    public void setPieceThemeIndex(int index) {
        if (index >= 0 && index < PieceThemeManager.THEME_COUNT) {
            if (this.pieceThemeIndex != index) {
                this.pieceThemeIndex = index;
                this.cachedPieceTheme = -1;
            }
            invalidate();
        }
    }

    public void setThemes(int boardIndex, int pieceIndex) {
        if (boardIndex >= 0 && boardIndex < ChessBoardView.THEMES.length) {
            this.boardThemeIndex = boardIndex;
        }
        if (pieceIndex >= 0 && pieceIndex < PieceThemeManager.THEME_COUNT) {
            if (this.pieceThemeIndex != pieceIndex) {
                this.pieceThemeIndex = pieceIndex;
                this.cachedPieceTheme = -1;
            }
        }
        invalidate();
    }

    private void ensureDrawablesLoaded(int targetSizePx) {
        int clamped = Math.max(64, Math.min(targetSizePx, 192));
        if (cachedPieceTheme == pieceThemeIndex && cachedTargetSizePx == clamped) {
            return;
        }
        cachedPieceTheme = pieceThemeIndex;
        cachedTargetSizePx = clamped;
        Context ctx = getContext();
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                char piece = PREVIEW_PIECES[r][c];
                cachedDrawables[r][c] = (piece != ' ')
                        ? PieceThemeManager.getDrawable(ctx, piece, pieceThemeIndex, clamped)
                        : null;
            }
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);

        // Aspect ratio is 5 width : 4 height
        float targetRatio = (float) COLS / (float) ROWS; // 1.25

        int finalW;
        int finalH;

        if (h == 0 || MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            finalW = w > 0 ? w : Math.round(200f * density);
            finalH = (int) (finalW / targetRatio);
        } else {
            float widthBasedH = w / targetRatio;
            if (widthBasedH <= h) {
                finalW = w;
                finalH = (int) widthBasedH;
            } else {
                finalH = h;
                finalW = (int) (h * targetRatio);
            }
        }

        setMeasuredDimension(finalW, finalH);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) return;

        float sqSize = Math.min((float) width / COLS, (float) height / ROWS);
        float boardW = sqSize * COLS;
        float boardH = sqSize * ROWS;
        float startX = (width - boardW) / 2f;
        float startY = (height - boardH) / 2f;

        ensureDrawablesLoaded(Math.round(sqSize * 0.85f));

        boardRect.set(startX, startY, startX + boardW, startY + boardH);
        float cornerRadius = 8f * density;

        clipPath.reset();
        clipPath.addRoundRect(boardRect, cornerRadius, cornerRadius, Path.Direction.CW);

        canvas.save();
        canvas.clipPath(clipPath);

        int[] colors = ChessBoardView.THEMES[boardThemeIndex];
        int colLight = colors[0];
        int colDark = colors[1];
        int colBorder = colors[2];

        // 1. Draw 5x4 Board Squares
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                boolean isLight = ((r + c) % 2 == 0);
                pSquare.setColor(isLight ? colLight : colDark);

                float left = startX + c * sqSize;
                float top = startY + r * sqSize;
                canvas.drawRect(left, top, left + sqSize, top + sqSize, pSquare);

                // Draw cached piece if present
                Drawable d = cachedDrawables[r][c];
                if (d != null) {
                    float pieceSize = sqSize * 0.82f;
                    float cx = left + sqSize / 2f;
                    float cy = top + sqSize / 2f;
                    float half = pieceSize / 2f;
                    d.setBounds((int) (cx - half), (int) (cy - half), (int) (cx + half), (int) (cy + half));
                    d.draw(canvas);
                }
            }
        }

        canvas.restore();

        // 2. Draw border
        pBorder.setColor(colBorder);
        canvas.drawRoundRect(boardRect, cornerRadius, cornerRadius, pBorder);
    }
}
