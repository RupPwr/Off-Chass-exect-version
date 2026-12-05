package com.ruplebs.chass.io;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * चेस इंजन (Grandmaster-Calibrated High-Performance Chess Engine):
 * 300 से 2100 Elo लेवल्स के लिए उच्च-प्रदर्शन वाला चेस इंजन।
 * यह जोब्रिस्ट हैशिंग (Zobrist Hashing), 65K ट्रांसपोज़िशन टेबल (Transposition Table),
 * किलर मूव्स एवं हिस्ट्री ह्यूरिस्टिक (Killer & History Heuristics), नल मूव प्रूनिंग (Null Move Pruning),
 * लेट मूव रिडक्शन (Late Move Reductions), डेल्टा प्रूनिंग से युक्त क्विएसेंस सर्च,
 * टेपर्ड इवैल्यूएशन (Tapered Midgame/Endgame Phase Evaluation), किंग सेफ्टी एवं ओपनिंग बुक
 * के माध्यम से हर स्तर पर वास्तविक और तीक्ष्ण खेल प्रदर्शित करता है।
 */
public final class ChessEngine {

    private static final Random RNG = new Random();

    // मोहरों के सेंटीपॉन मानक मान (Material piece values in centipawns)
    private static final int VAL_PAWN = 100;
    private static final int VAL_KNIGHT = 320;
    private static final int VAL_BISHOP = 330;
    private static final int VAL_ROOK = 500;
    private static final int VAL_QUEEN = 900;
    private static final int VAL_KING = 20000;

    // पीस-स्क्वायर टेबल्स (White perspective, square 0 = a8, 63 = h1)
    private static final int[] PST_PAWN_MG = {
         0,  0,  0,  0,  0,  0,  0,  0,
        50, 50, 50, 50, 50, 50, 50, 50,
        10, 10, 20, 30, 30, 20, 10, 10,
         5,  5, 10, 25, 25, 10,  5,  5,
         0,  0,  0, 20, 20,  0,  0,  0,
         5, -5,-10,  0,  0,-10, -5,  5,
         5, 10, 10,-20,-20, 10, 10,  5,
         0,  0,  0,  0,  0,  0,  0,  0
    };

    private static final int[] PST_PAWN_EG = {
          0,  0,  0,  0,  0,  0,  0,  0,
        120,120,120,120,120,120,120,120,
         80, 80, 80, 80, 80, 80, 80, 80,
         50, 50, 50, 50, 50, 50, 50, 50,
         30, 30, 30, 30, 30, 30, 30, 30,
         15, 15, 15, 15, 15, 15, 15, 15,
          0,  0,  0,  0,  0,  0,  0,  0,
          0,  0,  0,  0,  0,  0,  0,  0
    };

    private static final int[] PST_KNIGHT = {
        -50,-40,-30,-30,-30,-30,-40,-50,
        -40,-20,  0,  0,  0,  0,-20,-40,
        -30,  0, 10, 15, 15, 10,  0,-30,
        -30,  5, 15, 20, 20, 15,  5,-30,
        -30,  0, 15, 20, 20, 15,  0,-30,
        -30,  5, 10, 15, 15, 10,  5,-30,
        -40,-20,  0,  5,  5,  0,-20,-40,
        -50,-40,-30,-30,-30,-30,-40,-50
    };

    private static final int[] PST_BISHOP = {
        -20,-10,-10,-10,-10,-10,-10,-20,
        -10,  0,  0,  0,  0,  0,  0,-10,
        -10,  0,  5, 10, 10,  5,  0,-10,
        -10,  5,  5, 10, 10,  5,  5,-10,
        -10,  0, 10, 10, 10, 10,  0,-10,
        -10, 10, 10, 10, 10, 10, 10,-10,
        -10,  5,  0,  0,  0,  0,  5,-10,
        -20,-10,-10,-10,-10,-10,-10,-20
    };

    private static final int[] PST_ROOK = {
          0,  0,  0,  0,  0,  0,  0,  0,
          5, 10, 10, 10, 10, 10, 10,  5,
         -5,  0,  0,  0,  0,  0,  0, -5,
         -5,  0,  0,  0,  0,  0,  0, -5,
         -5,  0,  0,  0,  0,  0,  0, -5,
         -5,  0,  0,  0,  0,  0,  0, -5,
         -5,  0,  0,  0,  0,  0,  0, -5,
          0,  0,  0,  5,  5,  0,  0,  0
    };

    private static final int[] PST_QUEEN = {
        -20,-10,-10, -5, -5,-10,-10,-20,
        -10,  0,  0,  0,  0,  0,  0,-10,
        -10,  0,  5,  5,  5,  5,  0,-10,
         -5,  0,  5,  5,  5,  5,  0, -5,
          0,  0,  5,  5,  5,  5,  0, -5,
        -10,  5,  5,  5,  5,  5,  0,-10,
        -10,  0,  5,  0,  0,  0,  0,-10,
        -20,-10,-10, -5, -5,-10,-10,-20
    };

    private static final int[] PST_KING_MID = {
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -20,-30,-30,-40,-40,-30,-30,-20,
        -10,-20,-20,-20,-20,-20,-20,-10,
         20, 20,  0,  0,  0,  0, 20, 20,
         20, 30, 10,  0,  0, 10, 30, 20
    };

    private static final int[] PST_KING_END = {
        -20,-10,-10,-10,-10,-10,-10,-20,
        -10,  0, 10, 10, 10, 10,  0,-10,
        -10, 10, 20, 25, 25, 20, 10,-10,
        -10, 10, 25, 30, 30, 25, 10,-10,
        -10, 10, 25, 30, 30, 25, 10,-10,
        -10, 10, 20, 25, 25, 20, 10,-10,
        -10,  0, 10, 10, 10, 10,  0,-10,
        -20,-10,-10,-10,-10,-10,-10,-20
    };

    // जोब्रिस्ट हैशिंग टेबल और स्थिरांक (Zobrist Hash Table & Constants)
    private static final long[][] ZOBRIST_PIECES = new long[12][64];
    private static final long ZOBRIST_BLACK;
    private static final long[] ZOBRIST_CASTLE = new long[16];
    private static final long[] ZOBRIST_EP = new long[9];

    static {
        Random zRng = new Random(0x4368657373456EL); // "ChessEn" नियतात्मक बीज (Deterministic Seed)
        for (int p = 0; p < 12; p++) {
            for (int sq = 0; sq < 64; sq++) {
                ZOBRIST_PIECES[p][sq] = zRng.nextLong();
            }
        }
        ZOBRIST_BLACK = zRng.nextLong();
        for (int c = 0; c < 16; c++) {
            ZOBRIST_CASTLE[c] = zRng.nextLong();
        }
        for (int ep = 0; ep < 9; ep++) {
            ZOBRIST_EP[ep] = zRng.nextLong();
        }
    }

