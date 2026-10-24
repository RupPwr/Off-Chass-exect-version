package com.ruplebs.chass.io;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.animation.DecelerateInterpolator;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Realistic Physics-Based Shatter / Smash Animation Effect for Chess Piece Captures.
 *
 * When an opponent piece is captured by Pawn, Knight, Bishop, Rook, Queen, or King,
 * the captured piece shatters into realistic geometric fragments that blast outward
 * along the attacker's attack momentum vector with natural angular spread, rotation,
 * gravity, and micro-spark particles.
 *
 * Designed with zero memory churn: pre-tessellated polygon shards, reusable offscreen bitmap,
 * and pre-allocated particle pools.
 */
public final class CaptureShatterEffect {

    private static final int SHARD_COUNT = 14;
    private static final int SPARK_COUNT = 10;
    private static final long SHATTER_DURATION_MS = 380L;

    private static class ShardModel {
        final Path localPath = new Path();
        final float centroidX;
        final float centroidY;

        ShardModel(float cx, float cy, float... coords) {
            this.centroidX = cx;
            this.centroidY = cy;
            if (coords.length >= 4) {
                localPath.moveTo(coords[0] - cx, coords[1] - cy);
                for (int i = 2; i < coords.length; i += 2) {
                    localPath.lineTo(coords[i] - cx, coords[i + 1] - cy);
                }
                localPath.close();
            }
        }
    }

    private static class ShardInstance {
        float originX, originY;
        float vx, vy;
        float rotSpeed;
        float initialRot;
        float speedMultiplier;
    }

    private static class SparkInstance {
        float originX, originY;
        float vx, vy;
        float size;
        int color;
    }

    private final List<ShardModel> shardModels = new ArrayList<>(SHARD_COUNT);
    private final ShardInstance[] shardInstances = new ShardInstance[SHARD_COUNT];
    private final SparkInstance[] sparkInstances = new SparkInstance[SPARK_COUNT];

    private final Paint shardPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint sparkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF shardDstRect = new RectF();

    private Bitmap pieceBitmap;
    private Canvas bitmapCanvas;
    private ValueAnimator shatterAnimator;

    private boolean isActive = false;
    private float animProgress = 0f;
    private int shatteringSquare = -1;
    private char shatteredPiece = ChessGame.EMPTY;
    private float currentPieceSize = 0f;

    private final Random random = new Random();
    private Runnable onInvalidateListener;

    public CaptureShatterEffect() {
        initShardModels();
        for (int i = 0; i < SHARD_COUNT; i++) {
            shardInstances[i] = new ShardInstance();
        }
        for (int i = 0; i < SPARK_COUNT; i++) {
            sparkInstances[i] = new SparkInstance();
        }
    }

    public void setOnInvalidateListener(Runnable listener) {
        this.onInvalidateListener = listener;
    }

