package com.ruplebs.chass.io;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.util.Log;
import android.util.LruCache;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.drawable.RoundedBitmapDrawable;
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory;

import com.caverock.androidsvg.SVG;
import com.caverock.androidsvg.SVGParseException;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Manages loading, caching, and circular rendering of the 9 SVG animal profile avatars.
 * Ensures strict aspect ratio preservation, anti-aliased circular masking,
 * zero distortion/clipping, and instantaneous performance via an in-memory LRU cache.
 */
public final class AvatarManager {

    private static final String TAG = "AvatarManager";

    public static final String AVATAR_LION = "avatar_lion";
    public static final String AVATAR_BEAR = "avatar_bear";
    public static final String AVATAR_CAT = "avatar_cat";
    public static final String AVATAR_DOG = "avatar_dog";
    public static final String AVATAR_FOX = "avatar_fox";
    public static final String AVATAR_OWL = "avatar_owl";
    public static final String AVATAR_PANDA = "avatar_panda";
    public static final String AVATAR_PENGUIN = "avatar_penguin";
    public static final String AVATAR_RABBIT = "avatar_rabbit";

    public static final String DEFAULT_AVATAR = AVATAR_LION;

    public static class AvatarInfo {
        private final String id;
        private final String name;
        private final String title;

        public AvatarInfo(String id, String name, String title) {
            this.id = id;
            this.name = name;
            this.title = title;
        }

        public String getId() { return id; }
        public String getName() { return name; }
        public String getTitle() { return title; }
    }

    private static final Map<String, AvatarInfo> AVATAR_REGISTRY;
    private static final List<AvatarInfo> AVATAR_LIST;

    static {
        Map<String, AvatarInfo> map = new LinkedHashMap<>();
        map.put(AVATAR_LION, new AvatarInfo(AVATAR_LION, "Lion", "King of the Board"));
        map.put(AVATAR_BEAR, new AvatarInfo(AVATAR_BEAR, "Bear", "Mighty Tactician"));
        map.put(AVATAR_CAT, new AvatarInfo(AVATAR_CAT, "Cat", "Clever Strategist"));
        map.put(AVATAR_DOG, new AvatarInfo(AVATAR_DOG, "Dog", "Loyal Challenger"));
        map.put(AVATAR_FOX, new AvatarInfo(AVATAR_FOX, "Fox", "Cunning Master"));
        map.put(AVATAR_OWL, new AvatarInfo(AVATAR_OWL, "Owl", "Wise Grandmaster"));
        map.put(AVATAR_PANDA, new AvatarInfo(AVATAR_PANDA, "Panda", "Zen Defender"));
        map.put(AVATAR_PENGUIN, new AvatarInfo(AVATAR_PENGUIN, "Penguin", "Cool Gambiter"));
        map.put(AVATAR_RABBIT, new AvatarInfo(AVATAR_RABBIT, "Rabbit", "Speedy Attacker"));

        AVATAR_REGISTRY = Collections.unmodifiableMap(map);
        AVATAR_LIST = Collections.unmodifiableList(new ArrayList<>(map.values()));
    }