    // ट्रांसपोज़िशन टेबल (Transposition Table) - 65,536 प्रविष्टियाँ (लाज़ी आवंटन ताकि लो-RAM डिवाइस पर मेमोरी बचे)
    private static final int TT_SIZE = 1 << 16;
    private static final int TT_MASK = TT_SIZE - 1;
    private static long[] ttKey;
    private static int[] ttDepth;
    private static int[] ttScore;
    private static byte[] ttFlag;
    private static int[] ttBestFrom;
    private static int[] ttBestTo;
    private static char[] ttBestPromo;

    private static final byte TT_FLAG_EXACT = 0;
    private static final byte TT_FLAG_LOWER = 1; // बीटा कटऑफ (Beta Cutoff)
    private static final byte TT_FLAG_UPPER = 2; // अल्फा कटऑफ (Alpha Cutoff)

    // किलर मूव्स और हिस्ट्री ह्यूरिस्टिक (Killer Moves & History Heuristic Tables)
    private static final int MAX_SEARCH_DEPTH = 32;
    private static final int[][] killerFrom = new int[MAX_SEARCH_DEPTH][2];
    private static final int[][] killerTo = new int[MAX_SEARCH_DEPTH][2];
    private static final int[][] historyScores = new int[64][64];
    private static final int[] CENTER_SQUARES = {27, 28, 35, 36}; // d5, e5, d4, e4

    private static void ensureTablesAllocated() {
        if (ttKey == null) {
            ttKey = new long[TT_SIZE];
            ttDepth = new int[TT_SIZE];
            ttScore = new int[TT_SIZE];
            ttFlag = new byte[TT_SIZE];
            ttBestFrom = new int[TT_SIZE];
            ttBestTo = new int[TT_SIZE];
            ttBestPromo = new char[TT_SIZE];
        }
    }

    /**
     * Releases transposition table memory when the system is under memory pressure.
     */
    public static synchronized void releaseTables() {
        ttKey = null;
        ttDepth = null;
        ttScore = null;
        ttFlag = null;
        ttBestFrom = null;
        ttBestTo = null;
        ttBestPromo = null;
    }

    // मास्टर ओपनिंग बुक (Master Opening Book for 300+ Elo)
    private static final Map<String, String[]> OPENING_BOOK = new HashMap<>();

    static {
        OPENING_BOOK.put("", new String[]{"e2e4", "d2d4", "g1f3", "c2c4"});
        OPENING_BOOK.put("e2e4", new String[]{"e7e5", "c7c5", "e7e6", "c7c6"});
        OPENING_BOOK.put("e2e4 e7e5", new String[]{"g1f3", "b1c3", "f1c4"});
        OPENING_BOOK.put("e2e4 e7e5 g1f3", new String[]{"b8c6", "g8f6"});
        OPENING_BOOK.put("e2e4 e7e5 g1f3 b8c6", new String[]{"f1b5", "f1c4", "d2d4"});
        OPENING_BOOK.put("e2e4 e7e5 g1f3 b8c6 f1c4", new String[]{"f8c5", "g8f6"});
        OPENING_BOOK.put("e2e4 e7e5 g1f3 b8c6 f1b5", new String[]{"a7a6", "g8f6"});
        OPENING_BOOK.put("e2e4 c7c5", new String[]{"g1f3", "b1c3", "c2c3"});
        OPENING_BOOK.put("e2e4 c7c5 g1f3", new String[]{"d7d6", "b8c6", "e7e6"});
        OPENING_BOOK.put("e2e4 c7c5 g1f3 d7d6", new String[]{"d2d4"});
        OPENING_BOOK.put("e2e4 c7c5 g1f3 d7d6 d2d4", new String[]{"c5d4"});
        OPENING_BOOK.put("e2e4 e7e6", new String[]{"d2d4"});
        OPENING_BOOK.put("e2e4 e7e6 d2d4", new String[]{"d7d5"});
        OPENING_BOOK.put("e2e4 e7e6 d2d4 d7d5", new String[]{"b1c3", "b1d2", "e4e5"});
        OPENING_BOOK.put("e2e4 c7c6", new String[]{"d2d4"});
        OPENING_BOOK.put("e2e4 c7c6 d2d4", new String[]{"d7d5"});
        OPENING_BOOK.put("e2e4 c7c6 d2d4 d7d5", new String[]{"b1c3", "e4e5"});
        OPENING_BOOK.put("d2d4", new String[]{"d7d5", "g8f6"});
        OPENING_BOOK.put("d2d4 d7d5", new String[]{"c2c4", "g1f3", "e2e3"});
        OPENING_BOOK.put("d2d4 d7d5 c2c4", new String[]{"e7e6", "c7c6", "d5c4"});
        OPENING_BOOK.put("d2d4 d7d5 c2c4 e7e6", new String[]{"b1c3", "g1f3"});
        OPENING_BOOK.put("d2d4 g8f6", new String[]{"c2c4", "g1f3"});
        OPENING_BOOK.put("d2d4 g8f6 c2c4", new String[]{"e7e6", "g7g6"});
        OPENING_BOOK.put("c2c4", new String[]{"e7e5", "c7c5", "g8f6", "e7e6"});
        OPENING_BOOK.put("g1f3", new String[]{"d7d5", "g8f6", "c7c5"});
    }

    /**
     * एलो प्रोफाइल डेटा क्लास (Elo Profile Data Class):
     * प्रत्येक विशिष्ट Elo स्तर के लिए व्यक्तिगत मापदंड (Parameters) निर्धारित करता है।
     */
    public static final class EloProfile {
        public final int elo;
        public final String title;
        public final int maxSearchDepth;
        public final long timeBudgetMs;
        public final double blunderChance;
        public final double mistakeChance;
        public final int maxCentipawnLoss;
        public final double freeCaptureMissChance;
        public final double mateInOneDetectChance;
        public final int evalNoise;
        public final boolean useQuiescence;
        public final int quiescenceDepth;
        public final double positionalWeight;

        public EloProfile(int elo, String title, int maxSearchDepth, long timeBudgetMs,
                          double blunderChance, double mistakeChance, int maxCentipawnLoss,
                          double freeCaptureMissChance, double mateInOneDetectChance,
                          int evalNoise, boolean useQuiescence, int quiescenceDepth,
                          double positionalWeight) {
            this.elo = elo;
            this.title = title;
            this.maxSearchDepth = maxSearchDepth;
            this.timeBudgetMs = timeBudgetMs;
            this.blunderChance = blunderChance;
            this.mistakeChance = mistakeChance;
            this.maxCentipawnLoss = maxCentipawnLoss;
            this.freeCaptureMissChance = freeCaptureMissChance;
            this.mateInOneDetectChance = mateInOneDetectChance;
            this.evalNoise = evalNoise;
            this.useQuiescence = useQuiescence;
            this.quiescenceDepth = quiescenceDepth;
            this.positionalWeight = positionalWeight;
        }
    }