    /**
     * Pre-tessellates a piece into 14 organic geometric shards covering crown, head,
     * shoulders, torso, core, and base with zero gaps.
     */
    private void initShardModels() {
        // 0. Crown Top / Apex
        shardModels.add(new ShardModel(0.50f, 0.12f,
                0.42f, 0.05f, 0.58f, 0.05f, 0.64f, 0.20f, 0.50f, 0.22f, 0.36f, 0.20f));

        // 1. Crown Left Tip
        shardModels.add(new ShardModel(0.32f, 0.20f,
                0.22f, 0.10f, 0.36f, 0.20f, 0.50f, 0.22f, 0.38f, 0.32f, 0.20f, 0.24f));

        // 2. Crown Right Tip
        shardModels.add(new ShardModel(0.68f, 0.20f,
                0.78f, 0.10f, 0.80f, 0.24f, 0.62f, 0.32f, 0.50f, 0.22f, 0.64f, 0.20f));

        // 3. Head Center Collar
        shardModels.add(new ShardModel(0.50f, 0.32f,
                0.38f, 0.32f, 0.50f, 0.22f, 0.62f, 0.32f, 0.57f, 0.42f, 0.43f, 0.42f));

        // 4. Upper Left Shoulder
        shardModels.add(new ShardModel(0.26f, 0.40f,
                0.16f, 0.26f, 0.38f, 0.32f, 0.43f, 0.42f, 0.35f, 0.52f, 0.14f, 0.46f));

        // 5. Upper Right Shoulder
        shardModels.add(new ShardModel(0.74f, 0.40f,
                0.84f, 0.26f, 0.86f, 0.46f, 0.65f, 0.52f, 0.57f, 0.42f, 0.62f, 0.32f));

        // 6. Center Torso Core
        shardModels.add(new ShardModel(0.50f, 0.48f,
                0.43f, 0.42f, 0.57f, 0.42f, 0.54f, 0.56f, 0.46f, 0.56f));

        // 7. Left Mid-Body
        shardModels.add(new ShardModel(0.28f, 0.58f,
                0.14f, 0.46f, 0.35f, 0.52f, 0.46f, 0.56f, 0.44f, 0.70f, 0.18f, 0.68f));

        // 8. Right Mid-Body
        shardModels.add(new ShardModel(0.72f, 0.58f,
                0.86f, 0.46f, 0.82f, 0.68f, 0.56f, 0.70f, 0.54f, 0.56f, 0.65f, 0.52f));

        // 9. Waist Core
        shardModels.add(new ShardModel(0.50f, 0.63f,
                0.46f, 0.56f, 0.54f, 0.56f, 0.56f, 0.70f, 0.44f, 0.70f));

        // 10. Lower Waist Flange
        shardModels.add(new ShardModel(0.50f, 0.76f,
                0.18f, 0.68f, 0.44f, 0.70f, 0.56f, 0.70f, 0.82f, 0.68f, 0.75f, 0.82f, 0.25f, 0.82f));

        // 11. Base Pedestal Left
        shardModels.add(new ShardModel(0.24f, 0.88f,
                0.10f, 0.94f, 0.25f, 0.82f, 0.40f, 0.82f, 0.38f, 0.94f));

        // 12. Base Pedestal Center
        shardModels.add(new ShardModel(0.50f, 0.88f,
                0.40f, 0.82f, 0.60f, 0.82f, 0.62f, 0.94f, 0.38f, 0.94f));

        // 13. Base Pedestal Right
        shardModels.add(new ShardModel(0.76f, 0.88f,
                0.60f, 0.82f, 0.75f, 0.82f, 0.90f, 0.94f, 0.62f, 0.94f));
    }