    // Memory cache for rendered circular bitmaps: key = avatarId + "_" + sizePx
    private static final Map<String, Bitmap> BITMAP_CACHE = Collections.synchronizedMap(
            new LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Bitmap> eldest) {
                    return size() > 36;
                }
            }
    );

    private AvatarManager() {}

    /**
     * Returns the unmodifiable list of all 9 avatar descriptions.
     */
    public static List<AvatarInfo> getAllAvatars() {
        return AVATAR_LIST;
    }

    /**
     * Checks if the given avatar ID exists in the registry.
     */
    public static boolean isValidAvatarId(@Nullable String avatarId) {
        return avatarId != null && AVATAR_REGISTRY.containsKey(avatarId);
    }

    /**
     * Resolves an avatar ID safely, returning DEFAULT_AVATAR if null or unrecognized.
     */
    @NonNull
    public static String sanitizeAvatarId(@Nullable String avatarId) {
        if (isValidAvatarId(avatarId)) {
            return avatarId;
        }
        return DEFAULT_AVATAR;
    }

    /**
     * Returns human-readable display name for the avatar (e.g. "Lion").
     */
    @NonNull
    public static String getAvatarDisplayName(@Nullable String avatarId) {
        AvatarInfo info = AVATAR_REGISTRY.get(sanitizeAvatarId(avatarId));
        return (info != null) ? info.getName() : "Lion";
    }

    /**
     * Returns human-readable title for the avatar (e.g. "King of the Board").
     */
    @NonNull
    public static String getAvatarTitle(@Nullable String avatarId) {
        AvatarInfo info = AVATAR_REGISTRY.get(sanitizeAvatarId(avatarId));
        return (info != null) ? info.getTitle() : "Chess Player";
    }

    /**
     * Loads the raw square Bitmap rendered from the SVG asset.
     */
    @Nullable
    public static Bitmap loadRawSvgBitmap(@NonNull Context context, @Nullable String avatarId, int targetSizePx) {
        String safeId = sanitizeAvatarId(avatarId);
        int size = Math.max(32, Math.min(targetSizePx, 1024));
        String cacheKey = "raw_" + safeId + "_" + size;

        Bitmap cached = BITMAP_CACHE.get(cacheKey);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }

        try (InputStream is = context.getAssets().open("avatars/" + safeId + ".svg")) {
            SVG svg = SVG.getFromInputStream(is);
            if (svg == null) {
                Log.w(TAG, "SVG parse returned null for " + safeId);
                return null;
            }

            svg.setDocumentWidth(size);
            svg.setDocumentHeight(size);

            Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            svg.renderToCanvas(canvas);

            BITMAP_CACHE.put(cacheKey, bitmap);
            return bitmap;
        } catch (SVGParseException e) {
            Log.e(TAG, "Failed to parse SVG: " + safeId, e);
        } catch (Exception e) {
            Log.e(TAG, "Failed to load SVG asset: " + safeId, e);
        }
        return null;
    }

    /**
     * Renders the SVG into a high-fidelity, anti-aliased circular profile Bitmap.
     * The square gradient background is smoothly clipped into a perfect circle with zero distortion.
     */
    @Nullable
    public static Bitmap getCircularAvatarBitmap(@NonNull Context context, @Nullable String avatarId, int targetSizePx) {
        String safeId = sanitizeAvatarId(avatarId);
        int size = Math.max(32, Math.min(targetSizePx, 1024));
        String cacheKey = "circle_" + safeId + "_" + size;

        Bitmap cached = BITMAP_CACHE.get(cacheKey);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }

        Bitmap raw = loadRawSvgBitmap(context, safeId, size);
        if (raw == null) {
            return null;
        }

        Bitmap output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        float radius = size / 2.0f;
        canvas.drawCircle(radius, radius, radius, paint);

        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        canvas.drawBitmap(raw, 0, 0, paint);

        BITMAP_CACHE.put(cacheKey, output);
        return output;
    }

    /**
     * Loads the circular avatar directly into an ImageView, clearing any default tint list/color filter.
     */
    public static void loadAvatarIntoImageView(@NonNull Context context, @Nullable String avatarId, @NonNull ImageView imageView, int targetSizePx) {
        imageView.setColorFilter(null);
        imageView.setImageTintList(null);

        Bitmap circle = getCircularAvatarBitmap(context, avatarId, targetSizePx);
        if (circle != null) {
            imageView.setImageBitmap(circle);
        } else {
            // Safe fallback
            RoundedBitmapDrawable rbd = RoundedBitmapDrawableFactory.create(context.getResources(),
                    loadRawSvgBitmap(context, DEFAULT_AVATAR, targetSizePx));
            rbd.setCircular(true);
            rbd.setAntiAlias(true);
            imageView.setImageDrawable(rbd);
        }
    }
}
