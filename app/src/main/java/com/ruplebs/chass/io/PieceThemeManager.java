package com.ruplebs.chass.io;

import android.content.Context;
import android.graphics.drawable.Drawable;

import androidx.core.content.ContextCompat;

public final class PieceThemeManager {

    public static final int THEME_NEO = 0;
    public static final int THEME_CLASSIC = 1;
    public static final int THEME_ALPHA = 2;
    public static final int THEME_WOODCRAFT = 3;
    public static final int THEME_OBSIDIAN = 4;
    public static final int THEME_COUNT = 5;

    public static final String[] THEME_NAMES = {
            "Neo",
            "Classic",
            "Alpha",
            "Woodcraft",
            "Obsidian"
    };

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

    public static int getDrawableRes(char piece, int themeIndex) {
        switch (themeIndex) {
            case THEME_CLASSIC:
                return getClassicDrawableRes(piece);
            case THEME_ALPHA:
                return getAlphaDrawableRes(piece);
            case THEME_WOODCRAFT:
                return getWoodcraftDrawableRes(piece);
            case THEME_OBSIDIAN:
                return getObsidianDrawableRes(piece);
            case THEME_NEO:
            default:
                return getNeoDrawableRes(piece);
        }
    }

    public static Drawable getDrawable(Context context, char piece, int themeIndex) {
        if (context == null) return null;
        int resId = getDrawableRes(piece, themeIndex);
        if (resId == 0) return null;
        try {
            return ContextCompat.getDrawable(context, resId);
        } catch (Exception ignored) {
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

    private static int getClassicDrawableRes(char piece) {
        switch (piece) {
            case 'P': return R.drawable.piece_pawn_white;
            case 'p': return R.drawable.piece_pawn_black;
            case 'N': return R.drawable.piece_knight_white;
            case 'n': return R.drawable.piece_knight_black;
            case 'B': return R.drawable.piece_bishop_white;
            case 'b': return R.drawable.piece_bishop_black;
            case 'R': return R.drawable.piece_rook_white;
            case 'r': return R.drawable.piece_rook_black;
            case 'Q': return R.drawable.piece_queen_white;
            case 'q': return R.drawable.piece_queen_black;
            case 'K': return R.drawable.piece_king_white;
            case 'k': return R.drawable.piece_king_black;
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

    private static int getWoodcraftDrawableRes(char piece) {
        switch (piece) {
            case 'P': return R.drawable.wood_wp;
            case 'p': return R.drawable.wood_bp;
            case 'N': return R.drawable.wood_wn;
            case 'n': return R.drawable.wood_bn;
            case 'B': return R.drawable.wood_wb;
            case 'b': return R.drawable.wood_bb;
            case 'R': return R.drawable.wood_wr;
            case 'r': return R.drawable.wood_br;
            case 'Q': return R.drawable.wood_wq;
            case 'q': return R.drawable.wood_bq;
            case 'K': return R.drawable.wood_wk;
            case 'k': return R.drawable.wood_bk;
            default: return 0;
        }
    }

    private static int getObsidianDrawableRes(char piece) {
        switch (piece) {
            case 'P': return R.drawable.obsidian_wp;
            case 'p': return R.drawable.obsidian_bp;
            case 'N': return R.drawable.obsidian_wn;
            case 'n': return R.drawable.obsidian_bn;
            case 'B': return R.drawable.obsidian_wb;
            case 'b': return R.drawable.obsidian_bb;
            case 'R': return R.drawable.obsidian_wr;
            case 'r': return R.drawable.obsidian_br;
            case 'Q': return R.drawable.obsidian_wq;
            case 'q': return R.drawable.obsidian_bq;
            case 'K': return R.drawable.obsidian_wk;
            case 'k': return R.drawable.obsidian_bk;
            default: return 0;
        }
    }
}