    /**
     * सभी Elo स्तरों की अलग-अलग और सटीक कैलिब्रेटेड कॉन्फ़िगरेशन तालिका।
     */
    private static final Map<Integer, EloProfile> PROFILES = new HashMap<>();

    static {
        // 1. Beginner Elo (100 - 200: बैकवर्ड कम्पैटिबिलिटी प्रोफाइल)
        addProfile(100, "Noob", 1, 100, 0.60, 0.30, 850, 0.70, 0.15, 300, false, 0, 0.05);
        addProfile(200, "Decent", 2, 140, 0.20, 0.15, 300, 0.20, 0.40, 100, true, 1, 0.12);

        // 2. Base Playable Difficulty: 300 - 500 (साफ-सुथरा, बुनियादी टैक्टिक्स और कैप्चर समझ)
        addProfile(300, "Competent", 2, 180, 0.03, 0.08, 60, 0.0, 0.75, 20, true, 2, 0.25);
        addProfile(400, "Skillful", 3, 230, 0.015, 0.04, 40, 0.0, 0.88, 12, true, 2, 0.35);
        addProfile(500, "High Level", 3, 290, 0.005, 0.015, 25, 0.0, 0.95, 6, true, 3, 0.45);

        // 3. Intermediate & Club Elo: 600 - 1100 (किंग सेफ्टी, 0% ब्लंडर, गहरी सामरिक गणना)
        addProfile(600, "Ultra Level", 4, 350, 0.0, 0.0, 0, 0.0, 1.0, 0, true, 3, 0.55);
        addProfile(700, "Extreme", 4, 410, 0.0, 0.0, 0, 0.0, 1.0, 0, true, 4, 0.65);
        addProfile(800, "Expert", 5, 470, 0.0, 0.0, 0, 0.0, 1.0, 0, true, 4, 0.75);
        addProfile(900, "Master Level", 5, 540, 0.0, 0.0, 0, 0.0, 1.0, 0, true, 5, 0.82);
        addProfile(1000, "Advanced Master", 6, 600, 0.0, 0.0, 0, 0.0, 1.0, 0, true, 5, 0.88);
        addProfile(1100, "Candidate Specialist", 6, 660, 0.0, 0.0, 0, 0.0, 1.0, 0, true, 6, 0.91);

        // 4. Strong Club & Competitor Elo: 1200 - 1500 (शून्य ब्लंडर, गहरी सामरिक गणना)
        addProfile(1200, "Tactical Specialist", 6, 720, 0.0, 0.0, 0, 0.0, 1.0, 0, true, 6, 0.94);
        addProfile(1300, "Strategic Competitor", 7, 780, 0.0, 0.0, 0, 0.0, 1.0, 0, true, 7, 0.96);
        addProfile(1400, "Championship Club", 7, 840, 0.0, 0.0, 0, 0.0, 1.0, 0, true, 7, 0.975);
        addProfile(1500, "Master Candidate", 7, 890, 0.0, 0.0, 0, 0.0, 1.0, 0, true, 7, 0.985);

        // 5. Elite Level: 1600 - 1900 (ओपनिंग बुक, टेपर्ड एंडगेम, शुद्ध गणना)
        addProfile(1600, "Elite Tactical", 7, 930, 0.0, 0.0, 0, 0.0, 1.0, 0, true, 8, 0.992);
        addProfile(1700, "Elite Strategic", 8, 970, 0.0, 0.0, 0, 0.0, 1.0, 0, true, 8, 0.996);
        addProfile(1800, "Elite Master", 8, 1000, 0.0, 0.0, 0, 0.0, 1.0, 0, true, 9, 0.998);
        addProfile(1900, "Super Elite", 8, 1030, 0.0, 0.0, 0, 0.0, 1.0, 0, true, 9, 1.00);

        // 6. Grandmaster & Maximum Difficulty: 2000 - 2100 (शीर्ष AI शक्ति, नल मूव प्रूनिंग)
        addProfile(2000, "Grandmaster-style", 8, 1060, 0.0, 0.0, 0, 0.0, 1.0, 0, true, 10, 1.00);
        addProfile(2100, "Maximum Difficulty", 8, 1100, 0.0, 0.0, 0, 0.0, 1.0, 0, true, 12, 1.00);

        // सीमा और सुरक्षित डिफ़ॉल्ट प्रोफाइल्स (0 और 2200 Elo)
        addProfile(0, "Absolute Beginner", 1, 80, 0.75, 0.25, 950, 0.80, 0.10, 350, false, 0, 0.0);
        addProfile(2200, "Peak Engine", 8, 1150, 0.0, 0.0, 0, 0.0, 1.0, 0, true, 12, 1.00);
    }

    /**
     * प्रोफाइल जोड़ने की आंतरिक सहायक विधि।
     */
    private static void addProfile(int elo, String title, int depth, long timeMs,
                                   double blunder, double mistake, int maxCpLoss,
                                   double freeMiss, double mateDetect, int noise,
                                   boolean useQ, int qDepth, double posWeight) {
        PROFILES.put(elo, new EloProfile(elo, title, depth, timeMs, blunder, mistake,
                maxCpLoss, freeMiss, mateDetect, noise, useQ, qDepth, posWeight));
    }

    /**
     * थ्रेड-सुरक्षित सर्च संदर्भ वर्ग (Search Context Class)।
     * मोनोटोनिक नैनो-टाइम और आवधिक जांच से प्रति-नोड ओवरहेड कम होता है।
     */
    private static final class SearchContext {
        final long deadlineNs;
        boolean timeOut = false;
        int nodes = 0;

        SearchContext(long budgetMs) {
            this.deadlineNs = System.nanoTime() + (budgetMs * 1_000_000L);
        }

        boolean isExpired() {
            if (timeOut) return true;
            if ((++nodes & 511) == 0) {
                if (System.nanoTime() >= deadlineNs || Thread.currentThread().isInterrupted()) {
                    timeOut = true;
                    return true;
                }
            }
            return false;
        }

        boolean isExpiredImmediate() {
            if (timeOut) return true;
            if (System.nanoTime() >= deadlineNs || Thread.currentThread().isInterrupted()) {
                timeOut = true;
                return true;
            }
            return false;
        }
    }

    /**
     * चाल और उसके गणना किए गए स्कोर को स्टोर करने वाला डेटा वर्ग (Scored Move)।
     */
    public static final class ScoredMove {
        public final ChessGame.Move move;
        public final int score;

        public ScoredMove(ChessGame.Move move, int score) {
            this.move = move;
            this.score = score;
        }
    }

    private ChessEngine() {}

    /**
     * दिए गए Elo मान के आधार पर विशिष्ट कैलिब्रेटेड प्रोफाइल प्राप्त करता है।
     */
    public static EloProfile getProfile(int elo) {
        int rounded = Math.round(elo / 100.0f) * 100;
        EloProfile profile = PROFILES.get(rounded);
        if (profile != null) return profile;
        int clamped = Math.max(100, Math.min(2100, rounded));
        profile = PROFILES.get(clamped);
        return profile != null ? profile : PROFILES.get(1400);
    }

