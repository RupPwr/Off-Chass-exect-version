package com.ruplebs.chass.io;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

/**
 * Clean 4x4 checkered chessboard pattern preview for selection dialogs.
 */
public final class MiniBoardPatternView extends View {

    private static final int GRID = 4;

    private final Paint pSquare = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clipPath = new Path();
    private final RectF rect = new RectF();

    private int themeIndex = 0;
    private boolean isThemeSelected = false;
    private float density = 1f;

    public MiniBoardPatternView(Context context) {
        this(context, null);
    }

    public MiniBoardPatternView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        density = getResources().getDisplayMetrics().density;
        pBorder.setStyle(Paint.Style.STROKE);
        pBorder.setStrokeWidth(1.25f * density);
    }

    public void setThemeIndex(int index) {
        if (index >= 0 && index < ChessBoardView.THEMES.length) {
            this.themeIndex = index;
            invalidate();
        }
    }

    public void setThemeSelected(boolean selected) {
        this.isThemeSelected = selected;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        int side = (h == 0 || MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) ? w : Math.min(w, h);
        if (side <= 0) side = Math.round(46f * density);
        setMeasuredDimension(side, side);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int side = Math.min(getWidth(), getHeight());
        if (side <= 0) return;

        float pad = 1.5f * density;
        float drawSide = side - pad * 2f;
        rect.set(pad, pad, pad + drawSide, pad + drawSide);

        float cornerRadius = 5f * density;
        clipPath.reset();
        clipPath.addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW);

        canvas.save();
        canvas.clipPath(clipPath);

        int[] colors = ChessBoardView.THEMES[themeIndex];
        int colLight = colors[0];
        int colDark = colors[1];
        int colBorder = colors[2];

        float sq = drawSide / (float) GRID;
        for (int r = 0; r < GRID; r++) {
            for (int c = 0; c < GRID; c++) {
                boolean isLight = ((r + c) % 2 == 0);
                pSquare.setColor(isLight ? colLight : colDark);
                float left = pad + c * sq;
                float top = pad + r * sq;
                canvas.drawRect(left, top, left + sq, top + sq, pSquare);
            }
        }

        canvas.restore();

        // Border: Gold accent if selected, else theme border
        if (isThemeSelected) {
            pBorder.setColor(Color.rgb(255, 179, 0)); // Gold
            pBorder.setStrokeWidth(2f * density);
        } else {
            pBorder.setColor(colBorder);
            pBorder.setStrokeWidth(1.25f * density);
        }
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, pBorder);
    }
}
