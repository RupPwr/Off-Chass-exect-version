package com.ruplebs.chass.io;

import android.content.ComponentCallbacks2;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.LruCache;

import androidx.core.content.ContextCompat;

import com.caverock.androidsvg.SVG;

import java.io.InputStream;

public final class PieceThemeManager {

    public static final int THEME_NEO = 0;
    public static final int THEME_ALPHA = 1;
    public static final int THEME_STAUNTON = 2;
    public static final int THEME_MERIDA = 3;
    public static final int THEME_SPATIAL = 4;
    public static final int THEME_FANTASY = 5;
    public static final int THEME_CELTIC = 6;
    public static final int THEME_CHESSNUT = 7;
    public static final int THEME_PIXEL = 8;
    public static final int THEME_PIROUETTI = 9;
    public static final int THEME_GOVERNOR = 10;
    public static final int THEME_CARDINAL = 11;
    public static final int THEME_COUNT = 12;

    public static final String[] THEME_NAMES = {
            "Neo",
            "Alpha",
            "Staunton",
            "Merida",
            "Spatial",
            "Fantasy",
            "Celtic",
            "Chessnut",
            "Pixel",
            "Pirouetti",
            "Governor",
            "Cardinal"
    };

    public static final String[] THEME_FOLDER_NAMES = {
            "neo",
            "alpha",
            "staunton",
            "merida",
            "spatial",
            "fantasy",
            "celtic",
            "chessnut",
            "pixel",
            "pirouetti",
            "governor",
            "cardinal"
    };

    private static final int DEFAULT_RENDER_SIZE_PX = 192;