    /**
     * सभी Elo प्रोफाइलों का नक्शा लौटाता है।
     */
    public static Map<Integer, EloProfile> getAllProfiles() {
        return Collections.unmodifiableMap(PROFILES);
    }

    /**
     * चुने गए Elo लेवल के अनुसार AI की सर्वश्रेष्ठ चाल की तीव्र गणना करता है।
     */
    public static synchronized String computeBestMove(ChessGame game, int elo) {
        if (game == null) return null;
        ChessGame searchGame = game.copy();
        ChessGame.Side side = searchGame.sideToMove();
        List<ChessGame.Move> legalMoves = searchGame.legal(side);
        if (legalMoves.isEmpty()) return null;
        if (legalMoves.size() == 1) return legalMoves.get(0).uci();

        EloProfile profile = getProfile(elo);

        // 1. मेट-इन-1 त्वरित पहचान (Fast Mate-in-1 Detection)
        if (RNG.nextDouble() < profile.mateInOneDetectChance) {
            ChessGame.FastState mateSnap = searchGame.fastSnapshot();
            for (ChessGame.Move move : legalMoves) {
                searchGame.apply(move, false);
                boolean isMate = searchGame.check(side.opposite()) && searchGame.legal(side.opposite()).isEmpty();
                searchGame.fastRestore(mateSnap);
                if (isMate) {
                    return move.uci();
                }
            }
        }

        // 2. ओपनिंग बुक लुकअप (300+ Elo पर ओपनिंग बुक से ठोस शुरुआत)
        String bookMove = getBookMove(game, profile);
        if (bookMove != null) {
            return bookMove;
        }

        // 3. सर्च टेबल रीसेट और संदर्भ आरंभ
        ensureTablesAllocated();
        resetSearchTables();
        SearchContext ctx = new SearchContext(profile.timeBudgetMs);

        // 4. इटरेटिव डीपनिंग सर्च (Full-Window Root Search for true move ranking)
        List<ScoredMove> scoredMoves = new ArrayList<>();
        ChessGame.Move bestMoveOverall = legalMoves.get(0);
        ChessGame.Move pvMove = null;

        for (int depth = 1; depth <= profile.maxSearchDepth; depth++) {
            List<ScoredMove> depthScores = new ArrayList<>();
            ChessGame.Move bestAtDepth = null;
            int bestScoreAtDepth = -1000000;

            List<ChessGame.Move> orderedMoves = orderMoves(searchGame, legalMoves, side, pvMove, 0);

            for (ChessGame.Move move : orderedMoves) {
                if (ctx.isExpiredImmediate() && depth > 1) {
                    break;
                }

                ChessGame.FastState snapshot = searchGame.fastSnapshot();
                searchGame.apply(move, false);

                // रूट पर फुल विंडो [-1000000, 1000000] का उपयोग करें ताकि प्रत्येक चाल का वास्तविक स्कोर मिले
                int score = -alphaBeta(searchGame, depth - 1, -1000000, 1000000, side.opposite(),
                        profile.useQuiescence, profile.quiescenceDepth, 1, profile.positionalWeight,
                        profile.elo, ctx, true);
                searchGame.fastRestore(snapshot);

                if (ctx.timeOut) break;

                depthScores.add(new ScoredMove(move, score));

                if (bestAtDepth == null || score > bestScoreAtDepth) {
                    bestScoreAtDepth = score;
                    bestAtDepth = move;
                }
            }

            if (!ctx.timeOut && bestAtDepth != null && !depthScores.isEmpty()) {
                bestMoveOverall = bestAtDepth;
                pvMove = bestAtDepth;
                scoredMoves = depthScores;
            }

            if (ctx.timeOut) break;
        }

        if (scoredMoves.isEmpty()) {
            return bestMoveOverall.uci();
        }

        // स्कोर के अनुसार अवरोही क्रम (Descending Order) में सॉर्ट करें
        scoredMoves.sort((a, b) -> Integer.compare(b.score, a.score));
        ScoredMove bestMove = scoredMoves.get(0);

        // 5. उच्च/मध्यम स्तर (600+ Elo) पर बिना किसी मानवीय त्रुटि के शुद्ध सर्वश्रेष्ठ चाल लौटाएं
        if (profile.elo >= 600) {
            return bestMove.move.uci();
        }

        // 6. फ्री हैंगिंग मोहरा अनदेखा करना केवल बहुत निचले स्तर (<300) पर संभव
        List<ScoredMove> candidatePool = new ArrayList<>(scoredMoves);
        if (profile.elo < 300 && profile.freeCaptureMissChance > 0 && candidatePool.size() > 1 && isSignificantCapture(searchGame, bestMove.move)) {
            if (RNG.nextDouble() < profile.freeCaptureMissChance) {
                candidatePool.remove(0);
            }
        }

        // 7. कैलिब्रेटेड ब्लंडर और मिस्टेक (केवल 500 से नीचे के स्तरों पर)
        double roll = RNG.nextDouble();
        if (roll < profile.blunderChance) {
            List<ScoredMove> blunderCandidates = new ArrayList<>();
            for (ScoredMove sm : candidatePool) {
                int loss = bestMove.score - sm.score;
                if (loss >= 25 && loss <= profile.maxCentipawnLoss) {
                    blunderCandidates.add(sm);
                }
            }
            if (!blunderCandidates.isEmpty()) {
                return blunderCandidates.get(RNG.nextInt(blunderCandidates.size())).move.uci();
            }
        } else if (roll < profile.blunderChance + profile.mistakeChance) {
            List<ScoredMove> mistakeCandidates = new ArrayList<>();
            for (ScoredMove sm : candidatePool) {
                int loss = bestMove.score - sm.score;
                if (loss >= 15 && loss <= Math.min(50, profile.maxCentipawnLoss)) {
                    mistakeCandidates.add(sm);
                }
            }
            if (!mistakeCandidates.isEmpty()) {
                return mistakeCandidates.get(RNG.nextInt(mistakeCandidates.size())).move.uci();
            }
        }

        // 8. सामान्य चयन: केवल उन चालों में से चुनें जो शीर्ष चाल के बहुत करीब हों
        ScoredMove chosen = candidatePool.get(0);
        int maxNoisyScore = Integer.MIN_VALUE;

        int maxAllowedLoss = profile.elo < 300 ? profile.maxCentipawnLoss : 60;
        for (ScoredMove sm : candidatePool) {
            int loss = bestMove.score - sm.score;
            // 60 सेंटीपॉन (निचले स्तरों पर maxCentipawnLoss) से अधिक नुकसान वाली किसी भी खराब चाल को नॉइज़ से कभी न चुनें
            if (loss > maxAllowedLoss) continue;

            int noisyScore = sm.score;
            if (profile.evalNoise > 0) {
                noisyScore += RNG.nextInt(profile.evalNoise * 2 + 1) - profile.evalNoise;
            }
            if (noisyScore > maxNoisyScore) {
                maxNoisyScore = noisyScore;
                chosen = sm;
            }
        }

        return chosen.move.uci();
    }

