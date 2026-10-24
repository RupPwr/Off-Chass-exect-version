package com.ruplebs.chass.io;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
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

    private int boardThemeIndex = 0;
    private int pieceThemeIndex = 0;

    public ThemePreviewBoardView(Context context) {
        this(context, null);
    }

    public ThemePreviewBoardView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        pBorder.setStyle(Paint.Style.STROKE);
        pBorder.setStrokeWidth(3f);
    }

    public void setBoardThemeIndex(int index) {
        if (index >= 0 && index < ChessBoardView.THEMES.length) {
            this.boardThemeIndex = index;
            invalidate();
        }
    }

    public void setPieceThemeIndex(int index) {
        if (index >= 0 && index < PieceThemeManager.THEME_COUNT) {
            this.pieceThemeIndex = index;
            invalidate();
        }
    }

    public void setThemes(int boardIndex, int pieceIndex) {
        if (boardIndex >= 0 && boardIndex < ChessBoardView.THEMES.length) {
            this.boardThemeIndex = boardIndex;
        }
        if (pieceIndex >= 0 && pieceIndex < PieceThemeManager.THEME_COUNT) {
            this.pieceThemeIndex = pieceIndex;
        }
        invalidate();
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
            finalW = w > 0 ? w : 400;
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

        boardRect.set(startX, startY, startX + boardW, startY + boardH);
        float cornerRadius = 14f;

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

                // Draw piece if present
                char piece = PREVIEW_PIECES[r][c];
                if (piece != ' ') {
                    Drawable d = PieceThemeManager.getDrawable(getContext(), piece, pieceThemeIndex);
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
        }

        canvas.restore();

        // 2. Draw border
        pBorder.setColor(colBorder);
        canvas.drawRoundRect(boardRect, cornerRadius, cornerRadius, pBorder);
    }
}