    // Adaptive byte-bounded cache (in KB): scales cleanly across low-RAM and flagship devices
    private static final int CACHE_SIZE_KB = computeCacheSizeKb();
    private static final LruCache<String, Bitmap> BITMAP_CACHE = new LruCache<String, Bitmap>(CACHE_SIZE_KB) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return Math.max(1, value.getByteCount() / 1024);
        }
    };

    private static int computeCacheSizeKb() {
        long maxMemoryKb = Runtime.getRuntime().maxMemory() / 1024L;
        int targetKb = (int) (maxMemoryKb / 16L);
        return Math.max(2048, Math.min(targetKb, 12288));
    }

    private PieceThemeManager() {}

    public static int getThemeCount() {
        return THEME_COUNT;
    }

    public static String getThemeName(int themeIndex) {
        if (themeIndex >= 0 && themeIndex < THEME_NAMES.length) {
            return THEME_NAMES[themeIndex];
        }
        return THEME_NAMES[0];
    }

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

    private static int quantizeSizePx(int requestedPx) {
        if (requestedPx <= 64) return 64;
        if (requestedPx <= 96) return 96;
        if (requestedPx <= 128) return 128;
        if (requestedPx <= 192) return 192;
        return 256;
    }

    public static String getPieceSvgFileName(char piece) {
        switch (piece) {
            case 'P': return "wP.svg";
            case 'p': return "bP.svg";
            case 'N': return "wN.svg";
            case 'n': return "bN.svg";
            case 'B': return "wB.svg";
            case 'b': return "bB.svg";
            case 'R': return "wR.svg";
            case 'r': return "bR.svg";
            case 'Q': return "wQ.svg";
            case 'q': return "bQ.svg";
            case 'K': return "wK.svg";
            case 'k': return "bK.svg";
            default: return null;
        }
    }

    public static int getDrawableRes(char piece, int themeIndex) {
        switch (themeIndex) {
            case THEME_ALPHA:
                return getAlphaDrawableRes(piece);
            case THEME_NEO:
            default:
                return getNeoDrawableRes(piece);
        }
    }

    public static Drawable getDrawable(Context context, char piece, int themeIndex) {
        return getDrawable(context, piece, themeIndex, DEFAULT_RENDER_SIZE_PX);
    }

    public static Drawable getDrawable(Context context, char piece, int themeIndex, int targetSizePx) {
        if (context == null) return null;

        // Theme 0: Neo (optimized high-res PNG drawables)
        if (themeIndex == THEME_NEO) {
            int resId = getNeoDrawableRes(piece);
            if (resId != 0) {
                try {
                    return ContextCompat.getDrawable(context, resId);
                } catch (Exception ignored) {}
            }
        }

        // Theme 1: Alpha (optimized ola2 drawables)
        if (themeIndex == THEME_ALPHA) {
            int resId = getAlphaDrawableRes(piece);
            if (resId != 0) {
                try {
                    return ContextCompat.getDrawable(context, resId);
                } catch (Exception ignored) {}
            }
        }

        // Themes 2-11 (or fallback): SVG assets loaded via AndroidSVG
        Bitmap bmp = loadSvgBitmap(context, piece, themeIndex, quantizeSizePx(targetSizePx));
        if (bmp != null) {
            return new BitmapDrawable(context.getResources(), bmp);
        }

        // Final fallback to Neo PNG
        int fallbackRes = getNeoDrawableRes(piece);
        if (fallbackRes != 0) {
            try {
                return ContextCompat.getDrawable(context, fallbackRes);
            } catch (Exception ignored) {}
        }
        return null;
    }

    public static Bitmap loadSvgBitmap(Context context, char piece, int themeIndex, int sizePx) {
        if (context == null) return null;
        if (themeIndex < 0 || themeIndex >= THEME_FOLDER_NAMES.length) {
            themeIndex = 0;
        }

        if (themeIndex == THEME_NEO || themeIndex == THEME_ALPHA) {
            int resId = (themeIndex == THEME_ALPHA) ? getAlphaDrawableRes(piece) : getNeoDrawableRes(piece);
            if (resId != 0) {
                Drawable d = ContextCompat.getDrawable(context, resId);
                if (d instanceof BitmapDrawable) {
                    return ((BitmapDrawable) d).getBitmap();
                }
            }
        }

        int safeSize = quantizeSizePx(sizePx);
        String folder = THEME_FOLDER_NAMES[themeIndex];
        String fileName = getPieceSvgFileName(piece);
        if (fileName == null) return null;

        String cacheKey = folder + "_" + piece + "_" + safeSize;
        Bitmap cached = BITMAP_CACHE.get(cacheKey);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }

        String assetPath = "pieces/" + folder + "/" + fileName;
        try (InputStream is = context.getAssets().open(assetPath)) {
            SVG svg = SVG.getFromInputStream(is);
            if (svg == null) return null;

            svg.setDocumentWidth(safeSize);
            svg.setDocumentHeight(safeSize);

            Bitmap bitmap = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            svg.renderToCanvas(canvas);

            BITMAP_CACHE.put(cacheKey, bitmap);
            return bitmap;
        } catch (Exception | OutOfMemoryError ignored) {
            return null;
        }
    }

    private static int getNeoDrawableRes(char piece) {
        switch (piece) {
            case 'P': return R.drawable.neo_wp;
            case 'p': return R.drawable.neo_bp;
            case 'N': return R.drawable.neo_wn;
            case 'n': return R.drawable.neo_bn;
            case 'B': return R.drawable.neo_wb;
            case 'b': return R.drawable.neo_bb;
            case 'R': return R.drawable.neo_wr;
            case 'r': return R.drawable.neo_br;
            case 'Q': return R.drawable.neo_wq;
            case 'q': return R.drawable.neo_bq;
            case 'K': return R.drawable.neo_wk;
            case 'k': return R.drawable.neo_bk;
            default: return 0;
        }
    }

    private static int getAlphaDrawableRes(char piece) {
        switch (piece) {
            case 'P': return R.drawable.ola2_wp;
            case 'p': return R.drawable.ola2_bp;
            case 'N': return R.drawable.ola2_wn;
            case 'n': return R.drawable.ola2_bn;
            case 'B': return R.drawable.ola2_wb;
            case 'b': return R.drawable.ola2_bb;
            case 'R': return R.drawable.ola2_wr;
            case 'r': return R.drawable.ola2_br;
            case 'Q': return R.drawable.ola2_wq;
            case 'q': return R.drawable.ola2_bq;
            case 'K': return R.drawable.ola2_wk;
            case 'k': return R.drawable.ola2_bk;
            default: return 0;
        }
    }
}
