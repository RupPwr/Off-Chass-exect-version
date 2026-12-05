package com.ruplebs.chass.io;

import android.content.ComponentCallbacks2;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.util.LruCache;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.caverock.androidsvg.SVG;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Manages loading, caching, and circular rendering of the 9 SVG animal profile avatars.
 * Ensures strict aspect ratio preservation, anti-aliased circular masking,
 * zero distortion/clipping, and low memory overhead via a byte-bounded in-memory LRU cache.
 */
public final class AvatarManager {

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

    // Byte-bounded LRU cache (in KB, max 3 MB) for rendered circular bitmaps: key = avatarId + "_" + sizePx
    private static final int CACHE_SIZE_KB = 3072;
    private static final LruCache<String, Bitmap> BITMAP_CACHE = new LruCache<String, Bitmap>(CACHE_SIZE_KB) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return Math.max(1, value.getByteCount() / 1024);
        }
    };

    private AvatarManager() {}

    public static void trimMemory(int level) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
                || level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            BITMAP_CACHE.evictAll();
        } else if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE) {
            BITMAP_CACHE.trimToSize(CACHE_SIZE_KB / 2);
        }
    }

    public static void clearCache() {
        BITMAP_CACHE.evictAll();
    }

    private static int quantizeSizePx(int targetSizePx) {
        int clamped = Math.max(32, Math.min(targetSizePx, 512));
        if (clamped <= 96) return 96;
        if (clamped <= 144) return 144;
        if (clamped <= 192) return 192;
        return 256;
    }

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
     * Renders the raw square SVG Bitmap on demand (not stored separately in cache).
     */
    @Nullable
    public static Bitmap loadRawSvgBitmap(@NonNull Context context, @Nullable String avatarId, int targetSizePx) {
        String safeId = sanitizeAvatarId(avatarId);
        int size = quantizeSizePx(targetSizePx);

        try (InputStream is = context.getAssets().open("avatars/" + safeId + ".svg")) {
            SVG svg = SVG.getFromInputStream(is);
            if (svg == null) {
                return null;
            }

            svg.setDocumentWidth(size);
            svg.setDocumentHeight(size);

            Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            svg.renderToCanvas(canvas);
            return bitmap;
        } catch (Exception | OutOfMemoryError ignored) {
            return null;
        }
    }

    /**
     * Renders the SVG into a high-fidelity, anti-aliased circular profile Bitmap.
     * Caches only the final circular bitmap to minimize memory footprint.
     */
    @Nullable
    public static Bitmap getCircularAvatarBitmap(@NonNull Context context, @Nullable String avatarId, int targetSizePx) {
        String safeId = sanitizeAvatarId(avatarId);
        int size = quantizeSizePx(targetSizePx);
        String cacheKey = safeId + "_" + size;

        Bitmap cached = BITMAP_CACHE.get(cacheKey);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }

        Bitmap raw = loadRawSvgBitmap(context, safeId, size);
        if (raw == null) {
            return null;
        }

        try {
            Bitmap output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(output);

            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            float radius = size / 2.0f;
            canvas.drawCircle(radius, radius, radius, paint);

            paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
            canvas.drawBitmap(raw, 0, 0, paint);

            BITMAP_CACHE.put(cacheKey, output);
            return output;
        } catch (OutOfMemoryError ignored) {
            return null;
        } finally {
            raw.recycle();
        }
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
            return;
        }

        // Safe fallback to default avatar if requested avatar failed
        if (!DEFAULT_AVATAR.equals(sanitizeAvatarId(avatarId))) {
            Bitmap fallback = getCircularAvatarBitmap(context, DEFAULT_AVATAR, targetSizePx);
            if (fallback != null) {
                imageView.setImageBitmap(fallback);
            }
        }
    }
}