    /**
     * ओपनिंग बुक से उपयुक्त चाल प्राप्त करता है (300+ Elo के लिए)।
     */
    private static String getBookMove(ChessGame game, EloProfile profile) {
        if (profile.elo < 300) return null;
        List<ChessGame.MoveRecord> history = game.getHistory();
        if (history.size() > 8) return null;

        // Elo के अनुसार ओपनिंग बुक उपयोग की संभावना
        double chance = profile.elo >= 1400 ? 0.96 : (profile.elo >= 700 ? 0.90 : (profile.elo >= 300 ? 0.80 : 0.30));
        if (RNG.nextDouble() > chance) return null;

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < history.size(); i++) {
            if (i > 0) sb.append(' ');
            sb.append(history.get(i).uci);
        }
        String key = sb.toString();
        String[] options = OPENING_BOOK.get(key);
        if (options != null && options.length > 0) {
            String selected = options[RNG.nextInt(options.length)];
            for (ChessGame.Move lm : game.legal(game.sideToMove())) {
                if (lm.uci().equals(selected)) {
                    return selected;
                }
            }
        }
        return null;
    }

    /**
     * जाँचता है कि क्या कोई चाल महत्वपूर्ण मोहरे को कैप्चर कर रही है।
     */
    private static boolean isSignificantCapture(ChessGame game, ChessGame.Move move) {
        char target = game.pieceAt(move.to);
        if (target != ChessGame.EMPTY) {
            char upper = Character.toUpperCase(target);
            return upper == 'Q' || upper == 'R' || upper == 'B' || upper == 'N' || upper == 'P';
        }
        return move.enPassant;
    }

    /**
     * अल्फा-बीटा प्रूनिंग रिकर्सिव सर्च विधि (Transposition Table, NMP, LMR & Extensions समर्थित)।
     */
    private static int alphaBeta(ChessGame game, int depth, int alpha, int beta,
                                 ChessGame.Side side, boolean useQuiescence, int maxQDepth,
                                 int ply, double positionalWeight, int elo, SearchContext ctx,
                                 boolean allowNmp) {
        if (ctx.isExpired()) {
            return 0;
        }
        if (ply >= MAX_SEARCH_DEPTH) {
            return evaluate(game, side, positionalWeight, elo);
        }

        boolean inCheck = game.check(side);

        // चेक एक्सटेंशन: चेक होने पर सर्च की गहराई 1 प्लाई बढ़ाएं
        if (inCheck && depth > 0 && ply < MAX_SEARCH_DEPTH - 2 && elo >= 1000) {
            depth++;
        }

        if (depth <= 0) {
            return useQuiescence
                    ? quiescence(game, alpha, beta, side, maxQDepth, positionalWeight, elo, ctx, ply)
                    : evaluate(game, side, positionalWeight, elo);
        }

        long hash = computeZobristHash(game);
        int ttIdx = (int) (hash & TT_MASK);
        ChessGame.Move ttMove = null;

        // ट्रांसपोज़िशन टेबल से लुकअप
        if (ttKey[ttIdx] == hash) {
            if (ttDepth[ttIdx] >= depth) {
                int ttVal = ttScore[ttIdx];
                byte flag = ttFlag[ttIdx];
                if (flag == TT_FLAG_EXACT) return ttVal;
                if (flag == TT_FLAG_LOWER && ttVal >= beta) return beta;
                if (flag == TT_FLAG_UPPER && ttVal <= alpha) return alpha;
            }
            if (ttBestFrom[ttIdx] >= 0) {
                ttMove = new ChessGame.Move(ttBestFrom[ttIdx], ttBestTo[ttIdx], ttBestPromo[ttIdx], false);
            }
        }

        // नल मूव प्रूनिंग (Null Move Pruning for Elo >= 1500)
        if (allowNmp && elo >= 1500 && depth >= 3 && !inCheck && ply > 0 && beta < VAL_KING - 100
                && hasNonPawnPieces(game, side)) {
            int R = (depth >= 6) ? 3 : 2;
            ChessGame.FastState nmpSnap = game.fastSnapshot();
            game.applyNullMove();
            int nullScore = -alphaBeta(game, depth - 1 - R, -beta, -beta + 1, side.opposite(),
                    useQuiescence, maxQDepth, ply + 1, positionalWeight, elo, ctx, false);
            game.fastRestore(nmpSnap);

            if (nullScore >= beta) {
                return beta; // Cutoff!
            }
        }

        List<ChessGame.Move> moves = game.legal(side);
        if (moves.isEmpty()) {
            if (inCheck) {
                return -VAL_KING + ply; // चेकमेट
            }
            return 0; // गतिरोध (Stalemate)
        }

        List<ChessGame.Move> ordered = orderMoves(game, moves, side, ttMove, ply);
        ChessGame.Move bestMove = null;
        int originalAlpha = alpha;
        int moveIndex = 0;

        for (ChessGame.Move move : ordered) {
            moveIndex++;
            // Evaluate capture BEFORE applying move so target square still holds victim piece
            boolean isCapture = (game.pieceAt(move.to) != ChessGame.EMPTY) || move.enPassant;
            boolean isPromotion = move.promotion != 0;

            ChessGame.FastState snapshot = game.fastSnapshot();
            game.apply(move, false);
            int score;

            // लेट मूव रिडक्शन (LMR): उच्च स्तर पर बिना खतरे वाली सामान्य चालों की गहराई घटाएं
            if (elo >= 1600 && depth >= 3 && moveIndex > 4 && !inCheck && !isCapture && !isPromotion) {
                score = -alphaBeta(game, depth - 2, -alpha - 1, -alpha, side.opposite(),
                        useQuiescence, maxQDepth, ply + 1, positionalWeight, elo, ctx, true);
                if (score > alpha) {
                    score = -alphaBeta(game, depth - 1, -beta, -alpha, side.opposite(),
                            useQuiescence, maxQDepth, ply + 1, positionalWeight, elo, ctx, true);
                }
            } else {
                score = -alphaBeta(game, depth - 1, -beta, -alpha, side.opposite(),
                        useQuiescence, maxQDepth, ply + 1, positionalWeight, elo, ctx, true);
            }

            game.fastRestore(snapshot);

            if (ctx.timeOut) return 0;

            if (score >= beta) {
                // किलर मूव और हिस्ट्री स्कोर अपडेट करें
                if (!isCapture && !move.enPassant && ply < MAX_SEARCH_DEPTH) {
                    if (killerFrom[ply][0] != move.from || killerTo[ply][0] != move.to) {
                        killerFrom[ply][1] = killerFrom[ply][0];
                        killerTo[ply][1] = killerTo[ply][0];
                        killerFrom[ply][0] = move.from;
                        killerTo[ply][0] = move.to;
                    }
                    historyScores[move.from][move.to] += depth * depth;
                }
                storeTT(hash, depth, beta, TT_FLAG_LOWER, move);
                return beta; // बीटा कटऑफ
            }
            if (score > alpha) {
                alpha = score;
                bestMove = move;
            }
        }

        byte flag = (alpha <= originalAlpha) ? TT_FLAG_UPPER : TT_FLAG_EXACT;
        storeTT(hash, depth, alpha, flag, bestMove);
        return alpha;
    }

    /**
     * क्विएसेंस सर्च (Quiescence Search with Delta Pruning & Tactical Evasions)।
     */
    private static int quiescence(ChessGame game, int alpha, int beta, ChessGame.Side side,
                                  int qDepth, double positionalWeight, int elo, SearchContext ctx, int ply) {
        if (ctx.isExpired()) {
            return 0;
        }

        int standPat = evaluate(game, side, positionalWeight, elo);
        if (qDepth <= 0) return standPat;

        if (standPat >= beta) return beta;
        if (standPat > alpha) alpha = standPat;

        // डेल्टा प्रूनिंग
        int BIG_DELTA = VAL_QUEEN + 100;
        if (standPat + BIG_DELTA < alpha) {
            return alpha;
        }

        boolean inCheck = game.check(side);
        List<ChessGame.Move> tacticalMoves = inCheck ? game.legal(side) : game.legalCaptures(side);
        if (tacticalMoves.isEmpty()) {
            return inCheck ? -VAL_KING + ply : standPat;
        }

        List<ChessGame.Move> ordered = orderMoves(game, tacticalMoves, side, null, 0);
        for (ChessGame.Move move : ordered) {
            ChessGame.FastState snapshot = game.fastSnapshot();
            game.apply(move, false);

            int score = -quiescence(game, -beta, -alpha, side.opposite(), qDepth - 1, positionalWeight, elo, ctx, ply + 1);
            game.fastRestore(snapshot);

            if (ctx.timeOut) return 0;

            if (score >= beta) return beta;
            if (score > alpha) alpha = score;
        }
        return alpha;
    }

    /**
     * जाँचता है कि क्या खिलाड़ी के पास प्यादे के अतिरिक्त अन्य मोहरे उपलब्ध हैं।
     */
    private static boolean hasNonPawnPieces(ChessGame game, ChessGame.Side side) {
        for (int sq = 0; sq < 64; sq++) {
            char p = game.pieceAt(sq);
            if (p != ChessGame.EMPTY && ChessGame.isWhite(p) == (side == ChessGame.Side.WHITE)) {
                char u = Character.toUpperCase(p);
                if (u == 'N' || u == 'B' || u == 'R' || u == 'Q') {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * खेल की स्थिति का फेज़ मापता है (24 = पूर्ण मिडगेम, 0 = पूर्ण एंडगेम)।
     */
    private static int calculateGamePhase(ChessGame game) {
        int phase = 0;
        for (int sq = 0; sq < 64; sq++) {
            char p = game.pieceAt(sq);
            if (p == ChessGame.EMPTY) continue;
            char upper = Character.toUpperCase(p);
            switch (upper) {
                case 'Q': phase += 4; break;
                case 'R': phase += 2; break;
                case 'B':
                case 'N': phase += 1; break;
            }
        }
        return Math.min(24, phase);
    }

    /**
     * राजा की सुरक्षा और प्यादों की ढाल का मूल्यांकन करता है।
     */
    private static int evalKingSafety(ChessGame game, int kingSq, boolean isWhite, int phase) {
        if (phase < 8) return 0;
        int c = kingSq % 8;
        int penalty = 0;

        // किंग्ससाइड कैसलिंग स्थिति (White: f1, g1, h1 / Black: f8, g8, h8)
        if (c >= 5) {
            int shieldRow = isWhite ? 6 : 1;
            char pawn = isWhite ? 'P' : 'p';
            if (game.pieceAt(shieldRow * 8 + 5) != pawn) penalty += 25;
            if (game.pieceAt(shieldRow * 8 + 6) != pawn) penalty += 35;
            if (game.pieceAt(shieldRow * 8 + 7) != pawn) penalty += 15;
        } else if (c <= 2) {
            int shieldRow = isWhite ? 6 : 1;
            char pawn = isWhite ? 'P' : 'p';
            if (game.pieceAt(shieldRow * 8 + 1) != pawn) penalty += 30;
            if (game.pieceAt(shieldRow * 8 + 2) != pawn) penalty += 25;
            if (game.pieceAt(shieldRow * 8) != pawn) penalty += 15;
        } else {
            penalty += 40;
        }

        return (penalty * phase) / 24;
    }

    /**
     * वर्तमान बोर्ड स्थिति का उन्नत पोजीशनल, स्ट्रक्चरल एवं मटेरियल मूल्यांकन।
     */
    public static int evaluate(ChessGame game, ChessGame.Side perspective, double positionalWeight, int elo) {
        int whiteMaterial = 0;
        int blackMaterial = 0;
        int whitePositional = 0;
        int blackPositional = 0;

        int whiteBishops = 0;
        int blackBishops = 0;

        int[] whitePawnsPerCol = new int[8];
        int[] blackPawnsPerCol = new int[8];
        int[] whiteRooksPerCol = new int[8];
        int[] blackRooksPerCol = new int[8];

        int whiteKingSq = -1;
        int blackKingSq = -1;

        int phase = calculateGamePhase(game);
        int mgWeight = phase;
        int egWeight = 24 - phase;

        for (int sq = 0; sq < 64; sq++) {
            char p = game.pieceAt(sq);
            if (p == ChessGame.EMPTY) continue;

            boolean isWhite = ChessGame.isWhite(p);
            char upper = Character.toUpperCase(p);
            int baseVal = getPieceValue(upper);

            int r = sq / 8;
            int c = sq % 8;
            int idx = isWhite ? sq : mirrorSquare(sq);

            int pstVal;
            if (upper == 'P') {
                pstVal = (PST_PAWN_MG[idx] * mgWeight + PST_PAWN_EG[idx] * egWeight) / 24;
            } else if (upper == 'K') {
                pstVal = (PST_KING_MID[idx] * mgWeight + PST_KING_END[idx] * egWeight) / 24;
                if (isWhite) whiteKingSq = sq; else blackKingSq = sq;
            } else {
                pstVal = getPstValue(upper, idx);
            }

            if (isWhite) {
                whiteMaterial += baseVal;
                whitePositional += pstVal;
                if (upper == 'B') whiteBishops++;
                else if (upper == 'P') {
                    whitePawnsPerCol[c]++;
                    if (isPassedPawn(game, sq, true)) {
                        int advance = 7 - r;
                        int passedBonus = (advance * 15 * mgWeight + advance * advance * 7 * egWeight) / 24;
                        if (c > 0 && r < 7 && game.pieceAt((r + 1) * 8 + (c - 1)) == 'P') passedBonus += 25;
                        if (c < 7 && r < 7 && game.pieceAt((r + 1) * 8 + (c + 1)) == 'P') passedBonus += 25;
                        whitePositional += passedBonus;
                    }
                } else if (upper == 'R') {
                    whiteRooksPerCol[c]++;
                    if (r == 1) whitePositional += 35;
                }
            } else {
                blackMaterial += baseVal;
                blackPositional += pstVal;
                if (upper == 'B') blackBishops++;
                else if (upper == 'P') {
                    blackPawnsPerCol[c]++;
                    if (isPassedPawn(game, sq, false)) {
                        int advance = r;
                        int passedBonus = (advance * 15 * mgWeight + advance * advance * 7 * egWeight) / 24;
                        if (c > 0 && r > 0 && game.pieceAt((r - 1) * 8 + (c - 1)) == 'p') passedBonus += 25;
                        if (c < 7 && r > 0 && game.pieceAt((r - 1) * 8 + (c + 1)) == 'p') passedBonus += 25;
                        blackPositional += passedBonus;
                    }
                } else if (upper == 'R') {
                    blackRooksPerCol[c]++;
                    if (r == 6) blackPositional += 35;
                }
            }
        }

        // बिशप पेयर बोनस
        if (whiteBishops >= 2) whitePositional += 35;
        if (blackBishops >= 2) blackPositional += 35;

        // प्यादों की संरचना (Doubled & Isolated Pawns) और रूक्स ओपन/सेमी-ओपन फ़ाइल बोनस
        for (int c = 0; c < 8; c++) {
            if (whitePawnsPerCol[c] > 1) whitePositional -= 16 * (whitePawnsPerCol[c] - 1);
            if (blackPawnsPerCol[c] > 1) blackPositional -= 16 * (blackPawnsPerCol[c] - 1);

            boolean whiteIsolated = whitePawnsPerCol[c] > 0 &&
                    (c == 0 || whitePawnsPerCol[c - 1] == 0) &&
                    (c == 7 || whitePawnsPerCol[c + 1] == 0);
            if (whiteIsolated) whitePositional -= 18;

            boolean blackIsolated = blackPawnsPerCol[c] > 0 &&
                    (c == 0 || blackPawnsPerCol[c - 1] == 0) &&
                    (c == 7 || blackPawnsPerCol[c + 1] == 0);
            if (blackIsolated) blackPositional -= 18;

            if (whiteRooksPerCol[c] > 0 && whitePawnsPerCol[c] == 0) {
                whitePositional += whiteRooksPerCol[c] * (blackPawnsPerCol[c] == 0 ? 25 : 15);
            }
            if (blackRooksPerCol[c] > 0 && blackPawnsPerCol[c] == 0) {
                blackPositional += blackRooksPerCol[c] * (whitePawnsPerCol[c] == 0 ? 25 : 15);
            }
        }

        // केंद्र नियंत्रण (Center Control Bonus for e4, d4, e5, d5)
        whitePositional += getCenterBonus(game, true);
        blackPositional += getCenterBonus(game, false);

        // ओपनिंग विकास सिद्धांत (Opening development heuristics for move 1-10)
        if (phase >= 20) {
            // Knights and Bishops development off rank 1/8
            for (int c = 0; c < 8; c++) {
                char pw = game.pieceAt(7 * 8 + c);
                if (pw == 'N' || pw == 'B') whitePositional -= 20;
                char pb = game.pieceAt(0 * 8 + c);
                if (pb == 'n' || pb == 'b') blackPositional -= 20;
            }
            // Knights on the rim penalty
            for (int r = 0; r < 8; r++) {
                if (game.pieceAt(r * 8 + 0) == 'N' || game.pieceAt(r * 8 + 7) == 'N') whitePositional -= 30;
                if (game.pieceAt(r * 8 + 0) == 'n' || game.pieceAt(r * 8 + 7) == 'n') blackPositional -= 30;
            }
            // Castling bonus: King castled
            if (whiteKingSq >= 0 && (whiteKingSq % 8 <= 2 || whiteKingSq % 8 >= 6) && (whiteKingSq / 8 == 7)) {
                whitePositional += 45;
            }
            if (blackKingSq >= 0 && (blackKingSq % 8 <= 2 || blackKingSq % 8 >= 6) && (blackKingSq / 8 == 0)) {
                blackPositional += 45;
            }
            // Penalty for uncastled king stuck on e1 / e8
            if (whiteKingSq == 60) whitePositional -= 25;
            if (blackKingSq == 4) blackPositional -= 25;
        }

        // राजा की सुरक्षा (King Safety Evaluation for Elo >= 500)
        if (positionalWeight >= 0.35) {
            if (whiteKingSq >= 0) whitePositional -= evalKingSafety(game, whiteKingSq, true, phase);
            if (blackKingSq >= 0) blackPositional -= evalKingSafety(game, blackKingSq, false, phase);
        }

        int whiteTotal = whiteMaterial + (int) (whitePositional * positionalWeight);
        int blackTotal = blackMaterial + (int) (blackPositional * positionalWeight);

        int diff = whiteTotal - blackTotal;
        return perspective == ChessGame.Side.WHITE ? diff : -diff;
    }

    /**
     * पूर्ण पोजीशनल वेटेज (1.0) का उपयोग करके डिफ़ॉल्ट मूल्यांकन लौटाता है।
     */
    public static int evaluate(ChessGame game, ChessGame.Side perspective, double positionalWeight) {
        return evaluate(game, perspective, positionalWeight, 1400);
    }

    /**
     * पूर्ण पोजीशनल वेटेज (1.0) और अधिकतम शक्ति के साथ मूल्यांकन लौटाता है।
     */
    public static int evaluate(ChessGame game, ChessGame.Side perspective) {
        return evaluate(game, perspective, 1.0, 2100);
    }

    /**
     * जाँचता है कि क्या कोई प्यादा पास्ड प्यादा (Passed Pawn) है।
     */
    private static boolean isPassedPawn(ChessGame game, int sq, boolean isWhite) {
        int r = sq / 8;
        int c = sq % 8;
        char enemyPawn = isWhite ? 'p' : 'P';

        int startR = isWhite ? r - 1 : r + 1;
        int endR = isWhite ? 0 : 7;
        int step = isWhite ? -1 : 1;

        for (int row = startR; isWhite ? row >= endR : row <= endR; row += step) {
            for (int col = Math.max(0, c - 1); col <= Math.min(7, c + 1); col++) {
                if (game.pieceAt(row * 8 + col) == enemyPawn) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * केंद्र के वर्गों (e4, d4, e5, d5) पर नियंत्रण का बोनस लौटाता है।
     */
    private static int getCenterBonus(ChessGame game, boolean isWhite) {
        int bonus = 0;
        for (int sq : CENTER_SQUARES) {
            char p = game.pieceAt(sq);
            if (p != ChessGame.EMPTY && ChessGame.isWhite(p) == isWhite) {
                char upper = Character.toUpperCase(p);
                if (upper == 'P') bonus += 25;
                else if (upper == 'N') bonus += 20;
            }
        }
        return bonus;
    }

    /**
     * चालों को गतिशीलता से सॉर्ट करता है।
     */
    private static List<ChessGame.Move> orderMoves(ChessGame game, List<ChessGame.Move> moves,
                                                   ChessGame.Side side, ChessGame.Move pvMove, int ply) {
        int n = moves.size();
        if (n <= 1) return moves;

        int[] moveScores = new int[n];
        for (int i = 0; i < n; i++) {
            ChessGame.Move m = moves.get(i);
            int score = 0;

            if (pvMove != null && m.from == pvMove.from && m.to == pvMove.to && m.promotion == pvMove.promotion) {
                score = 2000000;
            } else {
                char target = game.pieceAt(m.to);
                if (target != ChessGame.EMPTY || m.enPassant) {
                    int victimVal = m.enPassant ? VAL_PAWN : getPieceValue(Character.toUpperCase(target));
                    int attackerVal = getPieceValue(Character.toUpperCase(game.pieceAt(m.from)));
                    score = 1000000 + (victimVal * 10 - attackerVal);
                } else if (m.promotion != 0) {
                    score = 900000 + getPieceValue(Character.toUpperCase(m.promotion));
                } else if (ply < MAX_SEARCH_DEPTH && m.from == killerFrom[ply][0] && m.to == killerTo[ply][0]) {
                    score = 800000;
                } else if (ply < MAX_SEARCH_DEPTH && m.from == killerFrom[ply][1] && m.to == killerTo[ply][1]) {
                    score = 700000;
                } else {
                    score = Math.min(600000, historyScores[m.from][m.to]);
                }
            }
            moveScores[i] = score;
        }

        List<ChessGame.Move> sorted = new ArrayList<>(moves);
        for (int i = 0; i < n - 1; i++) {
            int bestIdx = i;
            for (int j = i + 1; j < n; j++) {
                if (moveScores[j] > moveScores[bestIdx]) {
                    bestIdx = j;
                }
            }
            if (bestIdx != i) {
                int tempScore = moveScores[i];
                moveScores[i] = moveScores[bestIdx];
                moveScores[bestIdx] = tempScore;

                ChessGame.Move tempMove = sorted.get(i);
                sorted.set(i, sorted.get(bestIdx));
                sorted.set(bestIdx, tempMove);
            }
        }
        return sorted;
    }

    /**
     * सर्च टेबल्स को रीसेट करता है।
     */
    private static void resetSearchTables() {
        for (int i = 0; i < MAX_SEARCH_DEPTH; i++) {
            killerFrom[i][0] = -1;
            killerTo[i][0] = -1;
            killerFrom[i][1] = -1;
            killerTo[i][1] = -1;
        }
        for (int i = 0; i < 64; i++) {
            for (int j = 0; j < 64; j++) {
                historyScores[i][j] = historyScores[i][j] / 2;
            }
        }
    }

    /**
     * जोब्रिस्ट हैश (Zobrist Hash) की त्वरित गणना करता है।
     */
    private static long computeZobristHash(ChessGame game) {
        long hash = 0L;
        for (int sq = 0; sq < 64; sq++) {
            char p = game.pieceAt(sq);
            if (p != ChessGame.EMPTY) {
                int pIdx = pieceToZobristIndex(p);
                if (pIdx >= 0) {
                    hash ^= ZOBRIST_PIECES[pIdx][sq];
                }
            }
        }
        if (game.sideToMove() == ChessGame.Side.BLACK) {
            hash ^= ZOBRIST_BLACK;
        }
        int castlingBits = 0;
        if (game.hasCastlingWk()) castlingBits |= 1;
        if (game.hasCastlingWq()) castlingBits |= 2;
        if (game.hasCastlingBk()) castlingBits |= 4;
        if (game.hasCastlingBq()) castlingBits |= 8;
        hash ^= ZOBRIST_CASTLE[castlingBits];

        int ep = game.getEnPassantSquare();
        if (ep >= 0 && ep < 64) {
            hash ^= ZOBRIST_EP[ep % 8];
        } else {
            hash ^= ZOBRIST_EP[8];
        }
        return hash;
    }

    /**
     * मोहरे के अक्षर को जोब्रिस्ट इंडेक्स में मैप करता है।
     */
    private static int pieceToZobristIndex(char p) {
        switch (p) {
            case 'P': return 0;
            case 'N': return 1;
            case 'B': return 2;
            case 'R': return 3;
            case 'Q': return 4;
            case 'K': return 5;
            case 'p': return 6;
            case 'n': return 7;
            case 'b': return 8;
            case 'r': return 9;
            case 'q': return 10;
            case 'k': return 11;
            default: return -1;
        }
    }

    /**
     * ट्रांसपोज़िशन टेबल में सर्च परिणाम को संग्रहीत करता है।
     */
    private static void storeTT(long hash, int depth, int score, byte flag, ChessGame.Move bestMove) {
        int idx = (int) (hash & TT_MASK);
        if (ttKey[idx] == 0 || depth >= ttDepth[idx] || ttKey[idx] != hash) {
            ttKey[idx] = hash;
            ttDepth[idx] = depth;
            ttScore[idx] = score;
            ttFlag[idx] = flag;
            if (bestMove != null) {
                ttBestFrom[idx] = bestMove.from;
                ttBestTo[idx] = bestMove.to;
                ttBestPromo[idx] = bestMove.promotion;
            } else {
                ttBestFrom[idx] = -1;
            }
        }
    }

    /**
     * मोहरे का मानक सेंटीपॉन मान लौटाता है।
     */
    private static int getPieceValue(char p) {
        switch (p) {
            case 'P': return VAL_PAWN;
            case 'N': return VAL_KNIGHT;
            case 'B': return VAL_BISHOP;
            case 'R': return VAL_ROOK;
            case 'Q': return VAL_QUEEN;
            case 'K': return VAL_KING;
            default: return 0;
        }
    }

    /**
     * दिए गए वर्ग के लिए पीस-स्क्वायर टेबल मान लौटाता है।
     */
    private static int getPstValue(char p, int idx) {
        switch (p) {
            case 'N': return PST_KNIGHT[idx];
            case 'B': return PST_BISHOP[idx];
            case 'R': return PST_ROOK[idx];
            case 'Q': return PST_QUEEN[idx];
            case 'K': return PST_KING_MID[idx];
            default: return 0;
        }
    }

    /**
     * ब्लैक मोहरों के लिए वर्ग इंडेक्स को लंबवत रूप से पलटता है।
     */
    private static int mirrorSquare(int sq) {
        int r = sq / 8;
        int c = sq % 8;
        return (7 - r) * 8 + c;
    }

    /**
     * दिए गए Elo के लिए उपयुक्त स्किल टियर नाम लौटाता है।
     */
    public static String getSkillTierName(int elo) {
        EloProfile profile = getProfile(elo);
        return profile != null ? profile.title : "Competent";
    }
}