    /**
     * Triggers the realistic shatter smash animation.
     *
     * @param context Android context to load piece drawable
     * @param piece The captured chess piece character (e.g. 'p', 'N', 'Q')
     * @param pieceThemeIndex Current piece theme index
     * @param fromX Screen coordinate X of attacking piece start
     * @param fromY Screen coordinate Y of attacking piece start
     * @param toX Screen coordinate X of target piece center
     * @param toY Screen coordinate Y of target piece center
     * @param capturedSquare Board square index (0 to 63) of captured piece
     * @param pieceSize Render size of the chess piece
     * @param sqSize Chessboard square size in pixels
     */
    public void trigger(Context context, char piece, int pieceThemeIndex,
                        float fromX, float fromY, float toX, float toY,
                        int capturedSquare, float pieceSize, float sqSize) {
        if (piece == ChessGame.EMPTY) return;

        // Cancel previous animation if running
        if (shatterAnimator != null && shatterAnimator.isRunning()) {
            shatterAnimator.cancel();
        }

        this.shatteredPiece = piece;
        this.shatteringSquare = capturedSquare;
        this.currentPieceSize = pieceSize;
        this.isActive = true;
        this.animProgress = 0f;

        // 1. Prepare piece bitmap without allocations
        int bmpDim = Math.max(64, Math.round(pieceSize));
        if (pieceBitmap == null || pieceBitmap.getWidth() != bmpDim || pieceBitmap.getHeight() != bmpDim) {
            if (pieceBitmap != null && !pieceBitmap.isRecycled()) {
                pieceBitmap.recycle();
            }
            pieceBitmap = Bitmap.createBitmap(bmpDim, bmpDim, Bitmap.Config.ARGB_8888);
            bitmapCanvas = new Canvas(pieceBitmap);
        } else {
            pieceBitmap.eraseColor(Color.TRANSPARENT);
        }

        Drawable d = PieceThemeManager.getDrawable(context, piece, pieceThemeIndex);
        if (d != null) {
            d.setBounds(0, 0, bmpDim, bmpDim);
            d.draw(bitmapCanvas);
        } else {
            Paint glyphPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            glyphPaint.setTextSize(bmpDim * 0.75f);
            glyphPaint.setTextAlign(Paint.Align.CENTER);
            glyphPaint.setColor(ChessGame.isWhite(piece) ? Color.WHITE : Color.BLACK);
            bitmapCanvas.drawText(String.valueOf(piece), bmpDim / 2f, bmpDim * 0.72f, glyphPaint);
        }

        // 2. Calculate dynamic attack momentum vector from actual source & target coordinates
        float dx = toX - fromX;
        float dy = toY - fromY;
        float dist = (float) Math.hypot(dx, dy);
        float attackDirX = 0f;
        float attackDirY = -1f; // default upward
        if (dist > 0.001f) {
            attackDirX = dx / dist;
            attackDirY = dy / dist;
        }

        boolean isWhitePiece = ChessGame.isWhite(piece);
        int sparkColor = isWhitePiece ? Color.rgb(250, 245, 230) : Color.rgb(75, 85, 99);

        // 3. Initialize physics for each of the 14 shards
        for (int i = 0; i < SHARD_COUNT; i++) {
            ShardModel model = shardModels.get(i);
            ShardInstance inst = shardInstances[i];

            inst.originX = toX + (model.centroidX - 0.5f) * pieceSize;
            inst.originY = toY + (model.centroidY - 0.5f) * pieceSize;

            // Radial burst vector relative to piece center
            float radialX = model.centroidX - 0.5f;
            float radialY = model.centroidY - 0.5f;

            // Combine strong forward attack momentum with natural lateral radial spread
            float combinedVx = attackDirX * 1.55f + radialX * 1.85f;
            float combinedVy = attackDirY * 1.55f + radialY * 1.85f;
            float combinedMag = (float) Math.hypot(combinedVx, combinedVy);
            if (combinedMag > 0.001f) {
                combinedVx /= combinedMag;
                combinedVy /= combinedMag;
            }

            float speedVariation = 0.85f + 0.45f * random.nextFloat();
            float baseSpeed = sqSize * 2.6f * speedVariation;

            inst.vx = combinedVx * baseSpeed;
            inst.vy = combinedVy * baseSpeed;
            inst.initialRot = (random.nextFloat() - 0.5f) * 40f;
            inst.rotSpeed = (random.nextFloat() - 0.5f) * 540f; // Rapid dynamic rotation
            inst.speedMultiplier = 1.0f + 0.3f * random.nextFloat();
        }

        // 4. Initialize micro spark / dust debris particles
        for (int i = 0; i < SPARK_COUNT; i++) {
            SparkInstance spark = sparkInstances[i];
            spark.originX = toX + (random.nextFloat() - 0.5f) * pieceSize * 0.5f;
            spark.originY = toY + (random.nextFloat() - 0.5f) * pieceSize * 0.5f;

            // Wider fan-out for sparkles
            float spreadAngle = (random.nextFloat() - 0.5f) * 1.6f;
            float cos = (float) Math.cos(spreadAngle);
            float sin = (float) Math.sin(spreadAngle);
            float rotatedVx = attackDirX * cos - attackDirY * sin;
            float rotatedVy = attackDirX * sin + attackDirY * cos;

            float sparkSpeed = sqSize * (2.8f + 1.6f * random.nextFloat());
            spark.vx = rotatedVx * sparkSpeed;
            spark.vy = rotatedVy * sparkSpeed;
            spark.size = sqSize * (0.04f + 0.035f * random.nextFloat());
            spark.color = sparkColor;
        }

        // 5. Start smooth 60fps Decelerating ValueAnimator
        shatterAnimator = ValueAnimator.ofFloat(0f, 1f);
        shatterAnimator.setDuration(SHATTER_DURATION_MS);
        shatterAnimator.setInterpolator(new DecelerateInterpolator(1.4f));
        shatterAnimator.addUpdateListener(a -> {
            animProgress = (float) a.getAnimatedValue();
            if (onInvalidateListener != null) {
                onInvalidateListener.run();
            }
        });
        shatterAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                isActive = false;
                shatteringSquare = -1;
                shatteredPiece = ChessGame.EMPTY;
                if (onInvalidateListener != null) {
                    onInvalidateListener.run();
                }
            }
        });
        shatterAnimator.start();
    }

    /**
     * Renders all flying shards and micro-particles onto the chessboard canvas.
     * Constrained within chessboard boundaries using clean clipping.
     */
    public void draw(Canvas canvas, float boardLeft, float boardTop, float boardSqSize) {
        if (!isActive || pieceBitmap == null || pieceBitmap.isRecycled()) return;

        float t = animProgress;
        float gravity = boardSqSize * 0.40f * t * t;

        // Smooth fade-out: solid during impact, fades smoothly in second half
        float alpha = t < 0.40f ? 1.0f : Math.max(0f, 1.0f - (t - 0.40f) / 0.60f);

        // Scale: slight expansion at impact shockwave, then gradual disintegration
        float scale = t < 0.15f ? (1.0f + t * 0.6f) : Math.max(0.48f, 1.09f - (t - 0.15f) * 0.70f);

        canvas.save();
        // Restrict all shatter particles to stay strictly inside the chessboard bounds
        canvas.clipRect(boardLeft, boardTop, boardLeft + 8f * boardSqSize, boardTop + 8f * boardSqSize);

        // 1. Draw Micro Sparks / Impact Dust
        if (alpha > 0.05f) {
            sparkPaint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < SPARK_COUNT; i++) {
                SparkInstance spark = sparkInstances[i];
                float sparkT = Math.min(1f, t * 1.35f);
                float curX = spark.originX + spark.vx * sparkT * (1f - 0.25f * sparkT);
                float curY = spark.originY + spark.vy * sparkT * (1f - 0.25f * sparkT) + gravity * 0.8f;
                float sparkAlpha = Math.max(0f, 1.0f - sparkT);

                sparkPaint.setColor(spark.color);
                sparkPaint.setAlpha((int) (sparkAlpha * 220));
                float r = spark.size * (1f - 0.4f * sparkT);
                canvas.drawCircle(curX, curY, r, sparkPaint);
            }
        }

        // 2. Draw 14 Geometric Shards from Actual Captured Piece Texture
        shardPaint.setAlpha((int) (alpha * 255));
        float bmpWidth = (float) pieceBitmap.getWidth();
        float bmpHeight = (float) pieceBitmap.getHeight();

        for (int i = 0; i < SHARD_COUNT; i++) {
            ShardModel model = shardModels.get(i);
            ShardInstance inst = shardInstances[i];

            // Shard flight with physics drag and gravity
            float dragT = t * (1.0f - 0.32f * t) * inst.speedMultiplier;
            float curX = inst.originX + inst.vx * dragT;
            float curY = inst.originY + inst.vy * dragT + gravity;
            float curRot = inst.initialRot + inst.rotSpeed * t;

            canvas.save();
            canvas.translate(curX, curY);
            canvas.rotate(curRot);
            canvas.scale(scale, scale);

            // Shard path is centered at local (0, 0), matching model.centroid
            float shardPixelScale = currentPieceSize;
            canvas.scale(shardPixelScale, shardPixelScale);
            canvas.clipPath(model.localPath);
            canvas.scale(1f / shardPixelScale, 1f / shardPixelScale);

            // Draw captured piece bitmap with exact region matching this shard
            shardDstRect.set(
                    -model.centroidX * currentPieceSize,
                    -model.centroidY * currentPieceSize,
                    (1f - model.centroidX) * currentPieceSize,
                    (1f - model.centroidY) * currentPieceSize
            );
            canvas.drawBitmap(pieceBitmap, null, shardDstRect, shardPaint);

            canvas.restore();
        }

        canvas.restore();
    }

    public boolean isActive() {
        return isActive;
    }

    public boolean isShatteringSquare(int square) {
        return isActive && shatteringSquare == square;
    }

    public boolean shouldHideStationaryPiece(int square, char pieceOnBoard) {
        return isActive && shatteringSquare == square && pieceOnBoard == shatteredPiece;
    }

    public void cancel() {
        if (shatterAnimator != null && shatterAnimator.isRunning()) {
            shatterAnimator.cancel();
        }
        isActive = false;
        shatteringSquare = -1;
        shatteredPiece = ChessGame.EMPTY;
    }
}
