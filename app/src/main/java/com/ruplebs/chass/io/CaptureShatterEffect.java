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
 * Unified, consistent directional Shatter Animation for Chess Piece Captures.
 *
 * When an opponent piece is captured by Pawn, Knight, Bishop, Rook, Queen, or King,
 * the captured piece shatters into realistic geometric fragments that blast outward
 * strictly in the direction of the attacking piece's momentum, calculated dynamically
 * from the attack source and destination squares.
 *
 * Fragments match the captured piece's actual appearance and design.
 * Designed with zero memory churn: pre-tessellated polygon shards, reusable offscreen bitmap,
 * reusable animator, and zero allocation during render frames.
 */
public final class CaptureShatterEffect {

    public static final int SHARD_COUNT = 16;
    public static final long SHATTER_DURATION_MS = 500L;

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
        float forwardSpeed;
        float lateralSpeed;
        float rotSpeed;
        float initialRot;
    }

    private final List<ShardModel> shardModels = new ArrayList<>(SHARD_COUNT);
    private final ShardInstance[] shardInstances = new ShardInstance[SHARD_COUNT];

    private final Paint shardPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF shardDstRect = new RectF();

    private Bitmap pieceBitmap;
    private Canvas bitmapCanvas;
    private final ValueAnimator shatterAnimator;

    private boolean isActive = false;
    private float animProgress = 0f;
    private int shatteringSquare = -1;
    private char shatteredPiece = ChessGame.EMPTY;
    private float currentPieceSize = 0f;

    private float attackDirX = 0f;
    private float attackDirY = -1f;
    private float normalX = 1f;
    private float normalY = 0f;

    private final Random random = new Random();
    private Runnable onInvalidateListener;

    public CaptureShatterEffect() {
        initShardModels();
        for (int i = 0; i < SHARD_COUNT; i++) {
            shardInstances[i] = new ShardInstance();
        }

        // Reusable ValueAnimator to guarantee zero allocations during rapid captures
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
    }

    public void setOnInvalidateListener(Runnable listener) {
        this.onInvalidateListener = listener;
    }

    /**
     * Pre-tessellates a piece into 16 organic geometric shards covering crown, head,
     * collar, torso, waist, and base with zero gaps.
     */
    private void initShardModels() {
        // 0. Crown / Apex Left
        shardModels.add(new ShardModel(0.46f, 0.14f,
                0.50f, 0.05f, 0.38f, 0.16f, 0.50f, 0.20f));

        // 1. Crown / Apex Right
        shardModels.add(new ShardModel(0.54f, 0.14f,
                0.50f, 0.05f, 0.50f, 0.20f, 0.62f, 0.16f));

        // 2. Head Upper Left
        shardModels.add(new ShardModel(0.37f, 0.23f,
                0.38f, 0.16f, 0.24f, 0.22f, 0.36f, 0.32f, 0.50f, 0.20f));

        // 3. Head Upper Right
        shardModels.add(new ShardModel(0.63f, 0.23f,
                0.50f, 0.20f, 0.62f, 0.16f, 0.76f, 0.22f, 0.64f, 0.32f));

        // 4. Head Center / Face
        shardModels.add(new ShardModel(0.50f, 0.31f,
                0.36f, 0.32f, 0.50f, 0.20f, 0.64f, 0.32f, 0.50f, 0.38f));

        // 5. Left Collar / Shoulder
        shardModels.add(new ShardModel(0.28f, 0.34f,
                0.24f, 0.22f, 0.16f, 0.38f, 0.34f, 0.44f, 0.36f, 0.32f));

        // 6. Right Collar / Shoulder
        shardModels.add(new ShardModel(0.72f, 0.34f,
                0.64f, 0.32f, 0.66f, 0.44f, 0.84f, 0.38f, 0.76f, 0.22f));

        // 7. Chest Center Core
        shardModels.add(new ShardModel(0.50f, 0.40f,
                0.36f, 0.32f, 0.50f, 0.38f, 0.64f, 0.32f, 0.66f, 0.44f, 0.50f, 0.52f, 0.34f, 0.44f));

        // 8. Left Mid-Torso
        shardModels.add(new ShardModel(0.26f, 0.50f,
                0.16f, 0.38f, 0.18f, 0.58f, 0.36f, 0.62f, 0.34f, 0.44f));

        // 9. Right Mid-Torso
        shardModels.add(new ShardModel(0.74f, 0.50f,
                0.66f, 0.44f, 0.64f, 0.62f, 0.82f, 0.58f, 0.84f, 0.38f));

        // 10. Center Torso Core
        shardModels.add(new ShardModel(0.50f, 0.55f,
                0.34f, 0.44f, 0.50f, 0.52f, 0.66f, 0.44f, 0.64f, 0.62f, 0.50f, 0.66f, 0.36f, 0.62f));

        // 11. Lower Waist / Flange
        shardModels.add(new ShardModel(0.50f, 0.69f,
                0.18f, 0.58f, 0.22f, 0.76f, 0.78f, 0.76f, 0.82f, 0.58f, 0.64f, 0.62f, 0.50f, 0.66f, 0.36f, 0.62f));

        // 12. Base Top Left
        shardModels.add(new ShardModel(0.34f, 0.81f,
                0.22f, 0.76f, 0.14f, 0.86f, 0.50f, 0.86f, 0.50f, 0.76f));

        // 13. Base Top Right
        shardModels.add(new ShardModel(0.66f, 0.81f,
                0.50f, 0.76f, 0.50f, 0.86f, 0.86f, 0.86f, 0.78f, 0.76f));

        // 14. Base Pedestal Left
        shardModels.add(new ShardModel(0.31f, 0.90f,
                0.14f, 0.86f, 0.10f, 0.95f, 0.50f, 0.95f, 0.50f, 0.86f));

        // 15. Base Pedestal Right
        shardModels.add(new ShardModel(0.69f, 0.90f,
                0.50f, 0.86f, 0.50f, 0.95f, 0.90f, 0.95f, 0.86f, 0.86f));
    }

    /**
     * Triggers the consistent directional shatter animation.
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

        // Cancel running animator without triggering listener resets
        if (shatterAnimator.isRunning()) {
            shatterAnimator.cancel();
        }

        this.shatteredPiece = piece;
        this.shatteringSquare = capturedSquare;
        this.currentPieceSize = pieceSize;
        this.isActive = true;
        this.animProgress = 0f;

        // 1. Prepare piece bitmap without memory churn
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

        // 2. Dynamically calculate exact attack momentum vector from source to destination
        float[] attackVec = calculateAttackVector(fromX, fromY, toX, toY);
        this.attackDirX = attackVec[0];
        this.attackDirY = attackVec[1];

        // Perpendicular vector for natural lateral deflection
        this.normalX = -this.attackDirY;
        this.normalY = this.attackDirX;

        float baseSpeed = sqSize * 2.75f;

        // 3. Initialize physics for each fragment to blast forward along the attack vector
        for (int i = 0; i < SHARD_COUNT; i++) {
            ShardModel model = shardModels.get(i);
            ShardInstance inst = shardInstances[i];

            inst.originX = toX + (model.centroidX - 0.5f) * pieceSize;
            inst.originY = toY + (model.centroidY - 0.5f) * pieceSize;

            // Forward speed is always positive, strictly along the attack momentum
            float forwardVariation = 0.85f + 0.40f * random.nextFloat();
            inst.forwardSpeed = baseSpeed * forwardVariation;

            // Controlled lateral spray (natural ±25° cone spread from center line)
            float lateralBias = (model.centroidX - 0.5f) * 1.1f + (random.nextFloat() - 0.5f) * 0.35f;
            inst.lateralSpeed = baseSpeed * lateralBias * 0.42f;

            inst.initialRot = (random.nextFloat() - 0.5f) * 25f;
            inst.rotSpeed = (random.nextFloat() - 0.5f) * 560f; // Rapid dynamic spin
        }

        shatterAnimator.start();
    }

    /**
     * Renders all flying shards onto the chessboard canvas.
     * Constrained within chessboard boundaries using clean clipping.
     */
    public void draw(Canvas canvas, float boardLeft, float boardTop, float boardSqSize) {
        if (!isActive || pieceBitmap == null || pieceBitmap.isRecycled()) return;

        float t = animProgress;
        float gravity = boardSqSize * 0.28f * t * t;

        // Clean linear fadeout: full opacity during initial impact shock (first 200ms, t < 0.40f),
        // followed by smooth fadeout over the remaining 300ms (t: 0.40f -> 1.0f)
        float alpha = t < 0.40f ? 1.0f : Math.max(0f, 1.0f - (t - 0.40f) / 0.60f);

        // Smooth natural reduction as fragments disintegrate in distance
        float scale = Math.max(0.65f, 1.0f - t * 0.35f);

        canvas.save();
        // Restrict all shatter particles to stay strictly inside the chessboard bounds
        canvas.clipRect(boardLeft, boardTop, boardLeft + 8f * boardSqSize, boardTop + 8f * boardSqSize);

        shardPaint.setAlpha((int) (alpha * 255));

        for (int i = 0; i < SHARD_COUNT; i++) {
            ShardModel model = shardModels.get(i);
            ShardInstance inst = shardInstances[i];

            // Shard flight strictly governed by attack momentum + aerodynamic drag + lateral deflection
            float dragT = t * (1.0f - 0.20f * t);
            float forwardDist = inst.forwardSpeed * dragT;
            float lateralDist = inst.lateralSpeed * dragT;

            float curX = inst.originX + attackDirX * forwardDist + normalX * lateralDist;
            float curY = inst.originY + attackDirY * forwardDist + normalY * lateralDist + gravity;
            float curRot = inst.initialRot + inst.rotSpeed * t;

            canvas.save();
            canvas.translate(curX, curY);
            canvas.rotate(curRot);
            canvas.scale(scale, scale);

            // Shard path centered at local (0, 0)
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

    public static float[] calculateAttackVector(float fromX, float fromY, float toX, float toY) {
        float dx = toX - fromX;
        float dy = toY - fromY;
        float dist = (float) Math.hypot(dx, dy);
        if (dist > 0.001f) {
            return new float[]{dx / dist, dy / dist};
        } else {
            return new float[]{0f, -1f};
        }
    }

    public float getAttackDirX() {
        return attackDirX;
    }

    public float getAttackDirY() {
        return attackDirY;
    }

    public int getShardCount() {
        return SHARD_COUNT;
    }

    public long getDurationMs() {
        return SHATTER_DURATION_MS;
    }

    public int getShatteringSquare() {
        return shatteringSquare;
    }

    public char getShatteredPiece() {
        return shatteredPiece;
    }

    public float getAnimProgress() {
        return animProgress;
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
