package com.ruplebs.chass.io;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.Vibrator;
import android.view.View;
import android.view.ViewGroup;
import android.content.Intent;
import android.view.Window;
import android.view.Gravity;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseUser;
import android.text.Editable;
import android.text.Html;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity implements ChessBoardView.BoardListener {

    public static final int MODE_PC_VS_PLAYER = 0;
    public static final int MODE_TWO_PLAYER = 1;
    public static final int MODE_PUZZLE = 2;

    public static final int SCREEN_HOME = 0;
    public static final int SCREEN_GAME = 1;
    public static final int SCREEN_SETTINGS = 2;
    public static final int SCREEN_LEADERBOARD = 3;
    public static final int SCREEN_PROFILE_SETUP = 4;
    public static final int SCREEN_PUZZLES_LIST = 5;

    private static final String PREFS_NAME = "chass_prefs";
    public static final String KEY_SOUND = "sound_enabled";
    public static final String KEY_HAPTIC = "haptic_enabled";
    private static final String KEY_THEME = "board_theme";
    private static final String KEY_PIECES_THEME = "pieces_theme";
    private static final String KEY_ANIMATIONS = "animations_enabled";
    public static final String KEY_HIGHLIGHT_LAST_MOVE = "highlight_last_move";
    public static final String KEY_SHOW_LEGAL_MOVE_DOTS = "show_legal_move_dots";
    public static final String KEY_SHOW_COORDINATES = "show_coordinates";
    public static final String KEY_CHECK_INDICATOR = "check_indicator";
    public static final String KEY_ALWAYS_PROMOTE_QUEEN = "always_promote_queen";
    private static final String KEY_AUTO_ROTATE_BOARD = "auto_rotate_board";
    private static final String KEY_ELO = "engine_elo";
    private static final String KEY_MODE = "game_mode";
    private static final String KEY_STAT_PLAYED = "stat_played";
    private static final String KEY_STAT_WINS = "stat_wins";
    private static final String KEY_STAT_LOSSES = "stat_losses";
    private static final String KEY_STAT_DRAWS = "stat_draws";
    private static final String KEY_PROFILE_COMPLETED = "profile_completed";
    private static final String KEY_PLAYER_UID = "player_numeric_uid";
    private static final String KEY_PLAYER_COUNTRY = "player_country";
    private static final String KEY_PLAYER_LEVEL = "player_level";
    private static final String KEY_PLAYER_NAME = "player_name";
    private static final String KEY_PLAYER_RATING = "player_elo_rating";
    private static final String KEY_PLAYER_AVATAR = "player_avatar";

    public static final int MIN_ELO = 100;
    public static final int MAX_ELO = 2100;
    public static final int ELO_STEP = 100;
    public static final int ELO_STEPS_COUNT = (MAX_ELO - MIN_ELO) / ELO_STEP; // 20 steps (100 to 2100)

    public static int eloToProgress(int elo) {
        int clamped = Math.max(MIN_ELO, Math.min(MAX_ELO, elo));
        return Math.round((clamped - MIN_ELO) / (float) ELO_STEP);
    }

    public static int progressToElo(int progress) {
        int clampedProgress = Math.max(0, Math.min(ELO_STEPS_COUNT, progress));
        return MIN_ELO + clampedProgress * ELO_STEP;
    }

    private ChessGame game;
    private SoundManager soundManager;
    private Vibrator vibrator;
    private HapticManager hapticManager;
    private final ExecutorService aiExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // Crown icon animation on Home Screen
    private static final long CROWN_ANIMATION_INTERVAL_MS = 3000L;
    private AnimatorSet crownAnimation;
    private final Handler crownHandler = new Handler(Looper.getMainLooper());
    private final Runnable crownAnimationRunnable = new Runnable() {
        @Override
        public void run() {
            triggerCrownWiggle();
            crownHandler.postDelayed(this, CROWN_ANIMATION_INTERVAL_MS);
        }
    };

    private int currentScreen = SCREEN_HOME;
    private int gameMode = MODE_PC_VS_PLAYER;
    private ChessGame.Side humanSide = ChessGame.Side.WHITE;
    private int engineElo = 1400;
    private boolean hapticEnabled = true;
    private boolean isMatchOutcomeRecorded = false;
    private boolean isScoreSyncedForMatch = false;
    private long lastMatchPreviousRating = 250L;
    private int lastMatchDelta = 0;
    private long lastMatchNewRating = 250L;
    private boolean isLoggingOut = false;

    // Common Top Bar Views
    private ImageButton btnTopBack;
    private ImageView ivBrandIcon;
    private TextView tvAppTitle;
    private FrameLayout btnTopProfileAvatar;
    private ImageView ivTopProfileAvatarIcon;

    // Bottom Navigation Bar Views
    private LinearLayout bottomNavigationBar;
    private LinearLayout btnBottomPlay;
    private ImageView ivBottomPlayIcon;
    private TextView tvBottomPlayLabel;
    private LinearLayout btnBottomLeaderboard;
    private ImageView ivBottomLeaderboardIcon;
    private TextView tvBottomLeaderboardLabel;
    private LinearLayout btnBottomSettings;
    private ImageView ivBottomSettingsIcon;
    private TextView tvBottomSettingsLabel;

    // Screen Layout Containers
    private ScrollView layoutHomeScreen;
    private LinearLayout layoutGameScreen;
    private ScrollView layoutSettingsScreen;
    private FrameLayout layoutLeaderboardScreen;
    private ScrollView layoutProfileSetupScreen;

    // Profile Setup Screen Views
    private TextView tvSetupPlayerUid;
    private ImageButton btnCopyUid;
    private TextInputLayout tilSetupPlayerName;
    private TextInputEditText etSetupPlayerName;
    private TextInputLayout tilSetupCountry;
    private MaterialAutoCompleteTextView actvSetupCountry;
    private TextInputLayout tilSetupChessLevel;
    private MaterialAutoCompleteTextView actvSetupChessLevel;
    private LinearLayout layoutSetupError;
    private TextView tvSetupErrorMessage;
    private MaterialButton btnSaveProfile;
    private ProgressBar progressSaveProfile;
    private boolean isSavingProfile = false;

    // Leaderboard Views
    private TextView tvLeaderboardSeasonTitle;
    private TextView tvLeaderboardCutoffNotice;
    private ImageButton btnRefreshLeaderboard;
    private RecyclerView rvLeaderboard;
    private ProgressBar progressLeaderboard;
    private LinearLayout layoutLeaderboardError;
    private TextView tvLeaderboardError;
    private MaterialButton btnRetryLeaderboard;
    private LinearLayout layoutLeaderboardEmpty;
    private LinearLayout layoutCurrentPlayerSticky;
    private TextView tvStickyUserRank;
    private TextView tvStickyUserName;
    private TextView tvStickyUserStatus;
    private TextView tvStickyUserScore;
    private LeaderboardAdapter leaderboardAdapter;

    // Home Screen Views
    private TextView tvHomeGreeting;
    private TextView tvHomeUserStatus;
    private LinearLayout homeActiveMatchPanel;
    private TextView tvHomeActiveDetail;
    private MaterialButton btnHomeResumeMatch;
    private LinearLayout cardModeAi;
    private TextView tvHomeAiSubtitle;
    private LinearLayout cardModePassAndPlay;
    private LinearLayout cardModePuzzles;
    private TextView tvHomePuzzlesSubtitle;
    private TextView tvStatPlayed;
    private TextView tvStatWins;
    private TextView tvStatLosses;
    private TextView tvStatDraws;

    // Puzzle Screen & Mode Views
    private View layoutPuzzlesListScreen;
    private RecyclerView rvPuzzlesGrid;
    private TextView tvPuzzlesSolvedCount;
    private ProgressBar pbPuzzlesProgress;
    private MaterialButton btnFilterAll;
    private MaterialButton btnFilterBeginner;
    private MaterialButton btnFilterIntermediate;
    private MaterialButton btnFilterAdvanced;
    private PuzzleAdapter puzzleAdapter;
    private Puzzle currentPuzzle = null;
    private int currentPuzzleStep = 0;
    private int puzzlePlayerMovesCount = 0;
    private boolean isPuzzleDeviated = false;
    private static final int PUZZLE_BOT_ELO = 2100;
    private boolean isPuzzleFailed = false;
    private boolean isPuzzleSolved = false;

    // Game Screen Views
    private ChessBoardView chessBoardView;
    private LinearLayout cardTopPlayer;
    private ImageView ivTopAvatar;
    private TextView tvTopName;
    private TextView tvTopDiff;
    private TextView tvTopStatus;

    private LinearLayout layoutTopCapturedContainer;
    private LinearLayout layoutTopCapturedRow1;
    private LinearLayout layoutTopCapturedRow2;

    private LinearLayout bannerMoveAlert;
    private ImageView ivBannerIcon;
    private TextView tvBannerText;

    private LinearLayout cardBottomPlayer;
    private ImageView ivBottomAvatar;
    private TextView tvBottomName;
    private TextView tvBottomDiff;
    private TextView tvTurnIndicator;

    private LinearLayout layoutBottomCapturedContainer;
    private LinearLayout layoutBottomCapturedRow1;
    private LinearLayout layoutBottomCapturedRow2;

    private HorizontalScrollView hsvMoveHistory;
    private TextView tvMoveHistory;
    private MaterialButton btnNewGame;
    private MaterialButton btnUndo;
    private MaterialButton btnFlip;
    private MaterialButton btnResign;

    // Settings Screen Views
    private LinearLayout btnSelectBoardTheme;
    private LinearLayout btnSelectPieceTheme;
    private TextView tvSelectedBoardTheme;
    private TextView tvSelectedPieceTheme;
    private ThemePreviewBoardView themePreviewBoardView;
    private int currentBoardThemeIndex = 0;
    private int currentPieceThemeIndex = 0;
    private TextView tvSettingsEloLabel;
    private SeekBar sliderSettingsElo;
    private SwitchMaterial switchAnimations;
    private SwitchMaterial switchHighlightLastMove;
    private SwitchMaterial switchShowLegalMoveDots;
    private SwitchMaterial switchShowCoordinates;
    private SwitchMaterial switchCheckIndicator;
    private SwitchMaterial switchAlwaysPromoteToQueen;
    private SwitchMaterial switchAutoRotateBoard;
    private SwitchMaterial switchSound;
    private SwitchMaterial switchVibration;

    // Settings Legal Card Views
    private View btnSettingsTerms;
    private View btnSettingsPrivacy;
    private View btnSettingsLicenses;

    private boolean highlightLastMove = true;
    private boolean showLegalMoveDots = true;
    private boolean showCoordinates = true;
    private boolean checkIndicator = true;
    private boolean alwaysPromoteToQueen = false;
    private boolean autoRotateBoard = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        boolean soundEnabled = prefs.getBoolean(KEY_SOUND, true);
        hapticEnabled = prefs.getBoolean(KEY_HAPTIC, true);
        int themeIdx = prefs.getInt(KEY_THEME, 0);
        int pieceIdx = prefs.getInt(KEY_PIECES_THEME, 0);
        currentBoardThemeIndex = themeIdx;
        currentPieceThemeIndex = pieceIdx;
        boolean animsEnabled = prefs.getBoolean(KEY_ANIMATIONS, true);
        highlightLastMove = prefs.getBoolean(KEY_HIGHLIGHT_LAST_MOVE, true);
        showLegalMoveDots = prefs.getBoolean(KEY_SHOW_LEGAL_MOVE_DOTS, true);
        showCoordinates = prefs.getBoolean(KEY_SHOW_COORDINATES, true);
        checkIndicator = prefs.getBoolean(KEY_CHECK_INDICATOR, true);
        alwaysPromoteToQueen = prefs.getBoolean(KEY_ALWAYS_PROMOTE_QUEEN, false);
        autoRotateBoard = prefs.getBoolean(KEY_AUTO_ROTATE_BOARD, true);
        if (prefs.contains("show_arrow_move") || prefs.contains("arrow_enabled")) {
            prefs.edit().remove("show_arrow_move").remove("arrow_enabled").apply();
        }
        engineElo = progressToElo(eloToProgress(prefs.getInt(KEY_ELO, 1400)));
        gameMode = prefs.getInt(KEY_MODE, MODE_PC_VS_PLAYER);

        soundManager = new SoundManager(this);
        soundManager.setEnabled(soundEnabled);

        hapticManager = new HapticManager(this);
        hapticManager.setEnabled(hapticEnabled);

        try {
            vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        } catch (Exception ignored) {}

        game = new ChessGame();

        initViews();
        setupListeners();

        // Apply saved visual preferences to ChessBoardView
        chessBoardView.setHapticManager(hapticManager);
        chessBoardView.setThemeIndex(themeIdx);
        chessBoardView.setPieceThemeIndex(pieceIdx);
        chessBoardView.setAnimationsEnabled(animsEnabled);
        chessBoardView.setHighlightLastMove(highlightLastMove);
        chessBoardView.setShowLegalMoveDots(showLegalMoveDots);
        chessBoardView.setShowCoordinates(showCoordinates);
        chessBoardView.setShowCheckIndicator(checkIndicator);
        chessBoardView.setAlwaysPromoteToQueen(alwaysPromoteToQueen);

        // Sync settings UI switches and theme selector
        syncSettingsUi(themeIdx, pieceIdx, animsEnabled, soundEnabled, hapticEnabled);

        // Preload match stats
        refreshStatsUi();

        // Setup Firebase Authentication and Leaderboard
        setupAuth();

        if (savedInstanceState != null) {
            restoreState(savedInstanceState);
            showScreen(SCREEN_GAME);
        } else {
            // Initialize game state in background and present clean Home screen
            startNewGame(gameMode, humanSide, engineElo, false);
            showScreen(SCREEN_HOME);
        }
    }

    private void initViews() {
        // Common Top Bar
        btnTopBack = findViewById(R.id.btnTopBack);
        ivBrandIcon = findViewById(R.id.ivBrandIcon);
        tvAppTitle = findViewById(R.id.tvAppTitle);
        btnTopProfileAvatar = findViewById(R.id.btnTopProfileAvatar);
        ivTopProfileAvatarIcon = findViewById(R.id.ivTopProfileAvatarIcon);
        String initialAvatar = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getString(KEY_PLAYER_AVATAR + "_guest", AvatarManager.DEFAULT_AVATAR);
        if (ivTopProfileAvatarIcon != null) {
            AvatarManager.loadAvatarIntoImageView(this, initialAvatar, ivTopProfileAvatarIcon, 72);
        }

        // Bottom Navigation Bar
        bottomNavigationBar = findViewById(R.id.bottomNavigationBar);
        btnBottomPlay = findViewById(R.id.btnBottomPlay);
        ivBottomPlayIcon = findViewById(R.id.ivBottomPlayIcon);
        tvBottomPlayLabel = findViewById(R.id.tvBottomPlayLabel);
        btnBottomLeaderboard = findViewById(R.id.btnBottomLeaderboard);
        ivBottomLeaderboardIcon = findViewById(R.id.ivBottomLeaderboardIcon);
        tvBottomLeaderboardLabel = findViewById(R.id.tvBottomLeaderboardLabel);
        btnBottomSettings = findViewById(R.id.btnBottomSettings);
        ivBottomSettingsIcon = findViewById(R.id.ivBottomSettingsIcon);
        tvBottomSettingsLabel = findViewById(R.id.tvBottomSettingsLabel);

        // Screen Layouts
        layoutHomeScreen = findViewById(R.id.layoutHomeScreen);
        layoutGameScreen = findViewById(R.id.layoutGameScreen);
        layoutSettingsScreen = findViewById(R.id.layoutSettingsScreen);
        layoutLeaderboardScreen = findViewById(R.id.layoutLeaderboardScreen);
        layoutProfileSetupScreen = findViewById(R.id.layoutProfileSetupScreen);

        // Profile Setup Screen Views
        tvSetupPlayerUid = findViewById(R.id.tvSetupPlayerUid);
        btnCopyUid = findViewById(R.id.btnCopyUid);
        tilSetupPlayerName = findViewById(R.id.tilSetupPlayerName);
        etSetupPlayerName = findViewById(R.id.etSetupPlayerName);
        tilSetupCountry = findViewById(R.id.tilSetupCountry);
        actvSetupCountry = findViewById(R.id.actvSetupCountry);
        tilSetupChessLevel = findViewById(R.id.tilSetupChessLevel);
        actvSetupChessLevel = findViewById(R.id.actvSetupChessLevel);
        layoutSetupError = findViewById(R.id.layoutSetupError);
        tvSetupErrorMessage = findViewById(R.id.tvSetupErrorMessage);
        btnSaveProfile = findViewById(R.id.btnSaveProfile);
        progressSaveProfile = findViewById(R.id.progressSaveProfile);

        // Leaderboard Views
        tvLeaderboardSeasonTitle = findViewById(R.id.tvLeaderboardSeasonTitle);
        tvLeaderboardCutoffNotice = findViewById(R.id.tvLeaderboardCutoffNotice);
        btnRefreshLeaderboard = findViewById(R.id.btnRefreshLeaderboard);
        rvLeaderboard = findViewById(R.id.rvLeaderboard);
        progressLeaderboard = findViewById(R.id.progressLeaderboard);
        layoutLeaderboardError = findViewById(R.id.layoutLeaderboardError);
        tvLeaderboardError = findViewById(R.id.tvLeaderboardError);
        btnRetryLeaderboard = findViewById(R.id.btnRetryLeaderboard);
        layoutLeaderboardEmpty = findViewById(R.id.layoutLeaderboardEmpty);
        layoutCurrentPlayerSticky = findViewById(R.id.layoutCurrentPlayerSticky);
        tvStickyUserRank = findViewById(R.id.tvStickyUserRank);
        tvStickyUserName = findViewById(R.id.tvStickyUserName);
        tvStickyUserStatus = findViewById(R.id.tvStickyUserStatus);
        tvStickyUserScore = findViewById(R.id.tvStickyUserScore);

        rvLeaderboard.setLayoutManager(new LinearLayoutManager(this));
        leaderboardAdapter = new LeaderboardAdapter();
        rvLeaderboard.setAdapter(leaderboardAdapter);

        // Home Screen Views
        tvHomeGreeting = findViewById(R.id.tvHomeGreeting);
        tvHomeUserStatus = findViewById(R.id.tvHomeUserStatus);
        homeActiveMatchPanel = findViewById(R.id.homeActiveMatchPanel);
        tvHomeActiveDetail = findViewById(R.id.tvHomeActiveDetail);
        btnHomeResumeMatch = findViewById(R.id.btnHomeResumeMatch);
        cardModeAi = findViewById(R.id.cardModeAi);
        tvHomeAiSubtitle = findViewById(R.id.tvHomeAiSubtitle);
        cardModePassAndPlay = findViewById(R.id.cardModePassAndPlay);
        cardModePuzzles = findViewById(R.id.cardModePuzzles);
        tvHomePuzzlesSubtitle = findViewById(R.id.tvHomePuzzlesSubtitle);
        tvStatPlayed = findViewById(R.id.tvStatPlayed);
        tvStatWins = findViewById(R.id.tvStatWins);
        tvStatLosses = findViewById(R.id.tvStatLosses);
        tvStatDraws = findViewById(R.id.tvStatDraws);

        // Puzzles Screen Views
        layoutPuzzlesListScreen = findViewById(R.id.layoutPuzzlesListScreen);
        rvPuzzlesGrid = findViewById(R.id.rvPuzzlesGrid);
        tvPuzzlesSolvedCount = findViewById(R.id.tvPuzzlesSolvedCount);
        pbPuzzlesProgress = findViewById(R.id.pbPuzzlesProgress);
        btnFilterAll = findViewById(R.id.btnFilterAll);
        btnFilterBeginner = findViewById(R.id.btnFilterBeginner);
        btnFilterIntermediate = findViewById(R.id.btnFilterIntermediate);
        btnFilterAdvanced = findViewById(R.id.btnFilterAdvanced);

        if (rvPuzzlesGrid != null) {
            rvPuzzlesGrid.setLayoutManager(new GridLayoutManager(this, 4));
            puzzleAdapter = new PuzzleAdapter(this, PuzzleManager.getAllPuzzles(this), this::startPuzzle);
            rvPuzzlesGrid.setAdapter(puzzleAdapter);
        }

        // Game Screen Views
        chessBoardView = findViewById(R.id.chessBoardView);
        chessBoardView.setGame(game);
        chessBoardView.setBoardListener(this);

        cardTopPlayer = findViewById(R.id.cardTopPlayer);
        ivTopAvatar = findViewById(R.id.ivTopAvatar);
        tvTopName = findViewById(R.id.tvTopName);
        if (tvTopName != null) tvTopName.setSelected(true);
        tvTopDiff = findViewById(R.id.tvTopDiff);
        tvTopStatus = findViewById(R.id.tvTopStatus);
        layoutTopCapturedContainer = findViewById(R.id.layoutTopCapturedContainer);
        layoutTopCapturedRow1 = findViewById(R.id.layoutTopCapturedRow1);
        layoutTopCapturedRow2 = findViewById(R.id.layoutTopCapturedRow2);

        cardBottomPlayer = findViewById(R.id.cardBottomPlayer);
        ivBottomAvatar = findViewById(R.id.ivBottomAvatar);
        tvBottomName = findViewById(R.id.tvBottomName);
        if (tvBottomName != null) tvBottomName.setSelected(true);
        tvBottomDiff = findViewById(R.id.tvBottomDiff);
        tvTurnIndicator = findViewById(R.id.tvTurnIndicator);
        layoutBottomCapturedContainer = findViewById(R.id.layoutBottomCapturedContainer);
        layoutBottomCapturedRow1 = findViewById(R.id.layoutBottomCapturedRow1);
        layoutBottomCapturedRow2 = findViewById(R.id.layoutBottomCapturedRow2);

        hsvMoveHistory = findViewById(R.id.hsvMoveHistory);
        tvMoveHistory = findViewById(R.id.tvMoveHistory);
        btnNewGame = findViewById(R.id.btnNewGame);
        btnUndo = findViewById(R.id.btnUndo);
        btnFlip = findViewById(R.id.btnFlip);
        btnResign = findViewById(R.id.btnResign);

        // Settings Screen Views
        btnSelectBoardTheme = findViewById(R.id.btnSelectBoardTheme);
        btnSelectPieceTheme = findViewById(R.id.btnSelectPieceTheme);
        tvSelectedBoardTheme = findViewById(R.id.tvSelectedBoardTheme);
        tvSelectedPieceTheme = findViewById(R.id.tvSelectedPieceTheme);
        themePreviewBoardView = findViewById(R.id.themePreviewBoardView);

        tvSettingsEloLabel = findViewById(R.id.tvSettingsEloLabel);
        sliderSettingsElo = findViewById(R.id.sliderSettingsElo);
        switchHighlightLastMove = findViewById(R.id.switchHighlightLastMove);
        switchShowLegalMoveDots = findViewById(R.id.switchShowLegalMoveDots);
        switchShowCoordinates = findViewById(R.id.switchShowCoordinates);
        switchCheckIndicator = findViewById(R.id.switchCheckIndicator);
        switchAlwaysPromoteToQueen = findViewById(R.id.switchAlwaysPromoteToQueen);
        switchAutoRotateBoard = findViewById(R.id.switchAutoRotateBoard);
        switchAnimations = findViewById(R.id.switchAnimations);
        switchSound = findViewById(R.id.switchSound);
        switchVibration = findViewById(R.id.switchVibration);

        btnSettingsTerms = findViewById(R.id.btnSettingsTerms);
        btnSettingsPrivacy = findViewById(R.id.btnSettingsPrivacy);
        btnSettingsLicenses = findViewById(R.id.btnSettingsLicenses);

        updateSoundButtonIcon();
    }

    private void setupListeners() {
        // Top Bar Navigation
        btnTopBack.setOnClickListener(v -> {
            if (isAnyDialogShowing()) {
                dismissActiveDialog();
                return;
            }
            if (currentScreen == SCREEN_GAME && gameMode == MODE_PUZZLE) {
                if (!isPuzzleSolved && !isPuzzleFailed) {
                    showConfirmExitPuzzleDialog();
                } else {
                    showScreen(SCREEN_PUZZLES_LIST);
                }
            } else if (currentScreen == SCREEN_PUZZLES_LIST) {
                showScreen(SCREEN_HOME);
            } else if (currentScreen == SCREEN_GAME && game != null && !game.isGameOver()) {
                showConfirmExitGameDialog();
            } else {
                showScreen(SCREEN_HOME);
            }
        });
        btnTopProfileAvatar.setOnClickListener(v -> {
            if (isAnyDialogShowing()) return;
            showProfileDialog();
        });
        MaterialButton btnHomeEditProfile = findViewById(R.id.btnHomeEditProfile);
        if (btnHomeEditProfile != null) {
            btnHomeEditProfile.setOnClickListener(v -> {
                if (isAnyDialogShowing()) return;
                showProfileDialog();
            });
        }

        // Bottom Navigation Bar
        btnBottomPlay.setOnClickListener(v -> showScreen(SCREEN_HOME));
        btnBottomLeaderboard.setOnClickListener(v -> showScreen(SCREEN_LEADERBOARD));
        btnBottomSettings.setOnClickListener(v -> showScreen(SCREEN_SETTINGS));

        // Leaderboard Controls
        btnRefreshLeaderboard.setOnClickListener(v -> loadLeaderboard(true));
        btnRetryLeaderboard.setOnClickListener(v -> loadLeaderboard(true));

        // Home Screen Game Mode Cards
        updateHomeAiSubtitle();
        cardModeAi.setOnClickListener(v -> {
            if (isAnyDialogShowing()) return;
            showAiSetupDialog();
        });
        cardModePassAndPlay.setOnClickListener(v -> {
            SavedGameManager.clearSavedGame(this);
            startNewGame(MODE_TWO_PLAYER, ChessGame.Side.WHITE, engineElo, true);
            showScreen(SCREEN_GAME);
        });
        if (cardModePuzzles != null) {
            cardModePuzzles.setOnClickListener(v -> showScreen(SCREEN_PUZZLES_LIST));
        }

        // Puzzle Filters
        if (btnFilterAll != null) btnFilterAll.setOnClickListener(v -> updatePuzzleFilter("All", btnFilterAll));
        if (btnFilterBeginner != null) btnFilterBeginner.setOnClickListener(v -> updatePuzzleFilter("Beginner", btnFilterBeginner));
        if (btnFilterIntermediate != null) btnFilterIntermediate.setOnClickListener(v -> updatePuzzleFilter("Intermediate", btnFilterIntermediate));
        if (btnFilterAdvanced != null) btnFilterAdvanced.setOnClickListener(v -> updatePuzzleFilter("Advanced", btnFilterAdvanced));
        btnHomeResumeMatch.setOnClickListener(v -> {
            SavedGameManager.SavedGameState savedState = SavedGameManager.loadSavedGame(this);
            if (savedState != null && savedState.game != null) {
                this.game = savedState.game;
                this.gameMode = savedState.gameMode;
                this.humanSide = savedState.humanSide;
                this.engineElo = savedState.engineElo;
                this.isMatchOutcomeRecorded = false;
                this.isScoreSyncedForMatch = false;

                chessBoardView.setGame(this.game);
                chessBoardView.setFlipped(savedState.isFlipped);
                chessBoardView.setTwoPlayerMode(savedState.gameMode == MODE_TWO_PLAYER);
                chessBoardView.setInputEnabled(true);

                // Consume snapshot upon resume as per requirements
                SavedGameManager.clearSavedGame(this);

                updateUi();
                showScreen(SCREEN_GAME);

                if (gameMode == MODE_PC_VS_PLAYER && game.sideToMove() != humanSide && !game.isGameOver()) {
                    triggerAiMove();
                } else {
                    String turnStr = (game.sideToMove() == ChessGame.Side.WHITE) ? "White" : "Black";
                    showBanner(R.drawable.ic_circle_status, R.color.green_accent,
                            "Match Resumed — " + turnStr + " to move", R.drawable.bg_banner_normal);
                }
            } else {
                Toast.makeText(this, "No saved match found to resume.", Toast.LENGTH_SHORT).show();
                homeActiveMatchPanel.setVisibility(View.GONE);
            }
        });

        // Game Screen Controls
        btnNewGame.setOnClickListener(v -> {
            if (isAnyDialogShowing()) return;
            if (gameMode == MODE_PUZZLE && currentPuzzle != null) {
                startPuzzle(currentPuzzle);
            } else {
                showNewGameDialog();
            }
        });
        btnUndo.setOnClickListener(v -> {
            if (gameMode == MODE_PUZZLE && currentPuzzle != null) {
                startPuzzle(currentPuzzle);
            } else {
                handleUndo();
            }
        });
        btnFlip.setOnClickListener(v -> chessBoardView.setFlipped(!chessBoardView.isFlipped()));
        if (btnResign != null) {
            btnResign.setOnClickListener(v -> {
                if (isAnyDialogShowing()) return;
                showResignDialog();
            });
        }

        // Settings Screen Controls
        btnSelectBoardTheme.setOnClickListener(v -> {
            if (isAnyDialogShowing()) return;
            showBoardSelectionDialog();
        });
        btnSelectPieceTheme.setOnClickListener(v -> {
            if (isAnyDialogShowing()) return;
            showPieceSelectionDialog();
        });

        sliderSettingsElo.setMax(ELO_STEPS_COUNT);
        sliderSettingsElo.setProgress(eloToProgress(engineElo));
        tvSettingsEloLabel.setText(engineElo + " Elo — " + ChessEngine.getSkillTierName(engineElo));
        sliderSettingsElo.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                engineElo = progressToElo(progress);
                tvSettingsEloLabel.setText(engineElo + " Elo — " + ChessEngine.getSkillTierName(engineElo));
                updateHomeAiSubtitle();
                if (fromUser) {
                    savePrefInt(KEY_ELO, engineElo);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        switchHighlightLastMove.setOnCheckedChangeListener((btn, isChecked) -> {
            highlightLastMove = isChecked;
            chessBoardView.setHighlightLastMove(isChecked);
            savePrefBoolean(KEY_HIGHLIGHT_LAST_MOVE, isChecked);
        });

        if (switchShowLegalMoveDots != null) {
            switchShowLegalMoveDots.setOnCheckedChangeListener((btn, isChecked) -> {
                showLegalMoveDots = isChecked;
                chessBoardView.setShowLegalMoveDots(isChecked);
                savePrefBoolean(KEY_SHOW_LEGAL_MOVE_DOTS, isChecked);
            });
        }

        switchShowCoordinates.setOnCheckedChangeListener((btn, isChecked) -> {
            showCoordinates = isChecked;
            chessBoardView.setShowCoordinates(isChecked);
            savePrefBoolean(KEY_SHOW_COORDINATES, isChecked);
        });

        switchCheckIndicator.setOnCheckedChangeListener((btn, isChecked) -> {
            checkIndicator = isChecked;
            chessBoardView.setShowCheckIndicator(isChecked);
            savePrefBoolean(KEY_CHECK_INDICATOR, isChecked);
        });

        switchAlwaysPromoteToQueen.setOnCheckedChangeListener((btn, isChecked) -> {
            alwaysPromoteToQueen = isChecked;
            chessBoardView.setAlwaysPromoteToQueen(isChecked);
            savePrefBoolean(KEY_ALWAYS_PROMOTE_QUEEN, isChecked);
        });

        switchAutoRotateBoard.setOnCheckedChangeListener((btn, isChecked) -> {
            autoRotateBoard = isChecked;
            savePrefBoolean(KEY_AUTO_ROTATE_BOARD, isChecked);
            if (isChecked) {
                updateAutomaticPieceOrientation();
            } else {
                updateAutomaticPieceOrientation();
            }
        });

        switchAnimations.setOnCheckedChangeListener((btn, isChecked) -> {
            chessBoardView.setAnimationsEnabled(isChecked);
            savePrefBoolean(KEY_ANIMATIONS, isChecked);
        });

        switchSound.setOnCheckedChangeListener((btn, isChecked) -> {
            soundManager.setEnabled(isChecked);
            savePrefBoolean(KEY_SOUND, isChecked);
            updateSoundButtonIcon();
        });

        switchVibration.setOnCheckedChangeListener((btn, isChecked) -> {
            hapticEnabled = isChecked;
            if (hapticManager != null) {
                hapticManager.setEnabled(isChecked);
                if (isChecked) {
                    hapticManager.playTick();
                }
            }
            savePrefBoolean(KEY_HAPTIC, isChecked);
        });

        // Settings Legal Documents Listeners
        if (btnSettingsTerms != null) {
            btnSettingsTerms.setOnClickListener(v -> {
                if (isAnyDialogShowing()) return;
                showTermsAndConditionsDialog();
            });
        }
        if (btnSettingsPrivacy != null) {
            btnSettingsPrivacy.setOnClickListener(v -> {
                if (isAnyDialogShowing()) return;
                showPrivacyPolicyDialog();
            });
        }
        if (btnSettingsLicenses != null) {
            btnSettingsLicenses.setOnClickListener(v -> {
                if (isAnyDialogShowing()) return;
                showOpenSourceLicensesDialog();
            });
        }

        // Profile Setup Screen Listeners
        ArrayAdapter<String> countryAdapter = new ArrayAdapter<>(this, R.layout.item_dropdown, CountryData.COUNTRIES);
        actvSetupCountry.setAdapter(countryAdapter);

        ArrayAdapter<String> levelAdapter = new ArrayAdapter<>(this, R.layout.item_dropdown, PlayerProfile.CHESS_LEVELS);
        actvSetupChessLevel.setAdapter(levelAdapter);

        btnCopyUid.setOnClickListener(v -> {
            String uidText = tvSetupPlayerUid.getText().toString();
            android.content.ClipboardManager clipboard = (android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Player UID", uidText));
                Toast.makeText(this, "Player UID copied: " + uidText, Toast.LENGTH_SHORT).show();
            }
        });

        btnSaveProfile.setOnClickListener(v -> handleSaveProfile());

        etSetupPlayerName.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                tilSetupPlayerName.setError(null);
                layoutSetupError.setVisibility(View.GONE);
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        actvSetupCountry.setOnItemClickListener((parent, view, position, id) -> {
            tilSetupCountry.setError(null);
            layoutSetupError.setVisibility(View.GONE);
        });

        actvSetupChessLevel.setOnItemClickListener((parent, view, position, id) -> {
            tilSetupChessLevel.setError(null);
            layoutSetupError.setVisibility(View.GONE);
        });
    }

    /**
     * Centralized Screen Switching with Common Top Bar and Bottom Nav updates
     */
    public void showScreen(int screen) {
        this.currentScreen = screen;

        layoutHomeScreen.setVisibility(screen == SCREEN_HOME ? View.VISIBLE : View.GONE);
        layoutGameScreen.setVisibility(screen == SCREEN_GAME ? View.VISIBLE : View.GONE);
        layoutSettingsScreen.setVisibility(screen == SCREEN_SETTINGS ? View.VISIBLE : View.GONE);
        layoutLeaderboardScreen.setVisibility(screen == SCREEN_LEADERBOARD ? View.VISIBLE : View.GONE);
        layoutProfileSetupScreen.setVisibility(screen == SCREEN_PROFILE_SETUP ? View.VISIBLE : View.GONE);
        if (layoutPuzzlesListScreen != null) {
            layoutPuzzlesListScreen.setVisibility(screen == SCREEN_PUZZLES_LIST ? View.VISIBLE : View.GONE);
        }

        // Bottom Navigation Bar: auto-hide on Game Screen and Profile Setup Screen
        bottomNavigationBar.setVisibility((screen == SCREEN_GAME || screen == SCREEN_PROFILE_SETUP) ? View.GONE : View.VISIBLE);

        int activeColor = ContextCompat.getColor(this, R.color.gold_accent);
        int inactiveColor = ContextCompat.getColor(this, R.color.nav_inactive_tint);

        ivBottomPlayIcon.setColorFilter(screen == SCREEN_HOME ? activeColor : inactiveColor);
        tvBottomPlayLabel.setTextColor(screen == SCREEN_HOME ? activeColor : inactiveColor);

        ivBottomLeaderboardIcon.setColorFilter(screen == SCREEN_LEADERBOARD ? activeColor : inactiveColor);
        tvBottomLeaderboardLabel.setTextColor(screen == SCREEN_LEADERBOARD ? activeColor : inactiveColor);

        ivBottomSettingsIcon.setColorFilter(screen == SCREEN_SETTINGS ? activeColor : inactiveColor);
        tvBottomSettingsLabel.setTextColor(screen == SCREEN_SETTINGS ? activeColor : inactiveColor);

        // Top Bar Updates
        if (screen == SCREEN_PROFILE_SETUP) {
            btnTopBack.setVisibility(View.GONE);
            ivBrandIcon.setVisibility(View.VISIBLE);
            tvAppTitle.setText("Profile Setup");
            btnTopProfileAvatar.setVisibility(View.GONE);
            stopCrownAnimation();
        } else if (screen == SCREEN_HOME) {
            btnTopBack.setVisibility(View.GONE);
            ivBrandIcon.setVisibility(View.VISIBLE);
            tvAppTitle.setText("Off Chass");
            btnTopProfileAvatar.setVisibility(View.VISIBLE);
            startCrownAnimation();

            // Update Home Active Game Status
            boolean hasSavedGame = SavedGameManager.hasSavedGame(this);
            homeActiveMatchPanel.setVisibility(hasSavedGame ? View.VISIBLE : View.GONE);
            if (hasSavedGame) {
                SavedGameManager.SavedGameState savedState = SavedGameManager.loadSavedGame(this);
                if (savedState != null) {
                    String modeText = (savedState.gameMode == MODE_PC_VS_PLAYER)
                            ? "vs Computer (" + savedState.engineElo + " Elo)"
                            : "2-Player Match";
                    tvHomeActiveDetail.setText("Move " + savedState.moveNumber + " • " + savedState.turnText + " to move • " + modeText);
                }
            }
            updateHomeAiSubtitle();
            updatePuzzlesProgressUi();
            refreshStatsUi();
            updateProfileUi(AuthManager.getInstance().getCurrentProfile());
        } else if (screen == SCREEN_GAME) {
            btnTopBack.setVisibility(View.VISIBLE);
            ivBrandIcon.setVisibility(View.GONE);
            btnTopProfileAvatar.setVisibility(View.GONE);
        }

        if (screen == SCREEN_GAME) {
            updateAutomaticPieceOrientation();
            if (gameMode == MODE_PUZZLE && currentPuzzle != null) {
                tvAppTitle.setText("Puzzle #" + currentPuzzle.id + " • " + getPuzzleMoveCounterString());
            } else {
                tvAppTitle.setText(gameMode == MODE_PC_VS_PLAYER ? "vs Computer" : "2-Player Match");
            }
            chessBoardView.invalidate();
            stopCrownAnimation();
        } else if (screen == SCREEN_PUZZLES_LIST) {
            btnTopBack.setVisibility(View.VISIBLE);
            ivBrandIcon.setVisibility(View.GONE);
            btnTopProfileAvatar.setVisibility(View.GONE);
            tvAppTitle.setText("Chess Puzzles");
            stopCrownAnimation();
            if (puzzleAdapter != null) {
                puzzleAdapter.notifyDataSetChanged();
            }
            updatePuzzlesProgressUi();
        } else if (screen == SCREEN_LEADERBOARD) {
            btnTopBack.setVisibility(View.VISIBLE);
            ivBrandIcon.setVisibility(View.GONE);
            btnTopProfileAvatar.setVisibility(View.GONE);
            tvAppTitle.setText("Leaderboard");
            loadLeaderboard(false);
            stopCrownAnimation();
        } else {
            btnTopBack.setVisibility(View.VISIBLE);
            ivBrandIcon.setVisibility(View.GONE);
            btnTopProfileAvatar.setVisibility(View.GONE);
            tvAppTitle.setText("Settings");
            stopCrownAnimation();
        }
    }

    private void updateSoundButtonIcon() {
        // Sound button removed from Home Screen top bar
    }

    private void selectBoardTheme(int index) {
        currentBoardThemeIndex = index;
        chessBoardView.setThemeIndex(index);
        savePrefInt(KEY_THEME, index);
        if (themePreviewBoardView != null) {
            themePreviewBoardView.setBoardThemeIndex(index);
        }
        if (tvSelectedBoardTheme != null && index >= 0 && index < ChessBoardView.THEME_NAMES.length) {
            tvSelectedBoardTheme.setText(ChessBoardView.THEME_NAMES[index]);
        }
    }

    private void selectPieceTheme(int index) {
        currentPieceThemeIndex = index;
        chessBoardView.setPieceThemeIndex(index);
        savePrefInt(KEY_PIECES_THEME, index);
        if (themePreviewBoardView != null) {
            themePreviewBoardView.setPieceThemeIndex(index);
        }
        if (tvSelectedPieceTheme != null) {
            tvSelectedPieceTheme.setText(PieceThemeManager.getThemeName(index));
        }
        updateUi();
    }

    private void syncSettingsUi(int themeIdx, int pieceIdx, boolean anims, boolean sound, boolean haptic) {
        if (tvSelectedBoardTheme != null && themeIdx >= 0 && themeIdx < ChessBoardView.THEME_NAMES.length) {
            tvSelectedBoardTheme.setText(ChessBoardView.THEME_NAMES[themeIdx]);
        }
        if (tvSelectedPieceTheme != null) {
            tvSelectedPieceTheme.setText(PieceThemeManager.getThemeName(pieceIdx));
        }
        if (themePreviewBoardView != null) {
            themePreviewBoardView.setThemes(themeIdx, pieceIdx);
        }
        if (switchHighlightLastMove != null) switchHighlightLastMove.setChecked(highlightLastMove);
        if (switchShowLegalMoveDots != null) switchShowLegalMoveDots.setChecked(showLegalMoveDots);
        if (switchShowCoordinates != null) switchShowCoordinates.setChecked(showCoordinates);
        if (switchCheckIndicator != null) switchCheckIndicator.setChecked(checkIndicator);
        if (switchAlwaysPromoteToQueen != null) switchAlwaysPromoteToQueen.setChecked(alwaysPromoteToQueen);
        if (switchAutoRotateBoard != null) switchAutoRotateBoard.setChecked(autoRotateBoard);
        if (switchAnimations != null) switchAnimations.setChecked(anims);
        if (switchSound != null) switchSound.setChecked(sound);
        if (switchVibration != null) switchVibration.setChecked(haptic);
    }

    // Centralized modal dialog tracking to prevent duplicate / concurrent popups
    private Dialog activeDialog = null;
    private long lastDialogLaunchTime = 0L;
    private static final long DIALOG_DEBOUNCE_MS = 450L;

    public boolean isAnyDialogShowing() {
        return activeDialog != null && activeDialog.isShowing();
    }

    public Dialog getActiveDialog() {
        return activeDialog;
    }

    public void dismissActiveDialog() {
        if (activeDialog != null) {
            try {
                if (activeDialog.isShowing()) {
                    activeDialog.dismiss();
                }
            } catch (Exception ignored) {}
            activeDialog = null;
        }
    }

    /**
     * Standardizes dialog sizing, background, positioning, and responsive width
     * across all devices (phones & tablets), matching the Profile Dialog styling.
     */
    private void setupDialogWindow(Dialog dialog) {
        if (dialog == null) return;
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setWindowAnimations(android.R.style.Animation_Dialog);
            DisplayMetrics dm = getResources().getDisplayMetrics();
            int screenWidth = dm.widthPixels;
            // 90% of screen width on phones, capped at 385dp on tablets for a compact, clean look
            int targetWidth = (int) (screenWidth * 0.90f);
            int maxWidth = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 385, dm);
            int finalWidth = Math.min(targetWidth, maxWidth);

            window.setLayout(finalWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.CENTER);
        }
    }

    private void showCustomDialog(Dialog dialog) {
        showCustomDialog(dialog, false);
    }

    private void showCustomDialog(Dialog dialog, boolean allowChild) {
        if (isFinishing() || isDestroyed() || dialog == null) return;
        long now = SystemClock.elapsedRealtime();
        if (now - lastDialogLaunchTime < DIALOG_DEBOUNCE_MS) {
            return;
        }
        if (activeDialog != null && activeDialog.isShowing() && !allowChild) {
            return;
        }
        lastDialogLaunchTime = now;
        final Dialog parentDialog = (allowChild && activeDialog != null && activeDialog.isShowing()) ? activeDialog : null;
        activeDialog = dialog;

        dialog.setOnDismissListener(d -> {
            if (activeDialog == dialog) {
                activeDialog = parentDialog;
            }
        });

        setupDialogWindow(dialog);
        dialog.setOnShowListener(d -> setupDialogWindow(dialog));
        dialog.show();
    }

    private void setupLegalDialogWindow(Dialog dialog) {
        if (dialog == null) return;
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setWindowAnimations(android.R.style.Animation_Dialog);
            DisplayMetrics dm = getResources().getDisplayMetrics();
            int screenWidth = dm.widthPixels;
            int screenHeight = dm.heightPixels;
            int targetWidth = (int) (screenWidth * 0.92f);
            int maxWidth = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 440, dm);
            int finalWidth = Math.min(targetWidth, maxWidth);

            int targetHeight = (int) (screenHeight * 0.82f);
            int maxHeight = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 660, dm);
            int finalHeight = Math.min(targetHeight, maxHeight);

            window.setLayout(finalWidth, finalHeight);
            window.setGravity(Gravity.CENTER);
        }
    }

    private void showLegalDialog(String title, String subtitle, String htmlContent) {
        if (isFinishing() || isDestroyed()) return;
        if (activeDialog != null && activeDialog.isShowing()) return;
        long now = SystemClock.elapsedRealtime();
        if (now - lastDialogLaunchTime < DIALOG_DEBOUNCE_MS) return;
        lastDialogLaunchTime = now;

        Dialog dialog = new Dialog(this);
        activeDialog = dialog;
        dialog.setOnDismissListener(d -> {
            if (activeDialog == dialog) {
                activeDialog = null;
            }
        });
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_legal_doc);

        TextView tvTitle = dialog.findViewById(R.id.tvLegalTitle);
        TextView tvSubtitle = dialog.findViewById(R.id.tvLegalSubtitle);
        TextView tvContent = dialog.findViewById(R.id.tvLegalContent);
        TextView btnCloseTop = dialog.findViewById(R.id.btnCloseLegalTop);
        MaterialButton btnCloseBottom = dialog.findViewById(R.id.btnLegalCloseBottom);

        if (tvTitle != null) tvTitle.setText(title);
        if (tvSubtitle != null) tvSubtitle.setText(subtitle);
        if (tvContent != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                tvContent.setText(Html.fromHtml(htmlContent, Html.FROM_HTML_MODE_LEGACY));
            } else {
                tvContent.setText(Html.fromHtml(htmlContent));
            }
        }

        if (btnCloseTop != null) {
            btnCloseTop.setOnClickListener(v -> dialog.dismiss());
        }
        if (btnCloseBottom != null) {
            btnCloseBottom.setOnClickListener(v -> dialog.dismiss());
        }

        setupLegalDialogWindow(dialog);
        dialog.setOnShowListener(d -> setupLegalDialogWindow(dialog));
        dialog.show();
    }

    private void showTermsAndConditionsDialog() {
        String termsHtml = "<b>TERMS &amp; CONDITIONS</b><br/>" +
                "<font color=\"#97958D\">Last Updated: October 2026 • Version 2.1.0</font><br/><br/>" +
                "<b><font color=\"#D97757\">1. Acceptance of Terms</font></b><br/>" +
                "By installing, accessing, or playing Off Chass, you agree to be bound by these Terms &amp; Conditions. If you do not agree to these terms, please do not use the application.<br/><br/>" +
                "<b><font color=\"#D97757\">2. License &amp; Use of the App</font></b><br/>" +
                "Ruplebs grants you a personal, non-exclusive, non-transferable, revocable license to use Off Chass for personal, non-commercial entertainment and skill improvement. All rights not expressly granted are reserved.<br/><br/>" +
                "<b><font color=\"#D97757\">3. Fair Play &amp; Community Standards</font></b><br/>" +
                "Off Chass values integrity and fair competition on the Global Leaderboard:<br/><br/>" +
                "• <b>No Cheating:</b> You agree not to use automated chess bots, external engine assistance, or algorithmic move analyzers during rated leaderboard play.<br/><br/>" +
                "• <b>Sportsmanship:</b> Profile names and avatars must not contain offensive, abusive, defamatory, or unlawful language or iconography.<br/><br/>" +
                "• Accounts found violating fair play guidelines may be reset or restricted from ranked competition.<br/><br/>" +
                "<b><font color=\"#D97757\">4. Offline First &amp; Connectivity</font></b><br/>" +
                "Off Chass is designed as an offline-first cleanroom chess application. Single-player matches against the computer and local Pass &amp; Play do not require any network connection. Internet connectivity is only required to synchronize leaderboard standings and cloud profile ratings.<br/><br/>" +
                "<b><font color=\"#D97757\">5. Intellectual Property</font></b><br/>" +
                "• The rules of standard Chess are in the public domain.<br/><br/>" +
                "• Original code, user interface, brand assets, and custom artwork of Off Chass are protected by copyright and intellectual property laws.<br/><br/>" +
                "• Third-party piece themes, typography, and libraries are used under their respective open-source licenses as detailed in the Legal section.<br/><br/>" +
                "<b><font color=\"#D97757\">6. Disclaimer of Warranties</font></b><br/>" +
                "Off Chass is provided on an &quot;AS IS&quot; and &quot;AS AVAILABLE&quot; basis without warranties of any kind, whether express or implied. While we strive for zero bugs and optimal performance, we do not guarantee uninterrupted or error-free gameplay.<br/><br/>" +
                "<b><font color=\"#D97757\">7. Limitation of Liability</font></b><br/>" +
                "In no event shall the developers of Off Chass be liable for any indirect, incidental, or consequential damages arising from the use or inability to use the application.<br/><br/>" +
                "<b><font color=\"#D97757\">8. Updates &amp; Modifications</font></b><br/>" +
                "We may periodically update these Terms to reflect new features, performance improvements, or legal requirements. Continued use of the application constitutes acceptance of updated terms.";

        showLegalDialog("TERMS & CONDITIONS", "Last Updated: October 2026 • Version 2.1.0", termsHtml);
    }

    private void showPrivacyPolicyDialog() {
        String privacyHtml = "<b>PRIVACY POLICY</b><br/>" +
                "<font color=\"#97958D\">Effective Date: October 2026 • Version 2.1.0</font><br/><br/>" +
                "<b><font color=\"#D97757\">1. Our Core Privacy Principle</font></b><br/>" +
                "Off Chass is built with a strict privacy-by-design, zero-telemetry philosophy. We do not sell your data, we do not track your online activities, and we do not include third-party advertising or invasive tracking SDKs.<br/><br/>" +
                "<b><font color=\"#D97757\">2. Information We Process</font></b><br/>" +
                "• <b>Guest Mode (Default):</b> When you play as a Guest, a random anonymous numeric UID is generated locally on your device. Match statistics and settings are saved solely on your device storage.<br/><br/>" +
                "• <b>Optional Google Sign-In:</b> If you choose to link a Google Account to preserve your Global Leaderboard ranking, Google Authentication provides your public display name, email, and avatar ID.<br/><br/>" +
                "• <b>Strict Email Privacy:</b> Your email address is used solely for secure Firebase Authentication identity verification and is never displayed publicly on leaderboards or shared with any third party.<br/><br/>" +
                "• <b>Gameplay &amp; Preferences:</b> Board themes, piece themes, sound/haptic toggles, and saved matches are stored locally on your device using Android SharedPreferences and local storage.<br/><br/>" +
                "<b><font color=\"#D97757\">3. App Permissions</font></b><br/>" +
                "Off Chass requests only the absolute minimum permissions required for operation:<br/><br/>" +
                "• <b>android.permission.VIBRATE:</b> Used exclusively to provide tactile haptic feedback during piece moves, captures, checks, and settings interactions.<br/><br/>" +
                "• <b>android.permission.INTERNET:</b> Used exclusively to sync Global Top 100 leaderboard rankings via Google Firebase Firestore.<br/><br/>" +
                "• <b>android.permission.ACCESS_NETWORK_STATE:</b> Used to check connectivity status before attempting to reach cloud leaderboard services.<br/><br/>" +
                "No camera, microphone, contacts, storage permissions, or location tracking are requested.<br/><br/>" +
                "<b><font color=\"#D97757\">4. Data Storage &amp; Cloud Security</font></b><br/>" +
                "Cloud leaderboard data is hosted on Google Cloud Firebase Firestore with strict database rules ensuring players can only update their own profile and authenticated game ratings.<br/><br/>" +
                "<b><font color=\"#D97757\">5. Your Data Rights &amp; Control</font></b><br/>" +
                "You have full control over your data:<br/><br/>" +
                "• You can customize your player display name, country flag, and avatar at any time in Profile Settings.<br/><br/>" +
                "• You can reset local statistics or play 100% offline at any time without linking an account.<br/><br/>" +
                "• You can sign out or switch accounts at your convenience.<br/><br/>" +
                "<b><font color=\"#D97757\">6. Children&#39;s Privacy</font></b><br/>" +
                "Off Chass is safe for all age groups. We do not knowingly collect personal information from children under 13, and the game does not feature chat, unmoderated messaging, or behavioral targeting.<br/><br/>" +
                "<b><font color=\"#D97757\">7. Policy Updates</font></b><br/>" +
                "Any updates to our Privacy Policy will be reflected in-app with a revised effective date.";

        showLegalDialog("PRIVACY POLICY", "Effective Date: October 2026 • Version 2.1.0", privacyHtml);
    }

    private void showOpenSourceLicensesDialog() {
        String licensesHtml = "<b>OPEN SOURCE LICENSES &amp; ATTRIBUTIONS</b><br/>" +
                "<font color=\"#97958D\">Off Chass Version 2.1.0 • October 2026</font><br/><br/>" +
                "<b><font color=\"#D97757\">1. AndroidSVG</font></b><br/>" +
                "Copyright 2013-2018 Paul LeBeau, caverock.com<br/>" +
                "Licensed under the Apache License, Version 2.0 (the &quot;License&quot;); you may not use this file except in compliance with the License.<br/>" +
                "You may obtain a copy of the License at:<br/>" +
                "http://www.apache.org/licenses/LICENSE-2.0<br/><br/>" +
                "<b><font color=\"#D97757\">2. AndroidX &amp; Material Components</font></b><br/>" +
                "Copyright (C) 2018-2026 The Android Open Source Project<br/>" +
                "Licensed under the Apache License, Version 2.0.<br/><br/>" +
                "<b><font color=\"#D97757\">3. Google Play Services &amp; Firebase SDKs</font></b><br/>" +
                "Copyright 2026 Google LLC<br/>" +
                "Used in accordance with Google Play Services Terms of Service and Apache License 2.0.<br/><br/>" +
                "<b><font color=\"#D97757\">4. Chess Piece Vector Themes</font></b><br/>" +
                "• <b>Classic Theme:</b> Standard chess piece vector representations in the public domain.<br/>" +
                "• <b>Wood &amp; Obsidian Themes:</b> Custom crafted vector artwork based on open-source vector sets licensed under CC BY-SA 3.0.<br/><br/>" +
                "<b><font color=\"#D97757\">5. Game Mechanics &amp; AI Engine</font></b><br/>" +
                "Standard chess rules governed by the International Chess Federation (FIDE) are in the public domain. Minimax game tree search with Alpha-Beta Pruning, evaluation tables, and piece-square tables are cleanroom implementations developed for Off Chass.<br/><br/>" +
                "<b><font color=\"#D97757\">6. Copyright &amp; Trademark Notice</font></b><br/>" +
                "© 2026 Ruplebs. All rights reserved. Off Chass and its associated logo, visual identity, and cleanroom engine are proprietary intellectual property of Ruplebs.";

        showLegalDialog("OPEN SOURCE & LEGAL", "Version 2.1.0 • October 2026", licensesHtml);
    }

    private void showBoardSelectionDialog() {
        if (isFinishing() || isDestroyed()) return;
        if (isAnyDialogShowing()) return;
        long now = SystemClock.elapsedRealtime();
        if (now - lastDialogLaunchTime < DIALOG_DEBOUNCE_MS) return;

        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_select_board);

        TextView btnClose = dialog.findViewById(R.id.btnCloseBoardDialog);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        int[] cardIds = {
                R.id.cardBoardTheme0, R.id.cardBoardTheme1, R.id.cardBoardTheme2, R.id.cardBoardTheme3,
                R.id.cardBoardTheme4, R.id.cardBoardTheme5, R.id.cardBoardTheme6, R.id.cardBoardTheme7,
                R.id.cardBoardTheme8, R.id.cardBoardTheme9, R.id.cardBoardTheme10, R.id.cardBoardTheme11
        };
        int[] miniIds = {
                R.id.miniBoard0, R.id.miniBoard1, R.id.miniBoard2, R.id.miniBoard3,
                R.id.miniBoard4, R.id.miniBoard5, R.id.miniBoard6, R.id.miniBoard7,
                R.id.miniBoard8, R.id.miniBoard9, R.id.miniBoard10, R.id.miniBoard11
        };
        int[] checkIds = {
                R.id.ivCheckBoard0, R.id.ivCheckBoard1, R.id.ivCheckBoard2, R.id.ivCheckBoard3,
                R.id.ivCheckBoard4, R.id.ivCheckBoard5, R.id.ivCheckBoard6, R.id.ivCheckBoard7,
                R.id.ivCheckBoard8, R.id.ivCheckBoard9, R.id.ivCheckBoard10, R.id.ivCheckBoard11
        };
        int[] nameIds = {
                R.id.tvBoardName0, R.id.tvBoardName1, R.id.tvBoardName2, R.id.tvBoardName3,
                R.id.tvBoardName4, R.id.tvBoardName5, R.id.tvBoardName6, R.id.tvBoardName7,
                R.id.tvBoardName8, R.id.tvBoardName9, R.id.tvBoardName10, R.id.tvBoardName11
        };

        int activeColor = ContextCompat.getColor(this, R.color.gold_accent);
        int inactiveColor = ContextCompat.getColor(this, R.color.text_secondary);

        final boolean[] isSelectionHandled = new boolean[] { false };

        for (int i = 0; i < 12; i++) {
            final int index = i;
            MiniBoardPatternView mini = dialog.findViewById(miniIds[i]);
            if (mini != null) {
                mini.setThemeIndex(i);
                mini.setThemeSelected(i == currentBoardThemeIndex);
            }

            ImageView ivCheck = dialog.findViewById(checkIds[i]);
            if (ivCheck != null) {
                ivCheck.setVisibility(i == currentBoardThemeIndex ? View.VISIBLE : View.GONE);
            }

            TextView tvName = dialog.findViewById(nameIds[i]);
            if (tvName != null) {
                tvName.setTextColor(i == currentBoardThemeIndex ? activeColor : inactiveColor);
            }

            LinearLayout card = dialog.findViewById(cardIds[i]);
            if (card != null) {
                card.setBackgroundResource(i == currentBoardThemeIndex ? R.drawable.bg_nav_pill : R.drawable.bg_card_rounded);
                card.setOnClickListener(v -> {
                    if (isSelectionHandled[0]) return;
                    isSelectionHandled[0] = true;
                    card.setEnabled(false);
                    selectBoardTheme(index);
                    dialog.dismiss();
                });
            }
        }

        showCustomDialog(dialog);
    }

    private void showPieceSelectionDialog() {
        if (isFinishing() || isDestroyed()) return;
        if (isAnyDialogShowing()) return;
        long now = SystemClock.elapsedRealtime();
        if (now - lastDialogLaunchTime < DIALOG_DEBOUNCE_MS) return;

        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_select_pieces);

        TextView btnClose = dialog.findViewById(R.id.btnClosePiecesDialog);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        int[] cardIds = {
                R.id.cardPieceTheme0, R.id.cardPieceTheme1, R.id.cardPieceTheme2,
                R.id.cardPieceTheme3, R.id.cardPieceTheme4, R.id.cardPieceTheme5,
                R.id.cardPieceTheme6, R.id.cardPieceTheme7, R.id.cardPieceTheme8,
                R.id.cardPieceTheme9, R.id.cardPieceTheme10, R.id.cardPieceTheme11
        };
        int[] checkIds = {
                R.id.ivCheckPiece0, R.id.ivCheckPiece1, R.id.ivCheckPiece2,
                R.id.ivCheckPiece3, R.id.ivCheckPiece4, R.id.ivCheckPiece5,
                R.id.ivCheckPiece6, R.id.ivCheckPiece7, R.id.ivCheckPiece8,
                R.id.ivCheckPiece9, R.id.ivCheckPiece10, R.id.ivCheckPiece11
        };
        int[] nameIds = {
                R.id.tvPieceName0, R.id.tvPieceName1, R.id.tvPieceName2,
                R.id.tvPieceName3, R.id.tvPieceName4, R.id.tvPieceName5,
                R.id.tvPieceName6, R.id.tvPieceName7, R.id.tvPieceName8,
                R.id.tvPieceName9, R.id.tvPieceName10, R.id.tvPieceName11
        };
        int[] whiteIds = {
                R.id.ivPiece0White, R.id.ivPiece1White, R.id.ivPiece2White,
                R.id.ivPiece3White, R.id.ivPiece4White, R.id.ivPiece5White,
                R.id.ivPiece6White, R.id.ivPiece7White, R.id.ivPiece8White,
                R.id.ivPiece9White, R.id.ivPiece10White, R.id.ivPiece11White
        };
        int[] blackIds = {
                R.id.ivPiece0Black, R.id.ivPiece1Black, R.id.ivPiece2Black,
                R.id.ivPiece3Black, R.id.ivPiece4Black, R.id.ivPiece5Black,
                R.id.ivPiece6Black, R.id.ivPiece7Black, R.id.ivPiece8Black,
                R.id.ivPiece9Black, R.id.ivPiece10Black, R.id.ivPiece11Black
        };

        int activeColor = ContextCompat.getColor(this, R.color.gold_accent);
        int inactiveColor = ContextCompat.getColor(this, R.color.text_secondary);

        final boolean[] isSelectionHandled = new boolean[] { false };

        for (int i = 0; i < PieceThemeManager.THEME_COUNT; i++) {
            final int index = i;

            ImageView ivWhite = dialog.findViewById(whiteIds[i]);
            if (ivWhite != null) {
                Drawable dWhite = PieceThemeManager.getDrawable(this, 'N', i);
                if (dWhite != null) ivWhite.setImageDrawable(dWhite);
            }

            ImageView ivBlack = dialog.findViewById(blackIds[i]);
            if (ivBlack != null) {
                Drawable dBlack = PieceThemeManager.getDrawable(this, 'q', i);
                if (dBlack != null) ivBlack.setImageDrawable(dBlack);
            }

            ImageView ivCheck = dialog.findViewById(checkIds[i]);
            if (ivCheck != null) {
                ivCheck.setVisibility(i == currentPieceThemeIndex ? View.VISIBLE : View.GONE);
            }

            TextView tvName = dialog.findViewById(nameIds[i]);
            if (tvName != null) {
                tvName.setTextColor(i == currentPieceThemeIndex ? activeColor : inactiveColor);
            }

            LinearLayout card = dialog.findViewById(cardIds[i]);
            if (card != null) {
                card.setBackgroundResource(i == currentPieceThemeIndex ? R.drawable.bg_nav_pill : R.drawable.bg_card_rounded);
                card.setOnClickListener(v -> {
                    if (isSelectionHandled[0]) return;
                    isSelectionHandled[0] = true;
                    card.setEnabled(false);
                    selectPieceTheme(index);
                    dialog.dismiss();
                });
            }
        }

        showCustomDialog(dialog);
    }

    private void refreshStatsUi() {
        PlayerProfile profile = AuthManager.getInstance().getCurrentProfile();
        FirebaseUser user = AuthManager.getInstance().getCurrentUser();
        int wins = 0;
        int losses = 0;
        int draws = 0;

        if (profile != null) {
            wins = profile.getTotalWins();
            losses = profile.getTotalLosses();
            draws = profile.getTotalDraws();
        } else if (user != null) {
            SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
            wins = prefs.getInt(KEY_STAT_WINS + "_" + user.getUid(), prefs.getInt(KEY_STAT_WINS, 0));
            losses = prefs.getInt(KEY_STAT_LOSSES + "_" + user.getUid(), prefs.getInt(KEY_STAT_LOSSES, 0));
            draws = prefs.getInt(KEY_STAT_DRAWS + "_" + user.getUid(), prefs.getInt(KEY_STAT_DRAWS, 0));
        } else {
            SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
            wins = prefs.getInt(KEY_STAT_WINS, 0);
            losses = prefs.getInt(KEY_STAT_LOSSES, 0);
            draws = prefs.getInt(KEY_STAT_DRAWS, 0);
        }

        int played = wins + losses + draws;
        tvStatPlayed.setText(String.valueOf(played));
        tvStatWins.setText(String.valueOf(wins));
        tvStatLosses.setText(String.valueOf(losses));
        tvStatDraws.setText(String.valueOf(draws));
    }

    public void startNewGame(int mode, ChessGame.Side side, int elo, boolean notifyBanner) {
        this.gameMode = mode;
        this.humanSide = side;
        this.engineElo = elo;
        this.isMatchOutcomeRecorded = false;
        this.isScoreSyncedForMatch = false;

        savePrefInt(KEY_MODE, mode);
        savePrefInt(KEY_ELO, elo);

        game.reset();
        chessBoardView.setGame(game);

        if (gameMode == MODE_PC_VS_PLAYER) {
            chessBoardView.setFlipped(humanSide == ChessGame.Side.BLACK);
        } else {
            chessBoardView.setFlipped(false);
        }
        chessBoardView.setTwoPlayerMode(gameMode == MODE_TWO_PLAYER);

        updateUi();

        if (notifyBanner) {
            if (gameMode == MODE_PC_VS_PLAYER) {
                if (humanSide == ChessGame.Side.WHITE) {
                    showBanner(R.drawable.ic_circle_status, R.color.green_accent,
                            "Game Started — You play White. Select a piece to move", R.drawable.bg_banner_normal);
                } else {
                    showBanner(R.drawable.ic_computer, R.color.gold_accent,
                            "Game Started — Computer (White) is calculating opening move...", R.drawable.bg_banner_thinking);
                    triggerAiMove();
                }
            } else {
                showBanner(R.drawable.ic_circle_status, R.color.green_accent,
                        "Two-Player Match — White to move", R.drawable.bg_banner_normal);
            }
        }
    }

    private void updateUi() {
        boolean isAiMode = (gameMode == MODE_PC_VS_PLAYER);
        chessBoardView.setTwoPlayerMode(gameMode == MODE_TWO_PLAYER);
        if (cardTopPlayer != null) {
            cardTopPlayer.setRotation(gameMode == MODE_TWO_PLAYER ? 180f : 0f);
        }

        // Player Labels and Avatars
        if (gameMode == MODE_PUZZLE && currentPuzzle != null) {
            tvTopName.setText("Opponent (" + PUZZLE_BOT_ELO + " Elo • " + currentPuzzle.theme + ")");
            ivTopAvatar.setImageResource(R.drawable.ic_computer);
            boolean isWhite = (currentPuzzle.toMove == ChessGame.Side.WHITE);
            tvBottomName.setText("You (" + (isWhite ? "White" : "Black") + ")");
            ivBottomAvatar.setImageResource(R.drawable.ic_person);
        } else if (isAiMode) {
            tvTopName.setText("Computer (" + engineElo + " Elo)");
            ivTopAvatar.setImageResource(R.drawable.ic_computer);
            tvBottomName.setText(humanSide == ChessGame.Side.WHITE ? "You (White)" : "You (Black)");
            ivBottomAvatar.setImageResource(R.drawable.ic_person);
        } else {
            tvTopName.setText("Player 2 (Black)");
            ivTopAvatar.setImageResource(R.drawable.ic_person);
            tvBottomName.setText("Player 1 (White)");
            ivBottomAvatar.setImageResource(R.drawable.ic_person);
        }

        if (tvTopName != null) tvTopName.setSelected(true);
        if (tvBottomName != null) tvBottomName.setSelected(true);

        // Captured Pieces Rendering (External 2-row layout with exact piece icons)
        List<Character> p1Captured;
        List<Character> p2Captured;

        ChessGame.Side p1Side = (gameMode == MODE_PC_VS_PLAYER) ? humanSide : ChessGame.Side.WHITE;
        if (p1Side == ChessGame.Side.WHITE) {
            p1Captured = game.getCapturedBlackPieces();
            p2Captured = game.getCapturedWhitePieces();
        } else {
            p1Captured = game.getCapturedWhitePieces();
            p2Captured = game.getCapturedBlackPieces();
        }

        renderCapturedPieces(p1Captured, layoutBottomCapturedRow1, layoutBottomCapturedRow2);
        renderCapturedPieces(p2Captured, layoutTopCapturedRow1, layoutTopCapturedRow2);

        // Material Advantage Diff
        int diff = game.getMaterialScoreDiff();
        if (diff > 0) {
            tvBottomDiff.setText(humanSide == ChessGame.Side.WHITE ? "+" + diff : "");
            tvTopDiff.setText(humanSide == ChessGame.Side.BLACK ? "+" + diff : "");
        } else if (diff < 0) {
            tvBottomDiff.setText(humanSide == ChessGame.Side.BLACK ? "+" + (-diff) : "");
            tvTopDiff.setText(humanSide == ChessGame.Side.WHITE ? "+" + (-diff) : "");
        } else {
            tvTopDiff.setText("");
            tvBottomDiff.setText("");
        }

        // Turn indicator & Active card glow
        if (game.isGameOver()) {
            if (cardTopPlayer != null) cardTopPlayer.setBackgroundResource(R.drawable.bg_player_card_inactive);
            if (cardBottomPlayer != null) cardBottomPlayer.setBackgroundResource(R.drawable.bg_player_card_inactive);
            tvTurnIndicator.setVisibility(View.VISIBLE);
            tvTurnIndicator.setText(game.describePosition());
            tvTurnIndicator.setTextColor(ContextCompat.getColor(this, R.color.gold_accent));
            chessBoardView.setInputEnabled(false);
            tvTopStatus.setVisibility(View.GONE);
        } else {
            boolean isWhiteTurn = (game.sideToMove() == ChessGame.Side.WHITE);
            boolean isTopTurn;
            if (gameMode == MODE_PUZZLE && currentPuzzle != null) {
                isTopTurn = (game.sideToMove() != currentPuzzle.toMove);
            } else if (isAiMode) {
                isTopTurn = (game.sideToMove() != humanSide);
            } else {
                isTopTurn = !isWhiteTurn; // Black is player 2 (top)
            }

            if (isTopTurn) {
                if (cardTopPlayer != null) cardTopPlayer.setBackgroundResource(R.drawable.bg_player_card_active);
                if (cardBottomPlayer != null) cardBottomPlayer.setBackgroundResource(R.drawable.bg_player_card_inactive);
                tvTopStatus.setVisibility(View.VISIBLE);
                if (gameMode == MODE_PUZZLE) {
                    tvTopStatus.setText("Responding (" + PUZZLE_BOT_ELO + " Elo)...");
                    tvTopStatus.setTextColor(ContextCompat.getColor(this, R.color.gold_accent));
                } else if (isAiMode) {
                    tvTopStatus.setText("Thinking...");
                    tvTopStatus.setTextColor(ContextCompat.getColor(this, R.color.gold_accent));
                } else {
                    String statusText = game.isCheck() ? "Check!" : "To move";
                    tvTopStatus.setText(statusText);
                    tvTopStatus.setTextColor(ContextCompat.getColor(this, game.isCheck() ? R.color.red_accent : R.color.green_accent));
                }
                tvTurnIndicator.setVisibility(View.GONE);
            } else {
                if (cardBottomPlayer != null) cardBottomPlayer.setBackgroundResource(R.drawable.bg_player_card_active);
                if (cardTopPlayer != null) cardTopPlayer.setBackgroundResource(R.drawable.bg_player_card_inactive);
                tvTurnIndicator.setVisibility(View.VISIBLE);
                String statusText = game.isCheck() ? "Check!" : (isAiMode || gameMode == MODE_PUZZLE ? "Your turn" : "To move");
                tvTurnIndicator.setText(statusText);
                tvTurnIndicator.setTextColor(ContextCompat.getColor(this, game.isCheck() ? R.color.red_accent : R.color.green_accent));
                tvTopStatus.setVisibility(View.GONE);
            }

            boolean isHumanTurn;
            if (gameMode == MODE_PUZZLE && currentPuzzle != null) {
                isHumanTurn = !isPuzzleFailed && !isPuzzleSolved && (game.sideToMove() == currentPuzzle.toMove);
            } else {
                isHumanTurn = !isAiMode || (game.sideToMove() == humanSide);
            }
            chessBoardView.setInputEnabled(isHumanTurn);
        }

        // Move History List / Puzzle Status & Header Title
        if (gameMode == MODE_PUZZLE && currentPuzzle != null) {
            String moveCountStr = getPuzzleMoveCounterString();

            if (currentScreen == SCREEN_GAME && tvAppTitle != null) {
                tvAppTitle.setText("Puzzle #" + currentPuzzle.id + " • " + moveCountStr);
            }

            StringBuilder historySb = new StringBuilder();
            List<ChessGame.MoveRecord> history = game.getHistory();
            if (history.isEmpty()) {
                historySb.append("Move ").append(moveCountStr).append(" • ").append(currentPuzzle.theme);
            } else {
                historySb.append("Move ").append(moveCountStr).append(" • ");
                for (int i = 0; i < history.size(); i++) {
                    if (i % 2 == 0) {
                        historySb.append((i / 2 + 1)).append(". ");
                    }
                    historySb.append(history.get(i).san).append("  ");
                }
            }
            tvMoveHistory.setText(historySb.toString().trim());
        } else {
            if (currentScreen == SCREEN_GAME && tvAppTitle != null) {
                tvAppTitle.setText(gameMode == MODE_PC_VS_PLAYER ? "vs Computer" : "2-Player Match");
            }
            StringBuilder historySb = new StringBuilder();
            List<ChessGame.MoveRecord> history = game.getHistory();
            if (history.isEmpty()) {
                historySb.append("No moves played yet");
            } else {
                for (int i = 0; i < history.size(); i++) {
                    if (i % 2 == 0) {
                        historySb.append((i / 2 + 1)).append(". ");
                    }
                    historySb.append(history.get(i).san).append("  ");
                }
            }
            tvMoveHistory.setText(historySb.toString().trim());
        }
        if (hsvMoveHistory != null) {
            hsvMoveHistory.post(() -> hsvMoveHistory.fullScroll(View.FOCUS_RIGHT));
        }

        updateAutomaticPieceOrientation();
        chessBoardView.invalidate();
    }

    private void updateAutomaticPieceOrientation() {
        boolean enabled = autoRotateBoard && gameMode == MODE_TWO_PLAYER && game != null;
        boolean animate = enabled && currentScreen == SCREEN_GAME && !game.isGameOver();
        boolean blackToMove = game != null && game.sideToMove() == ChessGame.Side.BLACK;
        chessBoardView.setAutomaticPieceOrientation(enabled, blackToMove, animate);
    }

    private void showBanner(int iconRes, int tintRes, String text, int backgroundRes) {
        if (bannerMoveAlert == null || ivBannerIcon == null || tvBannerText == null) return;
        ivBannerIcon.setImageResource(iconRes);
        ivBannerIcon.setColorFilter(ContextCompat.getColor(this, tintRes));
        tvBannerText.setText(text);
        bannerMoveAlert.setBackgroundResource(backgroundRes);
    }

    private void updateBannerForMove(ChessGame.MoveEvent event, boolean isPlayer) {
        List<ChessGame.MoveRecord> history = game.getHistory();
        if (history.isEmpty()) {
            showBanner(R.drawable.ic_circle_status, R.color.green_accent,
                    "Your turn — Select a piece to move", R.drawable.bg_banner_normal);
            return;
        }

        ChessGame.MoveRecord last = history.get(history.size() - 1);
        String explanation = MoveDescriber.describe(game, last.from, last.to, last.promotion, last.san, isPlayer);

        if (event == ChessGame.MoveEvent.CHECKMATE || game.isGameOver()) {
            boolean isWin = (game.getOutcome() == ChessGame.Outcome.WHITE_WINS && humanSide == ChessGame.Side.WHITE)
                    || (game.getOutcome() == ChessGame.Outcome.BLACK_WINS && humanSide == ChessGame.Side.BLACK);
            if (gameMode == MODE_TWO_PLAYER) {
                showBanner(R.drawable.ic_trophy, R.color.gold_accent,
                        "Checkmate: " + game.describePosition(), R.drawable.bg_banner_check);
            } else {
                showBanner(isWin ? R.drawable.ic_trophy : R.drawable.ic_alert,
                        isWin ? R.color.gold_accent : R.color.red_accent,
                        explanation, isWin ? R.drawable.bg_banner_victory : R.drawable.bg_banner_check);
            }
        } else if (event == ChessGame.MoveEvent.CHECK || game.isCheck()) {
            showBanner(R.drawable.ic_alert, R.color.red_accent,
                    "Check: " + explanation, R.drawable.bg_banner_check);
        } else {
            showBanner(R.drawable.ic_chess, R.color.gold_accent,
                    explanation, R.drawable.bg_banner_normal);
        }
    }

    /**
     * कस्टम मिलीसेकंड अवधि के लिए सुरक्षित वाइब्रेशन (HapticManager के माध्यम से निष्पादित)।
     */
    private void vibrate(long ms) {
        if (hapticManager != null) {
            hapticManager.vibrateCustom(ms);
        }
    }

    public static int getPieceDrawableRes(char piece) {
        return PieceThemeManager.getDrawableRes(piece, PieceThemeManager.THEME_NEO);
    }

    public static int getPieceDrawableRes(char piece, int themeIndex) {
        return PieceThemeManager.getDrawableRes(piece, themeIndex);
    }

    public int getPieceDrawableResForCurrentTheme(char piece) {
        return PieceThemeManager.getDrawableRes(piece, currentPieceThemeIndex);
    }

    private void renderCapturedPieces(List<Character> pieces, LinearLayout row1, LinearLayout row2) {
        if (row1 == null || row2 == null) return;
        row1.removeAllViews();
        row2.removeAllViews();
        if (pieces == null || pieces.isEmpty()) {
            return;
        }

        int iconSize = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 18, getResources().getDisplayMetrics());
        int iconMargin = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 2, getResources().getDisplayMetrics());

        int count = pieces.size();
        for (int i = 0; i < count; i++) {
            char piece = pieces.get(i);
            Drawable d = PieceThemeManager.getDrawable(this, piece, currentPieceThemeIndex);
            if (d == null) continue;

            ImageView iv = new ImageView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(iconSize, iconSize);
            lp.setMarginEnd(iconMargin);
            iv.setLayoutParams(lp);
            iv.setImageDrawable(d);
            iv.setContentDescription("Captured piece");
            if (gameMode == MODE_TWO_PLAYER && row1 == layoutTopCapturedRow1) {
                iv.setRotation(180f);
            }

            if (i < 8) {
                row1.addView(iv);
            } else if (i < 16) {
                row2.addView(iv);
            } else {
                row2.addView(iv);
            }
        }
    }

    @Override
    public void onMoveCompleted(ChessGame.MoveEvent event) {
        soundManager.play(event);
        if (hapticManager != null) {
            hapticManager.play(event);
        }

        updateUi();

        if (gameMode == MODE_PUZZLE && currentPuzzle != null) {
            List<ChessGame.MoveRecord> history = game.getHistory();
            if (!history.isEmpty()) {
                ChessGame.MoveRecord last = history.get(history.size() - 1);
                handlePuzzleUserMove(last.uci, event);
            }
            return;
        }

        updateBannerForMove(event, true);

        if (game.isGameOver()) {
            recordGameOutcome();
            mainHandler.postDelayed(this::showGameOverDialog, 600);
            return;
        }

        // If next turn is AI, start AI thinking
        if (gameMode == MODE_PC_VS_PLAYER && game.sideToMove() != humanSide) {
            triggerAiMove();
        }
    }

    @Override
    public void onPromotionRequested(int from, int to) {
        if (gameMode == MODE_PUZZLE && currentPuzzle != null && currentPuzzleStep < currentPuzzle.solution.size()) {
            String expected = currentPuzzle.solution.get(currentPuzzleStep);
            char promo = (expected != null && expected.length() >= 5) ? Character.toUpperCase(expected.charAt(4)) : 'Q';
            chessBoardView.executePromotionMove(from, to, promo);
            return;
        }
        if (alwaysPromoteToQueen || chessBoardView.isAlwaysPromoteToQueen()) {
            chessBoardView.executePromotionMove(from, to, 'Q');
        } else {
            showPromotionDialog(from, to);
        }
    }

    private void triggerAiMove() {
        chessBoardView.setInputEnabled(false);
        tvTopStatus.setVisibility(View.VISIBLE);
        tvTopStatus.setText("Thinking...");
        showBanner(R.drawable.ic_computer, R.color.gold_accent,
                "Computer is thinking (" + engineElo + " Elo)...", R.drawable.bg_banner_thinking);

        aiExecutor.execute(() -> {
            long startTime = System.currentTimeMillis();
            String bestUci = ChessEngine.computeBestMove(game, engineElo);
            long elapsed = System.currentTimeMillis() - startTime;

            // एआई सोचने का समय: हर बढ़ते हुए Elo स्तर पर तीक्ष्ण, स्वाभाविक और तेज़ प्रतिक्रिया
            long targetDelay;
            if (engineElo <= 500) {
                targetDelay = 380; // शुरुआती स्तर पर स्वाभाविक ठहराव
            } else if (engineElo <= 1300) {
                targetDelay = 300; // क्लब एवं मध्यम स्तर पर त्वरित प्रतिक्रिया
            } else {
                targetDelay = 220; // उच्च स्तर पर तेज़, तीक्ष्ण और आक्रामक खेल
            }
            if (elapsed < targetDelay) {
                try {
                    Thread.sleep(targetDelay - elapsed);
                } catch (InterruptedException ignored) {}
            }

            mainHandler.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (bestUci != null && bestUci.length() >= 4) {
                    int from = ChessGame.parse(bestUci.substring(0, 2));
                    int to = ChessGame.parse(bestUci.substring(2, 4));

                    chessBoardView.animateAiMove(from, to, () -> {
                        ChessGame.MoveEvent event = game.tryUciMove(bestUci);
                        if (event != null) {
                            soundManager.play(event);
                            if (hapticManager != null) {
                                hapticManager.play(event);
                            }
                        }
                        updateUi();
                        updateBannerForMove(event, false);

                        if (game.isGameOver()) {
                            recordGameOutcome();
                            mainHandler.postDelayed(this::showGameOverDialog, 600);
                        }
                    });
                } else {
                    updateUi();
                }
            });
        });
    }

    private void handleUndo() {
        if (gameMode == MODE_TWO_PLAYER) {
            if (game.undo()) {
                updateUi();
                showBanner(R.drawable.ic_undo, R.color.gold_accent, "Move undone. Turn reverted.", R.drawable.bg_banner_normal);
                soundManager.play(ChessGame.MoveEvent.NORMAL);
            }
        } else {
            if (game.sideToMove() == humanSide) {
                if (game.undo()) {
                    game.undo();
                    updateUi();
                    showBanner(R.drawable.ic_undo, R.color.gold_accent, "Moves undone. Your turn to play.", R.drawable.bg_banner_normal);
                    soundManager.play(ChessGame.MoveEvent.NORMAL);
                }
            } else {
                if (game.undo()) {
                    updateUi();
                    showBanner(R.drawable.ic_undo, R.color.gold_accent, "Move undone.", R.drawable.bg_banner_normal);
                    soundManager.play(ChessGame.MoveEvent.NORMAL);
                }
            }
        }
    }

    private void recordGameOutcome() {
        if (isMatchOutcomeRecorded) {
            return;
        }
        isMatchOutcomeRecorded = true;
        SavedGameManager.clearSavedGame(this);

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        int played = prefs.getInt(KEY_STAT_PLAYED, 0) + 1;
        int wins = prefs.getInt(KEY_STAT_WINS, 0);
        int losses = prefs.getInt(KEY_STAT_LOSSES, 0);
        int draws = prefs.getInt(KEY_STAT_DRAWS, 0);

        ChessGame.Outcome outcome = game.getOutcome();
        boolean isWhiteWin = (outcome == ChessGame.Outcome.WHITE_WINS);
        boolean isBlackWin = (outcome == ChessGame.Outcome.BLACK_WINS);

        if (gameMode == MODE_PC_VS_PLAYER) {
            boolean isHumanWin = (isWhiteWin && humanSide == ChessGame.Side.WHITE) ||
                    (isBlackWin && humanSide == ChessGame.Side.BLACK);
            boolean isDraw = (outcome != ChessGame.Outcome.WHITE_WINS && outcome != ChessGame.Outcome.BLACK_WINS);
            if (isHumanWin) wins++;
            else if (isWhiteWin || isBlackWin) losses++;
            else draws++;

            // Calculate and sync Elo rating change immediately upon match conclusion
            if (!isScoreSyncedForMatch) {
                isScoreSyncedForMatch = true;
                PlayerProfile profile = AuthManager.getInstance().getCurrentProfile();
                lastMatchPreviousRating = (profile != null) ? profile.getCurrentSeasonScore() : 250L;
                lastMatchDelta = LeaderboardRepository.calculateEloDelta(lastMatchPreviousRating, engineElo, isHumanWin, isDraw);
                lastMatchNewRating = Math.max(LeaderboardRepository.MIN_ELO, Math.min(LeaderboardRepository.MAX_ELO, lastMatchPreviousRating + lastMatchDelta));

                LeaderboardRepository.getInstance(this).recordMatchResult(isHumanWin, isDraw, engineElo, new LeaderboardRepository.ScoreSyncCallback() {
                    @Override
                    public void onScoreUpdated(long newScore, int delta) {
                        mainHandler.post(() -> {
                            updateProfileUi(AuthManager.getInstance().getCurrentProfile());
                        });
                    }

                    @Override
                    public void onError(String errorMessage) {
                        mainHandler.post(() -> {
                            updateProfileUi(AuthManager.getInstance().getCurrentProfile());
                        });
                    }
                });
            }
        } else {
            if (isWhiteWin || isBlackWin) wins++;
            else draws++;
        }

        prefs.edit()
                .putInt(KEY_STAT_PLAYED, played)
                .putInt(KEY_STAT_WINS, wins)
                .putInt(KEY_STAT_LOSSES, losses)
                .putInt(KEY_STAT_DRAWS, draws)
                .apply();

        FirebaseUser activeUser = AuthManager.getInstance().getCurrentUser();
        if (activeUser != null) {
            prefs.edit()
                    .putInt(KEY_STAT_PLAYED + "_" + activeUser.getUid(), played)
                    .apply();
        }

        refreshStatsUi();
    }

    private void showNewGameDialog() {
        if (isFinishing() || isDestroyed()) return;
        if (isAnyDialogShowing()) return;
        long now = SystemClock.elapsedRealtime();
        if (now - lastDialogLaunchTime < DIALOG_DEBOUNCE_MS) return;

        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_new_game);

        TextView btnClose = dialog.findViewById(R.id.btnCloseNewGame);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        RadioGroup rgMode = dialog.findViewById(R.id.rgMode);
        RadioButton rbPcVsPlayer = dialog.findViewById(R.id.rbPcVsPlayer);
        RadioButton rbTwoPlayer = dialog.findViewById(R.id.rbTwoPlayer);

        LinearLayout layoutSideSelect = dialog.findViewById(R.id.layoutSideSelect);
        RadioButton rbSideWhite = dialog.findViewById(R.id.rbSideWhite);
        RadioButton rbSideBlack = dialog.findViewById(R.id.rbSideBlack);

        LinearLayout layoutEloSelect = dialog.findViewById(R.id.layoutEloSelect);
        TextView tvDialogEloValue = dialog.findViewById(R.id.tvDialogEloValue);
        SeekBar sliderDialogElo = dialog.findViewById(R.id.sliderDialogElo);

        MaterialButton btnCancel = dialog.findViewById(R.id.btnCancelNewGame);
        MaterialButton btnConfirm = dialog.findViewById(R.id.btnConfirmNewGame);

        if (gameMode == MODE_PC_VS_PLAYER) {
            rbPcVsPlayer.setChecked(true);
            layoutSideSelect.setVisibility(View.VISIBLE);
            layoutEloSelect.setVisibility(View.VISIBLE);
        } else {
            rbTwoPlayer.setChecked(true);
            layoutSideSelect.setVisibility(View.GONE);
            layoutEloSelect.setVisibility(View.GONE);
        }

        if (humanSide == ChessGame.Side.WHITE) rbSideWhite.setChecked(true);
        else rbSideBlack.setChecked(true);

        sliderDialogElo.setMax(ELO_STEPS_COUNT);
        sliderDialogElo.setProgress(eloToProgress(engineElo));
        tvDialogEloValue.setText(engineElo + " Elo — " + ChessEngine.getSkillTierName(engineElo));

        rgMode.setOnCheckedChangeListener((group, checkedId) -> {
            boolean isPc = (checkedId == R.id.rbPcVsPlayer);
            layoutSideSelect.setVisibility(isPc ? View.VISIBLE : View.GONE);
            layoutEloSelect.setVisibility(isPc ? View.VISIBLE : View.GONE);
        });

        sliderDialogElo.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int elo = progressToElo(progress);
                tvDialogEloValue.setText(elo + " Elo — " + ChessEngine.getSkillTierName(elo));
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnConfirm.setOnClickListener(v -> {
            int selectedMode = rbPcVsPlayer.isChecked() ? MODE_PC_VS_PLAYER : MODE_TWO_PLAYER;
            ChessGame.Side side = rbSideWhite.isChecked() ? ChessGame.Side.WHITE : ChessGame.Side.BLACK;
            int chosenElo = progressToElo(sliderDialogElo.getProgress());
            dialog.dismiss();
            SavedGameManager.clearSavedGame(this);
            startNewGame(selectedMode, side, chosenElo, true);
            showScreen(SCREEN_GAME);
        });

        showCustomDialog(dialog);
    }

    private void showResignDialog() {
        if (isFinishing() || isDestroyed()) return;
        if (isAnyDialogShowing()) return;
        if (game == null || game.isGameOver()) {
            Toast.makeText(this, "No active match to resign", Toast.LENGTH_SHORT).show();
            return;
        }

        if (gameMode == MODE_PUZZLE) {
            showConfirmExitPuzzleDialog();
            return;
        }

        String title = "Resign Game?";
        String message = (gameMode == MODE_PC_VS_PLAYER)
                ? "Are you sure you want to resign against Computer?"
                : (game.sideToMove() == ChessGame.Side.WHITE ? "Player 1 (White)" : "Player 2 (Black)") + " will resign.";

        androidx.appcompat.app.AlertDialog resignDialog = new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("Resign", (dialog, which) -> {
                    ChessGame.Side resigningSide = (gameMode == MODE_PC_VS_PLAYER)
                            ? humanSide
                            : game.sideToMove();
                    game.resign(resigningSide);
                    updateUi();
                    recordGameOutcome();
                    showGameOverDialog();
                })
                .setNegativeButton("Cancel", null)
                .create();

        showCustomDialog(resignDialog);
    }

    private void showPromotionDialog(int from, int to) {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_promotion);

        MaterialButton btnQueen = dialog.findViewById(R.id.btnPromoQueen);
        MaterialButton btnRook = dialog.findViewById(R.id.btnPromoRook);
        MaterialButton btnBishop = dialog.findViewById(R.id.btnPromoBishop);
        MaterialButton btnKnight = dialog.findViewById(R.id.btnPromoKnight);

        btnQueen.setOnClickListener(v -> {
            chessBoardView.executePromotionMove(from, to, 'Q');
            dialog.dismiss();
        });
        btnRook.setOnClickListener(v -> {
            chessBoardView.executePromotionMove(from, to, 'R');
            dialog.dismiss();
        });
        btnBishop.setOnClickListener(v -> {
            chessBoardView.executePromotionMove(from, to, 'B');
            dialog.dismiss();
        });
        btnKnight.setOnClickListener(v -> {
            chessBoardView.executePromotionMove(from, to, 'N');
            dialog.dismiss();
        });

        dialog.setCancelable(false);
        showCustomDialog(dialog);
    }

    private void showGameOverDialog() {
        if (isFinishing() || isDestroyed()) return;
        if (game == null || !game.isGameOver()) return;
        dismissActiveDialog();

        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_game_over);

        TextView btnClose = dialog.findViewById(R.id.btnCloseGameOver);
        ImageView ivIcon = dialog.findViewById(R.id.ivGameOverIcon);
        TextView tvTitle = dialog.findViewById(R.id.tvGameOverTitle);
        TextView tvDesc = dialog.findViewById(R.id.tvGameOverDesc);
        View layoutRatingCard = dialog.findViewById(R.id.layoutGameOverRatingCard);
        TextView tvRatingOld = dialog.findViewById(R.id.tvGameOverRatingOld);
        TextView tvRatingDelta = dialog.findViewById(R.id.tvGameOverRatingDelta);
        TextView tvRatingNew = dialog.findViewById(R.id.tvGameOverRatingNew);
        TextView tvStats = dialog.findViewById(R.id.tvGameOverStats);
        MaterialButton btnPlayAgain = dialog.findViewById(R.id.btnGameOverPlayAgain);
        MaterialButton btnNewGameDialog = dialog.findViewById(R.id.btnGameOverNewGame);
        MaterialButton btnHome = dialog.findViewById(R.id.btnGameOverHome);
        MaterialButton btnReview = dialog.findViewById(R.id.btnReviewBoard);

        ChessGame.Outcome outcome = game.getOutcome();
        boolean isWhiteWin = (outcome == ChessGame.Outcome.WHITE_WINS);
        boolean isBlackWin = (outcome == ChessGame.Outcome.BLACK_WINS);
        boolean isDraw = (outcome != ChessGame.Outcome.WHITE_WINS && outcome != ChessGame.Outcome.BLACK_WINS);
        boolean isHumanWin = (isWhiteWin && humanSide == ChessGame.Side.WHITE) ||
                (isBlackWin && humanSide == ChessGame.Side.BLACK);

        if (gameMode == MODE_TWO_PLAYER) {
            if (isWhiteWin) {
                ivIcon.setImageResource(R.drawable.ic_trophy);
                ivIcon.setColorFilter(ContextCompat.getColor(this, R.color.gold_accent));
                tvTitle.setText("WHITE WINS");
                tvTitle.setTextColor(ContextCompat.getColor(this, R.color.gold_accent));
                tvDesc.setText(game.isResigned() ? "Player 2 (Black) resigned. Player 1 (White) wins." : "Checkmate. Player 1 (White) wins the match.");
            } else if (isBlackWin) {
                ivIcon.setImageResource(R.drawable.ic_trophy);
                ivIcon.setColorFilter(ContextCompat.getColor(this, R.color.gold_accent));
                tvTitle.setText("BLACK WINS");
                tvTitle.setTextColor(ContextCompat.getColor(this, R.color.gold_accent));
                tvDesc.setText(game.isResigned() ? "Player 1 (White) resigned. Player 2 (Black) wins." : "Checkmate. Player 2 (Black) wins the match.");
            } else {
                ivIcon.setImageResource(R.drawable.ic_flag);
                ivIcon.setColorFilter(ContextCompat.getColor(this, R.color.primary_accent));
                tvTitle.setText("DRAW");
                tvTitle.setTextColor(ContextCompat.getColor(this, R.color.primary_accent));
                tvDesc.setText("Game drawn: " + game.describePosition());
            }
            if (layoutRatingCard != null) layoutRatingCard.setVisibility(View.GONE);
        } else {
            // PC vs Player mode
            if (isHumanWin) {
                ivIcon.setImageResource(R.drawable.ic_trophy);
                ivIcon.setColorFilter(ContextCompat.getColor(this, R.color.gold_accent));
                tvTitle.setText("YOU WON!");
                tvTitle.setTextColor(ContextCompat.getColor(this, R.color.gold_accent));
                tvDesc.setText(game.isResigned() ? "Computer resigned. You won the match!" : "Checkmate! You defeated the Computer (" + engineElo + " Elo).");
            } else if (isWhiteWin || isBlackWin) {
                ivIcon.setImageResource(R.drawable.ic_alert);
                ivIcon.setColorFilter(ContextCompat.getColor(this, R.color.red_accent));
                tvTitle.setText(game.isResigned() ? "RESIGNED" : "YOU LOST");
                tvTitle.setTextColor(ContextCompat.getColor(this, R.color.red_accent));
                tvDesc.setText(game.isResigned() ? "You resigned the match against Computer." : "Checkmate. The Computer (" + engineElo + " Elo) won the match.");
            } else {
                ivIcon.setImageResource(R.drawable.ic_flag);
                ivIcon.setColorFilter(ContextCompat.getColor(this, R.color.primary_accent));
                tvTitle.setText("DRAW");
                tvTitle.setTextColor(ContextCompat.getColor(this, R.color.primary_accent));
                tvDesc.setText("Game drawn: " + game.describePosition());
            }

            // Ensure rating sync is executed if not already triggered in recordGameOutcome
            if (!isScoreSyncedForMatch) {
                isScoreSyncedForMatch = true;
                PlayerProfile profile = AuthManager.getInstance().getCurrentProfile();
                lastMatchPreviousRating = (profile != null) ? profile.getCurrentSeasonScore() : 250L;
                lastMatchDelta = LeaderboardRepository.calculateEloDelta(lastMatchPreviousRating, engineElo, isHumanWin, isDraw);
                lastMatchNewRating = Math.max(LeaderboardRepository.MIN_ELO, Math.min(LeaderboardRepository.MAX_ELO, lastMatchPreviousRating + lastMatchDelta));

                LeaderboardRepository.getInstance(this).recordMatchResult(isHumanWin, isDraw, engineElo, new LeaderboardRepository.ScoreSyncCallback() {
                    @Override
                    public void onScoreUpdated(long newScore, int delta) {
                        mainHandler.post(() -> {
                            updateProfileUi(AuthManager.getInstance().getCurrentProfile());
                        });
                    }

                    @Override
                    public void onError(String errorMessage) {
                        mainHandler.post(() -> {
                            updateProfileUi(AuthManager.getInstance().getCurrentProfile());
                        });
                    }
                });
            }

            if (layoutRatingCard != null) {
                layoutRatingCard.setVisibility(View.VISIBLE);
                if (tvRatingOld != null) tvRatingOld.setText(lastMatchPreviousRating + " PTS");
                if (tvRatingDelta != null) {
                    String sign = (lastMatchDelta > 0) ? "+" : "";
                    tvRatingDelta.setText(sign + lastMatchDelta + " PTS");
                    if (lastMatchDelta > 0) {
                        tvRatingDelta.setTextColor(ContextCompat.getColor(this, R.color.green_accent));
                    } else if (lastMatchDelta < 0) {
                        tvRatingDelta.setTextColor(ContextCompat.getColor(this, R.color.red_accent));
                    } else {
                        tvRatingDelta.setTextColor(ContextCompat.getColor(this, R.color.gold_accent));
                    }
                }
                if (tvRatingNew != null) tvRatingNew.setText(lastMatchNewRating + " PTS");
            }
        }

        int plies = game.getHistory().size();
        int fullMoves = (plies + 1) / 2;
        tvStats.setText("Game concluded in " + fullMoves + " moves (" + plies + " plies)");

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }
        if (btnReview != null) {
            btnReview.setOnClickListener(v -> dialog.dismiss());
        }
        if (btnPlayAgain != null) {
            btnPlayAgain.setOnClickListener(v -> {
                dialog.dismiss();
                startNewGame(gameMode, humanSide, engineElo, true);
                showScreen(SCREEN_GAME);
            });
        }
        if (btnNewGameDialog != null) {
            btnNewGameDialog.setOnClickListener(v -> {
                dialog.dismiss();
                if (gameMode == MODE_PC_VS_PLAYER) {
                    showAiSetupDialog();
                } else {
                    showNewGameDialog();
                }
            });
        }
        if (btnHome != null) {
            btnHome.setOnClickListener(v -> {
                dialog.dismiss();
                showScreen(SCREEN_HOME);
            });
        }

        showCustomDialog(dialog);
    }

    @Override
    public void onBackPressed() {
        if (isAnyDialogShowing()) {
            dismissActiveDialog();
            return;
        }
        if (currentScreen == SCREEN_GAME && gameMode == MODE_PUZZLE) {
            if (!isPuzzleSolved && !isPuzzleFailed) {
                showConfirmExitPuzzleDialog();
            } else {
                showScreen(SCREEN_PUZZLES_LIST);
            }
        } else if (currentScreen == SCREEN_PUZZLES_LIST) {
            showScreen(SCREEN_HOME);
        } else if (currentScreen == SCREEN_GAME && game != null && !game.isGameOver()) {
            showConfirmExitGameDialog();
        } else if (currentScreen != SCREEN_HOME) {
            showScreen(SCREEN_HOME);
        } else {
            super.onBackPressed();
        }
    }

    private void savePrefBoolean(String key, boolean value) {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit().putBoolean(key, value).apply();
        syncCurrentSettingsToCloud();
    }

    private void savePrefInt(String key, int value) {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit().putInt(key, value).apply();
        syncCurrentSettingsToCloud();
    }

    private void syncCurrentSettingsToCloud() {
        PlayerProfile profile = AuthManager.getInstance().getCurrentProfile();
        if (profile != null && profile.isGoogleAccount()) {
            SharedPreferences p = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
            profile.setSoundEnabled(p.getBoolean(KEY_SOUND, true));
            profile.setHapticEnabled(p.getBoolean(KEY_HAPTIC, true));
            profile.setBoardThemeIndex(p.getInt(KEY_THEME, 0));
            profile.setPieceThemeIndex(p.getInt(KEY_PIECES_THEME, 0));
            profile.setAnimationsEnabled(p.getBoolean(KEY_ANIMATIONS, true));
            profile.setHighlightLastMove(p.getBoolean(KEY_HIGHLIGHT_LAST_MOVE, true));
            profile.setShowLegalMoveDots(p.getBoolean(KEY_SHOW_LEGAL_MOVE_DOTS, true));
            profile.setShowCoordinates(p.getBoolean(KEY_SHOW_COORDINATES, true));
            profile.setCheckIndicator(p.getBoolean(KEY_CHECK_INDICATOR, true));
            profile.setAlwaysPromoteToQueen(p.getBoolean(KEY_ALWAYS_PROMOTE_QUEEN, false));
            AuthManager.getInstance().saveProfile(profile, null);
        }
    }

    private void applySettingsFromProfile(PlayerProfile profile) {
        if (profile == null || !profile.isGoogleAccount()) return;
        SharedPreferences p = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        p.edit()
                .putBoolean(KEY_SOUND, profile.isSoundEnabled())
                .putBoolean(KEY_HAPTIC, profile.isHapticEnabled())
                .putInt(KEY_THEME, profile.getBoardThemeIndex())
                .putInt(KEY_PIECES_THEME, profile.getPieceThemeIndex())
                .putBoolean(KEY_ANIMATIONS, profile.isAnimationsEnabled())
                .putBoolean(KEY_HIGHLIGHT_LAST_MOVE, profile.isHighlightLastMove())
                .putBoolean(KEY_SHOW_LEGAL_MOVE_DOTS, profile.isShowLegalMoveDots())
                .putBoolean(KEY_SHOW_COORDINATES, profile.isShowCoordinates())
                .putBoolean(KEY_CHECK_INDICATOR, profile.isCheckIndicator())
                .putBoolean(KEY_ALWAYS_PROMOTE_QUEEN, profile.isAlwaysPromoteToQueen())
                .apply();

        soundManager.setEnabled(profile.isSoundEnabled());
        hapticManager.setEnabled(profile.isHapticEnabled());
        currentBoardThemeIndex = profile.getBoardThemeIndex();
        currentPieceThemeIndex = profile.getPieceThemeIndex();
        highlightLastMove = profile.isHighlightLastMove();
        showLegalMoveDots = profile.isShowLegalMoveDots();
        showCoordinates = profile.isShowCoordinates();
        checkIndicator = profile.isCheckIndicator();
        alwaysPromoteToQueen = profile.isAlwaysPromoteToQueen();

        if (chessBoardView != null) {
            chessBoardView.setThemeIndex(currentBoardThemeIndex);
            chessBoardView.setPieceThemeIndex(currentPieceThemeIndex);
            chessBoardView.setAnimationsEnabled(profile.isAnimationsEnabled());
            chessBoardView.setHighlightLastMove(highlightLastMove);
            chessBoardView.setShowLegalMoveDots(showLegalMoveDots);
            chessBoardView.setShowCoordinates(showCoordinates);
            chessBoardView.setShowCheckIndicator(checkIndicator);
            chessBoardView.setAlwaysPromoteToQueen(alwaysPromoteToQueen);
        }
        syncSettingsUi(currentBoardThemeIndex, currentPieceThemeIndex, profile.isAnimationsEnabled(), profile.isSoundEnabled(), profile.isHapticEnabled());
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("screen", currentScreen);
        outState.putInt("mode", gameMode);
        outState.putInt("side", humanSide.ordinal());
        outState.putInt("elo", engineElo);
        outState.putBoolean("flipped", chessBoardView.isFlipped());
    }

    private void restoreState(Bundle state) {
        currentScreen = state.getInt("screen", SCREEN_GAME);
        gameMode = state.getInt("mode", MODE_PC_VS_PLAYER);
        humanSide = ChessGame.Side.values()[state.getInt("side", 0)];
        engineElo = progressToElo(eloToProgress(state.getInt("elo", 1400)));
        boolean flipped = state.getBoolean("flipped", false);
        chessBoardView.setFlipped(flipped);
        sliderSettingsElo.setProgress(eloToProgress(engineElo));
        updateHomeAiSubtitle();
        updateUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (currentScreen == SCREEN_HOME) {
            startCrownAnimation();
            boolean hasSavedGame = SavedGameManager.hasSavedGame(this);
            homeActiveMatchPanel.setVisibility(hasSavedGame ? View.VISIBLE : View.GONE);
            if (hasSavedGame) {
                SavedGameManager.SavedGameState savedState = SavedGameManager.loadSavedGame(this);
                if (savedState != null) {
                    String modeText = (savedState.gameMode == MODE_PC_VS_PLAYER)
                            ? "vs Computer (" + savedState.engineElo + " Elo)"
                            : "2-Player Match";
                    tvHomeActiveDetail.setText("Move " + savedState.moveNumber + " • " + savedState.turnText + " to move • " + modeText);
                }
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopCrownAnimation();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        dismissActiveDialog();
        stopCrownAnimation();
        soundManager.release();
        aiExecutor.shutdownNow();
    }

    // ==========================================
    // Crown Subtle Left-Right Animation (Home Screen)
    // ==========================================

    private void startCrownAnimation() {
        stopCrownAnimation();
        if (currentScreen == SCREEN_HOME && ivBrandIcon != null) {
            crownHandler.postDelayed(crownAnimationRunnable, CROWN_ANIMATION_INTERVAL_MS);
        }
    }

    private void stopCrownAnimation() {
        crownHandler.removeCallbacks(crownAnimationRunnable);
        if (crownAnimation != null) {
            crownAnimation.cancel();
            crownAnimation = null;
        }
        if (ivBrandIcon != null) {
            ivBrandIcon.setRotation(0f);
            ivBrandIcon.setTranslationX(0f);
        }
    }

    private void triggerCrownWiggle() {
        if (ivBrandIcon == null || ivBrandIcon.getVisibility() != View.VISIBLE || currentScreen != SCREEN_HOME) {
            return;
        }

        if (crownAnimation != null && crownAnimation.isRunning()) {
            crownAnimation.cancel();
        }

        float width = ivBrandIcon.getWidth();
        float height = ivBrandIcon.getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }

        // Set pivot to bottom center so the crown tilts smoothly like a royal headpiece
        ivBrandIcon.setPivotX(width / 2f);
        ivBrandIcon.setPivotY(height);

        float density = getResources().getDisplayMetrics().density;
        float shift = 2.5f * density; // ~2.5dp gentle sway

        // Subtle left-right rotation sway
        ObjectAnimator rotateAnim = ObjectAnimator.ofFloat(ivBrandIcon, "rotation",
                0f, -7f, 6f, -4f, 3f, -1f, 0f);
        rotateAnim.setDuration(750);
        rotateAnim.setInterpolator(new AccelerateDecelerateInterpolator());

        // Subtle left-right horizontal shift
        ObjectAnimator transXAnim = ObjectAnimator.ofFloat(ivBrandIcon, "translationX",
                0f, -shift, shift, -shift * 0.5f, shift * 0.5f, 0f);
        transXAnim.setDuration(750);
        transXAnim.setInterpolator(new AccelerateDecelerateInterpolator());

        crownAnimation = new AnimatorSet();
        crownAnimation.playTogether(rotateAnim, transXAnim);
        crownAnimation.start();
    }

    // ==========================================
    // Firebase Authentication & Leaderboard Methods
    // ==========================================

    private void setupAuth() {
        AuthManager auth = AuthManager.getInstance();
        auth.setupGoogleClient(this);
        auth.setListener(new AuthManager.AuthListener() {
            @Override
            public void onAuthStateChanged(FirebaseUser user, PlayerProfile profile) {
                mainHandler.post(() -> {
                    if (user != null) {
                        SharedPreferences p = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
                        // Restore locally cached rating if network failed or on offline launch
                        if (profile != null) {
                            long cachedScore = p.getLong(KEY_PLAYER_RATING + "_" + user.getUid(), -1L);
                            if (cachedScore >= 0L && profile.getCurrentSeasonScore() == PlayerProfile.DEFAULT_RATING && cachedScore != PlayerProfile.DEFAULT_RATING) {
                                profile.setCurrentSeasonScore(Math.max(PlayerProfile.MIN_RATING, Math.min(PlayerProfile.MAX_RATING, cachedScore)));
                            }
                        }
                        boolean isCompleted = (profile != null && profile.isProfileCompleted())
                                || p.getBoolean(KEY_PROFILE_COMPLETED + "_" + user.getUid(), false);

                        if (isLoggingOut) {
                            isLoggingOut = false;
                        }
                        if (currentScreen == SCREEN_PROFILE_SETUP) {
                            showScreen(SCREEN_HOME);
                        }
                        updateProfileUi(profile);
                        refreshStatsUi();
                        updatePuzzlesProgressUi();
                        if (puzzleAdapter != null) {
                            puzzleAdapter.notifyDataSetChanged();
                        }
                        applySettingsFromProfile(profile);
                    } else {
                        updateProfileUi(profile);
                        refreshStatsUi();
                        updatePuzzlesProgressUi();
                        if (puzzleAdapter != null) {
                            puzzleAdapter.notifyDataSetChanged();
                        }
                    }
                    if (currentScreen == SCREEN_LEADERBOARD) {
                        loadLeaderboard(false);
                    }
                });
            }

            @Override
            public void onAuthError(String errorMessage) {
                mainHandler.post(() -> Toast.makeText(MainActivity.this, errorMessage, Toast.LENGTH_SHORT).show());
            }
        });
        auth.checkAndAutoLogin(this);
    }

    private void startGoogleSignIn() {
        PlayerProfile currentProfile = AuthManager.getInstance().getCurrentProfile();
        if (currentProfile != null && !currentProfile.isGoogleAccount()) {
            AuthManager.getInstance().backupGuestProfile(this, currentProfile);
        }
        Intent signInIntent = AuthManager.getInstance().getGoogleSignInIntent();
        if (signInIntent != null) {
            startActivityForResult(signInIntent, AuthManager.RC_GOOGLE_SIGN_IN);
        } else {
            Toast.makeText(this, "Google Sign-In is initializing...", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == AuthManager.RC_GOOGLE_SIGN_IN && data != null) {
            AuthManager.getInstance().handleGoogleSignInResult(data, this);
        }
    }

    private void updateProfileUi(PlayerProfile profile) {
        if (profile == null) return;

        if (tvHomeGreeting != null) {
            tvHomeGreeting.setText("Welcome, " + profile.getDisplayName());
        }
        if (tvHomeUserStatus != null) {
            String accType = profile.isGoogleAccount() ? "Google Account" : "Guest Account";
            tvHomeUserStatus.setText(accType + " • " + profile.getCurrentSeasonScore() + " PTS");
        }

        // Update sticky rank profile bar as well
        if (tvStickyUserName != null) {
            tvStickyUserName.setText(profile.getDisplayName() + (profile.isGoogleAccount() ? " (Google)" : " (Guest)"));
        }
        if (tvStickyUserScore != null) {
            tvStickyUserScore.setText(profile.getCurrentSeasonScore() + " PTS");
        }
        if (tvStickyUserStatus != null) {
            tvStickyUserStatus.setText("Playing in Season " + profile.getCurrentSeasonId());
        }

        if (ivTopProfileAvatarIcon != null) {
            AvatarManager.loadAvatarIntoImageView(this, profile.getAvatarId(), ivTopProfileAvatarIcon, 72);
        }

        // Persist actual Elo rating and avatar locally in SharedPreferences for offline and restart safety
        FirebaseUser user = AuthManager.getInstance().getCurrentUser();
        if (user != null) {
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                    .putLong(KEY_PLAYER_RATING + "_" + user.getUid(), profile.getCurrentSeasonScore())
                    .putString(KEY_PLAYER_AVATAR + "_" + user.getUid(), profile.getAvatarId())
                    .apply();
        } else {
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                    .putString(KEY_PLAYER_AVATAR + "_guest", profile.getAvatarId())
                    .apply();
        }
        if (!profile.isGoogleAccount()) {
            AuthManager.getInstance().backupGuestProfile(this, profile);
        }
    }

    private void showProfileDialog() {
        if (isFinishing() || isDestroyed()) return;
        if (isAnyDialogShowing()) return;
        long now = SystemClock.elapsedRealtime();
        if (now - lastDialogLaunchTime < DIALOG_DEBOUNCE_MS) return;

        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_profile);

        PlayerProfile profile = AuthManager.getInstance().getCurrentProfile();
        FirebaseUser user = AuthManager.getInstance().getCurrentUser();
        SharedPreferences p = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String userUid = (user != null) ? user.getUid() : "guest";

        // View bindings
        TextView btnClose = dialog.findViewById(R.id.btnCloseProfileDialog);
        FrameLayout btnAvatarContainer = dialog.findViewById(R.id.btnProfileDialogAvatarContainer);
        ImageView ivAvatar = dialog.findViewById(R.id.ivProfileDialogAvatar);
        TextView tvChangePhotoHint = dialog.findViewById(R.id.tvProfileDialogChangePhotoHint);
        ImageView ivVerified = dialog.findViewById(R.id.ivProfileDialogVerified);
        TextView tvAccountType = dialog.findViewById(R.id.tvProfileDialogAccountType);
        TextView tvScore = dialog.findViewById(R.id.tvProfileDialogScore);
        TextView tvUid = dialog.findViewById(R.id.tvProfileDialogUid);
        ImageButton btnCopyUid = dialog.findViewById(R.id.btnProfileDialogCopyUid);

        String currentAvatarId = (profile != null && profile.getAvatarId() != null)
                ? profile.getAvatarId()
                : p.getString(KEY_PLAYER_AVATAR + "_" + userUid, AvatarManager.DEFAULT_AVATAR);
        final String[] activeAvatarId = new String[] { currentAvatarId };

        if (ivAvatar != null) {
            AvatarManager.loadAvatarIntoImageView(this, activeAvatarId[0], ivAvatar, 160);
        }

        View.OnClickListener openPicker = v -> {
            showAvatarSelectionDialog(activeAvatarId[0], selectedId -> {
                activeAvatarId[0] = selectedId;
                if (ivAvatar != null) {
                    AvatarManager.loadAvatarIntoImageView(MainActivity.this, selectedId, ivAvatar, 160);
                }
                // Persist immediately on avatar picker Save
                p.edit().putString(KEY_PLAYER_AVATAR + "_" + userUid, selectedId).apply();
                PlayerProfile currentP = AuthManager.getInstance().getCurrentProfile();
                if (currentP != null) {
                    currentP.setAvatarId(selectedId);
                    updateProfileUi(currentP);
                    if (!currentP.isGoogleAccount()) {
                        AuthManager.getInstance().backupGuestProfile(MainActivity.this, currentP);
                    } else {
                        AuthManager.getInstance().saveProfile(currentP, null);
                    }
                }
            });
        };

        if (btnAvatarContainer != null) btnAvatarContainer.setOnClickListener(openPicker);
        if (ivAvatar != null) ivAvatar.setOnClickListener(openPicker);
        if (tvChangePhotoHint != null) tvChangePhotoHint.setOnClickListener(openPicker);

        TextInputLayout tilName = dialog.findViewById(R.id.tilProfileDialogName);
        TextInputEditText etName = dialog.findViewById(R.id.etProfileDialogName);
        TextInputLayout tilCountry = dialog.findViewById(R.id.tilProfileDialogCountry);
        MaterialAutoCompleteTextView actvCountry = dialog.findViewById(R.id.actvProfileDialogCountry);
        TextInputLayout tilChessLevel = dialog.findViewById(R.id.tilProfileDialogChessLevel);
        MaterialAutoCompleteTextView actvChessLevel = dialog.findViewById(R.id.actvProfileDialogChessLevel);

        LinearLayout layoutError = dialog.findViewById(R.id.layoutProfileDialogError);
        TextView tvError = dialog.findViewById(R.id.tvProfileDialogErrorMessage);

        MaterialButton btnCancel = dialog.findViewById(R.id.btnProfileDialogCancel);
        MaterialButton btnSave = dialog.findViewById(R.id.btnProfileDialogSave);
        LinearLayout layoutGoogle = dialog.findViewById(R.id.layoutProfileDialogGoogleLink);
        MaterialButton btnLogout = dialog.findViewById(R.id.btnProfileDialogLogout);

        View layoutUidCard = dialog.findViewById(R.id.layoutProfileDialogUidCard);
        View layoutGuestNotice = dialog.findViewById(R.id.layoutProfileDialogGuestUidNotice);

        boolean isGoogle = (profile != null && profile.isGoogleAccount()) || (user != null && !user.isAnonymous());
        if (ivVerified != null) ivVerified.setVisibility(isGoogle ? View.VISIBLE : View.GONE);
        if (tvAccountType != null) {
            tvAccountType.setText(isGoogle ? "Google Account" : "Guest Account");
        }
        if (tvScore != null) {
            long score = (profile != null) ? profile.getCurrentSeasonScore() : PlayerProfile.DEFAULT_RATING;
            String season = (profile != null && profile.getCurrentSeasonId() != null) ? profile.getCurrentSeasonId() : SeasonManager.getCurrentSeasonId();
            tvScore.setText(score + " PTS • Season " + season);
        }

        if (layoutGoogle != null) layoutGoogle.setVisibility(isGoogle ? View.GONE : View.VISIBLE);
        if (btnLogout != null) btnLogout.setVisibility(isGoogle ? View.VISIBLE : View.GONE);

        // 1. UID handling: ONLY for verified Google accounts. Strictly never generated for Guest accounts!
        if (isGoogle && user != null) {
            String assignedUid = null;
            if (profile != null && profile.getPlayerUid() != null && profile.getPlayerUid().length() == 10) {
                assignedUid = profile.getPlayerUid();
            }
            if (assignedUid == null || assignedUid.isEmpty()) {
                assignedUid = p.getString(KEY_PLAYER_UID + "_" + user.getUid(), null);
            }
            if (assignedUid == null || assignedUid.length() != 10) {
                assignedUid = PlayerProfile.generate10DigitNumericUidForGoogleUser(user.getUid());
                p.edit().putString(KEY_PLAYER_UID + "_" + user.getUid(), assignedUid).apply();
                if (profile != null) {
                    profile.setPlayerUid(assignedUid);
                }
            }

            if (tvUid != null) {
                tvUid.setText(assignedUid);
            }
            if (layoutUidCard != null) layoutUidCard.setVisibility(View.VISIBLE);
            if (layoutGuestNotice != null) layoutGuestNotice.setVisibility(View.GONE);

            final String finalUid = assignedUid;
            if (btnCopyUid != null) {
                btnCopyUid.setOnClickListener(v -> {
                    android.content.ClipboardManager clipboard = (android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (clipboard != null) {
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Player UID", finalUid));
                        Toast.makeText(this, "Player UID copied: " + finalUid, Toast.LENGTH_SHORT).show();
                    }
                });
            }
        } else {
            // Guest Account: Strictly no UID is generated or displayed
            if (layoutUidCard != null) layoutUidCard.setVisibility(View.GONE);
            if (layoutGuestNotice != null) layoutGuestNotice.setVisibility(View.VISIBLE);
        }

        // 3. Setup Dropdown Adapters
        ArrayAdapter<String> countryAdapter = new ArrayAdapter<>(this, R.layout.item_dropdown, CountryData.COUNTRIES);
        if (actvCountry != null) actvCountry.setAdapter(countryAdapter);

        ArrayAdapter<String> levelAdapter = new ArrayAdapter<>(this, R.layout.item_dropdown, PlayerProfile.CHESS_LEVELS);
        if (actvChessLevel != null) actvChessLevel.setAdapter(levelAdapter);

        // 4. Pre-fill Fields
        String currentName = (profile != null && profile.getDisplayName() != null) ? profile.getDisplayName() : "";
        if (currentName.isEmpty() && user != null && user.getDisplayName() != null) {
            currentName = user.getDisplayName().trim();
        }
        if (currentName.isEmpty()) {
            currentName = p.getString(KEY_PLAYER_NAME + "_" + userUid, "Guest");
        }
        if (etName != null) {
            etName.setText(currentName);
        }
        if (tilName != null) {
            tilName.setSuffixText(currentName.length() + "/30");
        }

        String currentCountry = (profile != null && profile.getCountry() != null) ? profile.getCountry() : "";
        if (currentCountry.isEmpty()) {
            currentCountry = p.getString(KEY_PLAYER_COUNTRY + "_" + userUid, "");
        }
        if (actvCountry != null && !currentCountry.isEmpty()) {
            actvCountry.setText(currentCountry, false);
        }

        String currentLevel = (profile != null && profile.getChessLevel() != null) ? profile.getChessLevel() : "";
        if (currentLevel.isEmpty()) {
            currentLevel = p.getString(KEY_PLAYER_LEVEL + "_" + userUid, "");
        }
        if (actvChessLevel != null && !currentLevel.isEmpty()) {
            actvChessLevel.setText(currentLevel, false);
        }

        // Text change clears errors and dynamically updates character counter inside the input box
        if (etName != null) {
            etName.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    if (tilName != null) {
                        tilName.setError(null);
                        tilName.setSuffixText((s != null ? s.length() : 0) + "/30");
                    }
                    if (layoutError != null) layoutError.setVisibility(View.GONE);
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }
        if (actvCountry != null) {
            actvCountry.setOnItemClickListener((parent, view, position, id) -> {
                if (tilCountry != null) tilCountry.setError(null);
                if (layoutError != null) layoutError.setVisibility(View.GONE);
            });
        }
        if (actvChessLevel != null) {
            actvChessLevel.setOnItemClickListener((parent, view, position, id) -> {
                if (tilChessLevel != null) tilChessLevel.setError(null);
                if (layoutError != null) layoutError.setVisibility(View.GONE);
            });
        }

        // Cancel / Close without saving any changes
        if (btnClose != null) btnClose.setOnClickListener(v -> dialog.dismiss());
        if (btnCancel != null) btnCancel.setOnClickListener(v -> dialog.dismiss());

        // Save Profile Action
        if (btnSave != null) {
            btnSave.setOnClickListener(v -> {
                String name = (etName != null && etName.getText() != null) ? etName.getText().toString().trim() : "";
                if (name.isEmpty()) {
                    if (tilName != null) tilName.setError("Player name is required");
                    if (layoutError != null) {
                        layoutError.setVisibility(View.VISIBLE);
                        if (tvError != null) tvError.setText("Please enter your player name.");
                    }
                    if (etName != null) etName.requestFocus();
                    return;
                }
                if (name.length() < 2) {
                    if (tilName != null) tilName.setError("Name must be at least 2 characters");
                    if (layoutError != null) {
                        layoutError.setVisibility(View.VISIBLE);
                        if (tvError != null) tvError.setText("Player name must be at least 2 characters long.");
                    }
                    if (etName != null) etName.requestFocus();
                    return;
                }
                if (name.length() > 30) {
                    if (tilName != null) tilName.setError("Name cannot exceed 30 characters");
                    if (layoutError != null) {
                        layoutError.setVisibility(View.VISIBLE);
                        if (tvError != null) tvError.setText("Player name cannot exceed 30 characters.");
                    }
                    if (etName != null) etName.requestFocus();
                    return;
                }
                if (tilName != null) tilName.setError(null);

                String country = (actvCountry != null && actvCountry.getText() != null) ? actvCountry.getText().toString().trim() : "";
                if (country.isEmpty()) {
                    if (tilCountry != null) tilCountry.setError("Please select your country");
                    if (layoutError != null) {
                        layoutError.setVisibility(View.VISIBLE);
                        if (tvError != null) tvError.setText("Please select your country.");
                    }
                    if (actvCountry != null) actvCountry.requestFocus();
                    return;
                }
                if (tilCountry != null) tilCountry.setError(null);

                String level = (actvChessLevel != null && actvChessLevel.getText() != null) ? actvChessLevel.getText().toString().trim() : "";
                if (level.isEmpty()) {
                    if (tilChessLevel != null) tilChessLevel.setError("Please select your chess level");
                    if (layoutError != null) {
                        layoutError.setVisibility(View.VISIBLE);
                        if (tvError != null) tvError.setText("Please select your chess level.");
                    }
                    if (actvChessLevel != null) actvChessLevel.requestFocus();
                    return;
                }
                if (tilChessLevel != null) tilChessLevel.setError(null);

                // Update PlayerProfile (UID is strictly NOT modified by user edits)
                PlayerProfile currentProfile = AuthManager.getInstance().getCurrentProfile();
                if (currentProfile == null) {
                    currentProfile = new PlayerProfile(userUid, name, isGoogle ? PlayerProfile.ACCOUNT_TYPE_GOOGLE : PlayerProfile.ACCOUNT_TYPE_GUEST);
                }
                currentProfile.setDisplayName(name);
                currentProfile.setCountry(country);
                currentProfile.setChessLevel(level);
                currentProfile.setAvatarId(activeAvatarId[0]);
                currentProfile.setProfileCompleted(true);

                // Persist locally
                SharedPreferences.Editor editor = p.edit()
                        .putBoolean(KEY_PROFILE_COMPLETED + "_" + userUid, true)
                        .putString(KEY_PLAYER_NAME + "_" + userUid, name)
                        .putString(KEY_PLAYER_COUNTRY + "_" + userUid, country)
                        .putString(KEY_PLAYER_LEVEL + "_" + userUid, level)
                        .putString(KEY_PLAYER_AVATAR + "_" + userUid, activeAvatarId[0]);

                if (isGoogle && user != null) {
                    String existingUid = currentProfile.getPlayerUid();
                    if (existingUid != null && existingUid.length() == 10) {
                        editor.putString(KEY_PLAYER_UID + "_" + user.getUid(), existingUid);
                    }
                }
                editor.apply();

                if (!currentProfile.isGoogleAccount()) {
                    AuthManager.getInstance().backupGuestProfile(MainActivity.this, currentProfile);
                } else {
                    // Persist to Cloud Firestore via AuthManager (Google accounts only)
                    AuthManager.getInstance().saveProfile(currentProfile, new AuthManager.ProfileCallback() {
                        @Override
                        public void onSuccess(PlayerProfile savedProfile) {
                            mainHandler.post(() -> updateProfileUi(savedProfile));
                        }

                        @Override
                        public void onFailure(Exception e) {
                            // Local cache already updated, quiet offline fallback
                        }
                    });
                }

                updateProfileUi(currentProfile);
                Toast.makeText(MainActivity.this, "Profile updated successfully!", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            });
        }

        if (layoutGoogle != null) {
            layoutGoogle.setOnClickListener(v -> {
                dialog.dismiss();
                startGoogleSignIn();
            });
        }

        if (btnLogout != null) {
            btnLogout.setOnClickListener(v -> {
                dialog.dismiss();
                showLogoutDialog();
            });
        }

        showCustomDialog(dialog);
    }

    private interface OnAvatarConfirmedListener {
        void onAvatarConfirmed(String avatarId);
    }

    private void showAvatarSelectionDialog(String initialAvatarId, OnAvatarConfirmedListener listener) {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_avatar_picker);

        TextView btnClose = dialog.findViewById(R.id.btnCloseAvatarPicker);
        ImageView ivPreview = dialog.findViewById(R.id.ivAvatarPickerPreview);
        TextView tvPreviewName = dialog.findViewById(R.id.tvAvatarPickerPreviewName);
        TextView tvPreviewTitle = dialog.findViewById(R.id.tvAvatarPickerPreviewTitle);
        RecyclerView rvGrid = dialog.findViewById(R.id.rvAvatarPickerGrid);
        MaterialButton btnCancel = dialog.findViewById(R.id.btnAvatarPickerCancel);
        MaterialButton btnSave = dialog.findViewById(R.id.btnAvatarPickerSave);

        final String originalAvatarId = AvatarManager.sanitizeAvatarId(initialAvatarId);
        final String[] tempSelectedId = new String[] { originalAvatarId };

        Runnable updatePreview = () -> {
            String id = tempSelectedId[0];
            if (ivPreview != null) {
                AvatarManager.loadAvatarIntoImageView(MainActivity.this, id, ivPreview, 200);
            }
            if (tvPreviewName != null) {
                tvPreviewName.setText(AvatarManager.getAvatarDisplayName(id));
            }
            if (tvPreviewTitle != null) {
                tvPreviewTitle.setText(AvatarManager.getAvatarTitle(id));
            }
        };

        updatePreview.run();

        if (rvGrid != null) {
            rvGrid.setLayoutManager(new GridLayoutManager(this, 3));
            AvatarGridAdapter adapter = new AvatarGridAdapter(
                    this,
                    AvatarManager.getAllAvatars(),
                    tempSelectedId[0],
                    newSelectedId -> {
                        tempSelectedId[0] = newSelectedId;
                        updatePreview.run();
                    }
            );
            rvGrid.setAdapter(adapter);
        }

        if (btnClose != null) btnClose.setOnClickListener(v -> dialog.dismiss());
        if (btnCancel != null) btnCancel.setOnClickListener(v -> dialog.dismiss());

        if (btnSave != null) {
            btnSave.setOnClickListener(v -> {
                String chosenId = tempSelectedId[0];
                if (listener != null) {
                    listener.onAvatarConfirmed(chosenId);
                }
                dialog.dismiss();
            });
        }

        showCustomDialog(dialog, true);
    }

    // ==========================================
    // Player Profile Setup Screen Logic
    // ==========================================

    private void prepareProfileSetupScreen(FirebaseUser user, PlayerProfile profile) {
        if (user == null) return;
        SharedPreferences p = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String userUid = user.getUid();

        // 1. Unique 10-digit numeric UID generation & preservation
        String assignedUid = null;
        if (profile != null && profile.getPlayerUid() != null && profile.getPlayerUid().length() == 10) {
            assignedUid = profile.getPlayerUid();
        }
        if (assignedUid == null || assignedUid.isEmpty()) {
            assignedUid = p.getString(KEY_PLAYER_UID + "_" + userUid, null);
        }
        if (user != null && !user.isAnonymous()) {
            if (assignedUid == null || assignedUid.length() != 10) {
                assignedUid = PlayerProfile.generate10DigitNumericUidForGoogleUser(userUid);
                p.edit().putString(KEY_PLAYER_UID + "_" + userUid, assignedUid).apply();
                if (profile != null) {
                    profile.setPlayerUid(assignedUid);
                }
            }
            tvSetupPlayerUid.setText(assignedUid);
        } else {
            tvSetupPlayerUid.setText("Google Account Required");
        }

        // 2. Pre-fill Name (Preserves any typed text, or pre-fills from Google/Profile)
        String currentTyped = (etSetupPlayerName.getText() != null) ? etSetupPlayerName.getText().toString().trim() : "";
        if (currentTyped.isEmpty()) {
            String defaultName = "";
            if (user.getDisplayName() != null && !user.getDisplayName().trim().isEmpty()) {
                defaultName = user.getDisplayName().trim();
            } else if (profile != null && profile.getDisplayName() != null && !profile.getDisplayName().startsWith("Guest #")) {
                defaultName = profile.getDisplayName();
            } else {
                defaultName = p.getString(KEY_PLAYER_NAME + "_" + userUid, "");
            }
            if (!defaultName.isEmpty()) {
                etSetupPlayerName.setText(defaultName);
            }
        }

        // 3. Pre-fill Country
        String currentCountry = (actvSetupCountry.getText() != null) ? actvSetupCountry.getText().toString().trim() : "";
        if (currentCountry.isEmpty()) {
            if (profile != null && profile.getCountry() != null && !profile.getCountry().isEmpty()) {
                actvSetupCountry.setText(profile.getCountry(), false);
            } else {
                String savedCountry = p.getString(KEY_PLAYER_COUNTRY + "_" + userUid, "");
                if (!savedCountry.isEmpty()) {
                    actvSetupCountry.setText(savedCountry, false);
                }
            }
        }

        // 4. Pre-fill Chess Level
        String currentLevel = (actvSetupChessLevel.getText() != null) ? actvSetupChessLevel.getText().toString().trim() : "";
        if (currentLevel.isEmpty()) {
            if (profile != null && profile.getChessLevel() != null && !profile.getChessLevel().isEmpty()) {
                actvSetupChessLevel.setText(profile.getChessLevel(), false);
            } else {
                String savedLevel = p.getString(KEY_PLAYER_LEVEL + "_" + userUid, "");
                if (!savedLevel.isEmpty()) {
                    actvSetupChessLevel.setText(savedLevel, false);
                }
            }
        }
    }

    private void handleSaveProfile() {
        if (isSavingProfile) return; // Prevent duplicate clicks

        // Validation 1: Player Name
        String name = (etSetupPlayerName.getText() != null) ? etSetupPlayerName.getText().toString().trim() : "";
        if (name.isEmpty()) {
            tilSetupPlayerName.setError("Player name is required");
            etSetupPlayerName.requestFocus();
            showSetupError("Please enter your player name.");
            return;
        }
        if (name.length() < 2) {
            tilSetupPlayerName.setError("Name must be at least 2 characters");
            etSetupPlayerName.requestFocus();
            showSetupError("Player name must be at least 2 characters long.");
            return;
        }
        if (name.length() > 30) {
            tilSetupPlayerName.setError("Name cannot exceed 30 characters");
            etSetupPlayerName.requestFocus();
            showSetupError("Player name cannot exceed 30 characters.");
            return;
        }
        tilSetupPlayerName.setError(null);

        // Validation 2: Country
        String country = (actvSetupCountry.getText() != null) ? actvSetupCountry.getText().toString().trim() : "";
        if (country.isEmpty()) {
            tilSetupCountry.setError("Please select your country");
            actvSetupCountry.requestFocus();
            showSetupError("Please select your country.");
            return;
        }
        tilSetupCountry.setError(null);

        // Validation 3: Chess Level
        String level = (actvSetupChessLevel.getText() != null) ? actvSetupChessLevel.getText().toString().trim() : "";
        if (level.isEmpty()) {
            tilSetupChessLevel.setError("Please select your chess level");
            actvSetupChessLevel.requestFocus();
            showSetupError("Please select your chess level.");
            return;
        }
        tilSetupChessLevel.setError(null);

        // Start Loading State & disable button to prevent race conditions
        isSavingProfile = true;
        btnSaveProfile.setEnabled(false);
        btnSaveProfile.setText("Saving Profile...");
        progressSaveProfile.setVisibility(View.VISIBLE);
        layoutSetupError.setVisibility(View.GONE);

        FirebaseUser user = AuthManager.getInstance().getCurrentUser();
        PlayerProfile profile = AuthManager.getInstance().getCurrentProfile();
        String userUid = (user != null) ? user.getUid() : "guest";

        if (profile == null) {
            profile = new PlayerProfile(userUid, name, (user != null && !user.isAnonymous()) ? PlayerProfile.ACCOUNT_TYPE_GOOGLE : PlayerProfile.ACCOUNT_TYPE_GUEST);
        }

        if (profile.isGoogleAccount()) {
            String numericUid = tvSetupPlayerUid.getText().toString().trim();
            if (numericUid.length() == 10 && numericUid.matches("\\d{10}")) {
                profile.setPlayerUid(numericUid);
            }
        } else {
            profile.setPlayerUid("");
        }
        profile.setDisplayName(name);
        profile.setCountry(country);
        profile.setChessLevel(level);
        profile.setProfileCompleted(true);
        SharedPreferences p = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String savedAvatar = p.getString(KEY_PLAYER_AVATAR + "_" + userUid, profile.getAvatarId());
        profile.setAvatarId(savedAvatar);

        // Persist locally in SharedPreferences immediately (protects against app restart or network drop)
        p.edit()
                .putBoolean(KEY_PROFILE_COMPLETED + "_" + userUid, true)
                .putString(KEY_PLAYER_UID + "_" + userUid, profile.getPlayerUid())
                .putString(KEY_PLAYER_NAME + "_" + userUid, name)
                .putString(KEY_PLAYER_COUNTRY + "_" + userUid, country)
                .putString(KEY_PLAYER_LEVEL + "_" + userUid, level)
                .putString(KEY_PLAYER_AVATAR + "_" + userUid, profile.getAvatarId())
                .putLong(KEY_PLAYER_RATING + "_" + userUid, profile.getCurrentSeasonScore())
                .apply();

        if (!profile.isGoogleAccount()) {
            AuthManager.getInstance().backupGuestProfile(this, profile);
            isSavingProfile = false;
            btnSaveProfile.setEnabled(true);
            btnSaveProfile.setText("Save & Continue");
            progressSaveProfile.setVisibility(View.GONE);
            Toast.makeText(MainActivity.this, "Profile set up successfully!", Toast.LENGTH_SHORT).show();
            updateProfileUi(profile);
            showScreen(SCREEN_HOME);
            return;
        }

        // Persist to Cloud Firestore via AuthManager (Google Accounts only)
        final PlayerProfile profileToSave = profile;
        AuthManager.getInstance().saveProfile(profileToSave, new AuthManager.ProfileCallback() {
            @Override
            public void onSuccess(PlayerProfile savedProfile) {
                mainHandler.post(() -> {
                    isSavingProfile = false;
                    btnSaveProfile.setEnabled(true);
                    btnSaveProfile.setText("Save & Continue");
                    progressSaveProfile.setVisibility(View.GONE);
                    Toast.makeText(MainActivity.this, "Profile set up successfully!", Toast.LENGTH_SHORT).show();
                    updateProfileUi(savedProfile);
                    showScreen(SCREEN_HOME);
                });
            }

            @Override
            public void onFailure(Exception e) {
                mainHandler.post(() -> {
                    isSavingProfile = false;
                    btnSaveProfile.setEnabled(true);
                    btnSaveProfile.setText("Save & Continue");
                    progressSaveProfile.setVisibility(View.GONE);
                    // Local persistence succeeded, proceed and sync when connectivity returns
                    Toast.makeText(MainActivity.this, "Profile saved locally! Cloud sync pending.", Toast.LENGTH_SHORT).show();
                    updateProfileUi(profileToSave);
                    showScreen(SCREEN_HOME);
                });
            }
        });
    }

    private void showSetupError(String message) {
        if (hapticManager != null) {
            hapticManager.playError();
        }
        tvSetupErrorMessage.setText(message);
        layoutSetupError.setVisibility(View.VISIBLE);
    }

    private void showAiSetupDialog() {
        if (isFinishing() || isDestroyed()) return;
        if (isAnyDialogShowing()) return;
        long now = SystemClock.elapsedRealtime();
        if (now - lastDialogLaunchTime < DIALOG_DEBOUNCE_MS) return;

        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_ai_setup);

        RadioButton rbWhite = dialog.findViewById(R.id.rbAiDialogWhite);
        RadioButton rbBlack = dialog.findViewById(R.id.rbAiDialogBlack);
        if (humanSide == ChessGame.Side.WHITE) {
            rbWhite.setChecked(true);
        } else {
            rbBlack.setChecked(true);
        }

        TextView tvEloLabel = dialog.findViewById(R.id.tvAiDialogEloLabel);
        SeekBar sliderElo = dialog.findViewById(R.id.sliderAiDialogElo);
        sliderElo.setMax(ELO_STEPS_COUNT);
        sliderElo.setProgress(eloToProgress(engineElo));
        tvEloLabel.setText(engineElo + " Elo • " + ChessEngine.getSkillTierName(engineElo));

        sliderElo.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int elo = progressToElo(progress);
                tvEloLabel.setText(elo + " Elo • " + ChessEngine.getSkillTierName(elo));
                if (fromUser) {
                    engineElo = elo;
                    savePrefInt(KEY_ELO, elo);
                    tvSettingsEloLabel.setText(engineElo + " Elo — " + ChessEngine.getSkillTierName(engineElo));
                    sliderSettingsElo.setProgress(eloToProgress(engineElo));
                    updateHomeAiSubtitle();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        TextView btnClose = dialog.findViewById(R.id.btnCloseAiDialog);
        btnClose.setOnClickListener(v -> dialog.dismiss());

        MaterialButton btnCancel = dialog.findViewById(R.id.btnAiDialogCancel);
        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> dialog.dismiss());
        }

        MaterialButton btnStart = dialog.findViewById(R.id.btnAiDialogStart);
        btnStart.setOnClickListener(v -> {
            ChessGame.Side side = rbWhite.isChecked() ? ChessGame.Side.WHITE : ChessGame.Side.BLACK;
            humanSide = side;
            int chosenElo = progressToElo(sliderElo.getProgress());
            dialog.dismiss();
            SavedGameManager.clearSavedGame(this);
            startNewGame(MODE_PC_VS_PLAYER, side, chosenElo, true);
            showScreen(SCREEN_GAME);
        });

        showCustomDialog(dialog);
    }

    private void updateHomeAiSubtitle() {
        if (tvHomeAiSubtitle != null) {
            tvHomeAiSubtitle.setText(engineElo + " Elo • " + ChessEngine.getSkillTierName(engineElo));
        }
    }

    private void loadLeaderboard(boolean forceRefresh) {
        progressLeaderboard.setVisibility(View.VISIBLE);
        layoutLeaderboardError.setVisibility(View.GONE);
        layoutLeaderboardEmpty.setVisibility(View.GONE);

        String seasonId = SeasonManager.getCurrentSeasonId();
        tvLeaderboardSeasonTitle.setText("Season " + seasonId + " Top 100");

        PlayerProfile currentProfile = AuthManager.getInstance().getCurrentProfile();
        String currentUid = (currentProfile != null) ? currentProfile.getUid() : "";

        LeaderboardRepository.getInstance(this).getTop100Leaderboard(forceRefresh, new LeaderboardRepository.LeaderboardCallback() {
            @Override
            public void onSuccess(List<PlayerProfile> players, boolean isFromCache) {
                mainHandler.post(() -> {
                    progressLeaderboard.setVisibility(View.GONE);

                    if (players == null || players.isEmpty()) {
                        layoutLeaderboardEmpty.setVisibility(View.VISIBLE);
                        rvLeaderboard.setVisibility(View.GONE);
                        if (currentProfile != null && currentProfile.isGoogleAccount()) {
                            tvStickyUserRank.setText("--");
                            tvStickyUserName.setText(currentProfile.getDisplayName());
                            tvStickyUserScore.setText(currentProfile.getCurrentSeasonScore() + " PTS");
                            tvStickyUserStatus.setText("UID: " + currentProfile.getPlayerUid() + " • Season " + currentProfile.getCurrentSeasonId());
                        } else {
                            tvStickyUserRank.setText("--");
                            if (currentProfile != null) {
                                tvStickyUserName.setText(currentProfile.getDisplayName() + " (Guest)");
                                tvStickyUserScore.setText(currentProfile.getCurrentSeasonScore() + " PTS");
                            } else {
                                tvStickyUserName.setText("Guest");
                                tvStickyUserScore.setText("250 PTS");
                            }
                            tvStickyUserStatus.setText("Guest Mode • Sign in with Google to enter Leaderboard");
                        }
                    } else {
                        rvLeaderboard.setVisibility(View.VISIBLE);
                        leaderboardAdapter.setData(players, currentUid);

                        // Find current player's rank in Top 100
                        if (currentProfile != null && currentProfile.isGoogleAccount()) {
                            int userRank = -1;
                            for (int i = 0; i < players.size(); i++) {
                                PlayerProfile p = players.get(i);
                                if (p.getUid().equals(currentUid) ||
                                        (currentProfile.getPlayerUid() != null && !currentProfile.getPlayerUid().isEmpty()
                                                && currentProfile.getPlayerUid().equals(p.getPlayerUid()))) {
                                    userRank = i + 1;
                                    break;
                                }
                            }

                            if (userRank != -1) {
                                tvStickyUserRank.setText("#" + userRank);
                            } else {
                                tvStickyUserRank.setText(">100");
                            }
                            tvStickyUserName.setText(currentProfile.getDisplayName());
                            tvStickyUserScore.setText(currentProfile.getCurrentSeasonScore() + " PTS");
                            tvStickyUserStatus.setText("UID: " + currentProfile.getPlayerUid() + " • Season " + currentProfile.getCurrentSeasonId());
                        } else {
                            tvStickyUserRank.setText("--");
                            if (currentProfile != null) {
                                tvStickyUserName.setText(currentProfile.getDisplayName() + " (Guest)");
                                tvStickyUserScore.setText(currentProfile.getCurrentSeasonScore() + " PTS");
                            } else {
                                tvStickyUserName.setText("Guest");
                                tvStickyUserScore.setText("250 PTS");
                            }
                            tvStickyUserStatus.setText("Guest Mode • Sign in with Google to enter Leaderboard");
                        }
                    }

                    if (isFromCache) {
                        tvLeaderboardCutoffNotice.setText("Cached • 5:00 AM IST Daily Lazy Refresh");
                    } else {
                        tvLeaderboardCutoffNotice.setText("Live Updated • Refreshed at 5:00 AM IST");
                    }
                });
            }

            @Override
            public void onError(String errorMessage) {
                mainHandler.post(() -> {
                    progressLeaderboard.setVisibility(View.GONE);
                    rvLeaderboard.setVisibility(View.GONE);
                    layoutLeaderboardError.setVisibility(View.VISIBLE);
                    if (errorMessage != null && errorMessage.contains("FAILED_PRECONDITION") && errorMessage.contains("index")) {
                        tvLeaderboardError.setText("Leaderboard index is building in Firebase.\nPlease tap Retry in a few seconds.");
                    } else {
                        tvLeaderboardError.setText(errorMessage != null ? errorMessage : "Could not load leaderboard");
                    }
                });
            }
        });
    }

    private void showLogoutDialog() {
        if (isFinishing() || isDestroyed()) return;
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_logout);

        TextView tvTitle = dialog.findViewById(R.id.tvLogoutTitle);
        TextView tvMsg = dialog.findViewById(R.id.tvLogoutMessage);
        TextView btnClose = dialog.findViewById(R.id.btnCloseLogout);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }
        MaterialButton btnCancel = dialog.findViewById(R.id.btnCancelLogout);
        MaterialButton btnConfirm = dialog.findViewById(R.id.btnConfirmLogout);

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnConfirm.setOnClickListener(v -> {
            dialog.dismiss();
            isLoggingOut = true;
            AuthManager.getInstance().signOut(MainActivity.this, () -> {
                mainHandler.post(() -> {
                    showScreen(SCREEN_HOME);
                    isLoggingOut = false;
                    updatePuzzlesProgressUi();
                    if (puzzleAdapter != null) {
                        puzzleAdapter.notifyDataSetChanged();
                    }
                    refreshStatsUi();
                    Toast.makeText(MainActivity.this, "Switched to Guest Account", Toast.LENGTH_SHORT).show();
                });
            });
        });

        showCustomDialog(dialog);
    }

    private void showConfirmExitGameDialog() {
        if (isFinishing() || isDestroyed()) return;
        if (isAnyDialogShowing()) return;
        long now = SystemClock.elapsedRealtime();
        if (now - lastDialogLaunchTime < DIALOG_DEBOUNCE_MS) return;

        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_confirm_exit_game);

        TextView btnClose = dialog.findViewById(R.id.btnCloseExitGame);
        MaterialButton btnSaveLater = dialog.findViewById(R.id.btnSaveLaterExitGame);
        MaterialButton btnCancel = dialog.findViewById(R.id.btnCancelExitGame);
        MaterialButton btnConfirm = dialog.findViewById(R.id.btnConfirmExitGame);

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }
        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> dialog.dismiss());
        }
        if (btnSaveLater != null) {
            btnSaveLater.setOnClickListener(v -> {
                boolean success = SavedGameManager.saveGame(
                        MainActivity.this, game, gameMode, humanSide, engineElo, chessBoardView.isFlipped()
                );
                if (success) {
                    dialog.dismiss();
                    Toast.makeText(MainActivity.this, "Match saved! You can resume anytime from the Home screen.", Toast.LENGTH_SHORT).show();
                    showScreen(SCREEN_HOME);
                } else {
                    Toast.makeText(MainActivity.this, "Failed to save match. Please try again.", Toast.LENGTH_LONG).show();
                }
            });
        }
        if (btnConfirm != null) {
            btnConfirm.setOnClickListener(v -> {
                dialog.dismiss();
                SavedGameManager.clearSavedGame(MainActivity.this);
                game.reset();
                chessBoardView.invalidate();
                showScreen(SCREEN_HOME);
            });
        }

        showCustomDialog(dialog);
    }

    // ==========================================
    // CHESS PUZZLES SYSTEM (100 CURATED LEVELS)
    // ==========================================

    public void startPuzzle(Puzzle puzzle) {
        if (puzzle == null) return;
        this.currentPuzzle = puzzle;
        this.currentPuzzleStep = 0;
        this.puzzlePlayerMovesCount = 0;
        this.isPuzzleDeviated = false;
        this.isPuzzleFailed = false;
        this.isPuzzleSolved = false;
        this.gameMode = MODE_PUZZLE;
        this.humanSide = puzzle.toMove;
        this.isMatchOutcomeRecorded = true;
        this.isScoreSyncedForMatch = true;

        boolean loaded = game.loadFen(puzzle.fen);
        if (!loaded) {
            Toast.makeText(this, "Failed to load puzzle position", Toast.LENGTH_SHORT).show();
            return;
        }

        chessBoardView.setGame(game);
        chessBoardView.setTwoPlayerMode(false);
        chessBoardView.setFlipped(puzzle.toMove == ChessGame.Side.BLACK);
        chessBoardView.clearSelection();
        chessBoardView.setInputEnabled(true);

        updateUi();
        showScreen(SCREEN_GAME);

        int totalPlayerMoves = getPuzzleTotalPlayerMoves();
        String turnText = (puzzle.toMove == ChessGame.Side.WHITE) ? "White" : "Black";
        String moveCountText = (totalPlayerMoves == 1) ? "1 move" : (totalPlayerMoves + " moves");
        showBanner(R.drawable.ic_puzzle, R.color.gold_accent,
                "Puzzle #" + puzzle.id + " • " + turnText + " to play (" + puzzle.theme + " • " + moveCountText + ")",
                R.drawable.bg_banner_normal);
    }

    private int getPuzzleTotalPlayerMoves() {
        if (currentPuzzle == null || currentPuzzle.solution == null || currentPuzzle.solution.isEmpty()) {
            return 1;
        }
        return (currentPuzzle.solution.size() + 1) / 2;
    }

    public static String computePuzzleMoveCounterString(int totalPlayerMoves, int puzzlePlayerMovesCount, boolean isHumanTurn, boolean isSolved) {
        int total = Math.max(1, totalPlayerMoves);
        int current = isSolved
                ? total
                : Math.min(Math.max(0, puzzlePlayerMovesCount), total);
        return current + "/" + total;
    }

    public static String computePuzzleMoveCounterString(int totalPlayerMoves, int puzzlePlayerMovesCount) {
        return computePuzzleMoveCounterString(totalPlayerMoves, puzzlePlayerMovesCount, false, false);
    }

    public String getPuzzleMoveCounterString() {
        if (currentPuzzle == null) return "";
        int totalPlayerMoves = getPuzzleTotalPlayerMoves();
        return computePuzzleMoveCounterString(totalPlayerMoves, puzzlePlayerMovesCount, false, isPuzzleSolved);
    }

    private void handlePuzzleUserMove(String playedUci, ChessGame.MoveEvent event) {
        if (currentPuzzle == null || isPuzzleSolved || isPuzzleFailed) {
            return;
        }

        puzzlePlayerMovesCount++;
        int totalPlayerMoves = getPuzzleTotalPlayerMoves();
        updateUi();

        // 1. Check if the player is currently following the curated solution
        if (!isPuzzleDeviated && currentPuzzleStep < currentPuzzle.solution.size()) {
            String expectedUci = currentPuzzle.solution.get(currentPuzzleStep);
            if (playedUci.equalsIgnoreCase(expectedUci)) {
                // Correct move played!
                currentPuzzleStep++;

                // Check if this correct move completes the entire solution
                if (currentPuzzleStep >= currentPuzzle.solution.size()) {
                    onPuzzleSolved();
                    return;
                }

                // Opponent counter-move for curated solution
                chessBoardView.setInputEnabled(false);
                showBanner(R.drawable.ic_chess, R.color.gold_accent,
                        "Best move! Opponent is responding (" + PUZZLE_BOT_ELO + " Elo)...", R.drawable.bg_banner_normal);

                mainHandler.postDelayed(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (currentPuzzle == null || isPuzzleSolved || isPuzzleFailed) return;
                    if (currentPuzzleStep >= currentPuzzle.solution.size()) return;

                    String opponentUci = currentPuzzle.solution.get(currentPuzzleStep);
                    executePuzzleOpponentMove(opponentUci, true);
                }, 400);
                return;
            } else {
                // First deviation from the winning solution
                isPuzzleDeviated = true;
            }
        }

        // 2. The player has deviated (or made an incorrect move).
        // Check if player has exhausted all allotted moves right now:
        if (puzzlePlayerMovesCount >= totalPlayerMoves) {
            // All allotted moves finished, but puzzle was not solved via the winning solution.
            chessBoardView.setInputEnabled(false);
            vibrate(200);
            showBanner(R.drawable.ic_alert, R.color.red_accent,
                    "Move limit reached (" + totalPlayerMoves + "/" + totalPlayerMoves + ")! Opponent countering...", R.drawable.bg_banner_check);

            triggerPuzzleBotCounterMove();
            return;
        }

        // 3. Player still has remaining moves (puzzlePlayerMovesCount < totalPlayerMoves)!
        // DO NOT show popup! Bot counters, then gives turn back to player for next move!
        chessBoardView.setInputEnabled(false);
        showBanner(R.drawable.ic_chess, R.color.gold_accent,
                "Opponent is responding (" + PUZZLE_BOT_ELO + " Elo)...", R.drawable.bg_banner_normal);

        triggerPuzzleBotCounterMove();
    }

    private void executePuzzleOpponentMove(String opponentUci, boolean fromSolution) {
        if (opponentUci == null || opponentUci.length() < 4) return;

        int from = ChessGame.parse(opponentUci.substring(0, 2));
        int to = ChessGame.parse(opponentUci.substring(2, 4));

        chessBoardView.animateAiMove(from, to, () -> {
            ChessGame.MoveEvent oppEvent = game.tryUciMove(opponentUci);
            if (oppEvent != null) {
                soundManager.play(oppEvent);
                if (hapticManager != null) {
                    hapticManager.play(oppEvent);
                }
            }
            if (fromSolution) {
                currentPuzzleStep++;
            }
            updateUi();

            if (fromSolution && currentPuzzleStep >= currentPuzzle.solution.size()) {
                onPuzzleSolved();
                return;
            }

            int totalPlayerMoves = getPuzzleTotalPlayerMoves();
            boolean hasLegalMoves = game.hasLegalMoves(game.sideToMove());
            if (!hasLegalMoves) {
                // No legal moves left (checkmated or stalemated)
                onPuzzleFailed();
                return;
            }

            if (puzzlePlayerMovesCount < totalPlayerMoves) {
                chessBoardView.setInputEnabled(true);
                int nextPlayerMove = puzzlePlayerMovesCount + 1;
                showBanner(R.drawable.ic_puzzle, R.color.gold_accent,
                        "Your turn — find move " + nextPlayerMove + " of " + totalPlayerMoves + "!", R.drawable.bg_banner_normal);
            } else {
                onPuzzleFailed();
            }
        });
    }

    private void triggerPuzzleBotCounterMove() {
        aiExecutor.execute(() -> {
            String botMoveUci = ChessEngine.computeBestMove(game, PUZZLE_BOT_ELO);
            if (botMoveUci == null) {
                List<ChessGame.Move> legalMoves = game.legal(game.sideToMove());
                if (!legalMoves.isEmpty()) {
                    botMoveUci = legalMoves.get(0).uci();
                }
            }
            final String finalBotUci = botMoveUci;

            mainHandler.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (currentPuzzle == null || isPuzzleSolved || isPuzzleFailed) return;

                if (finalBotUci != null && finalBotUci.length() >= 4) {
                    executePuzzleOpponentMove(finalBotUci, false);
                } else {
                    updateUi();
                    int totalPlayerMoves = getPuzzleTotalPlayerMoves();
                    boolean hasLegalMoves = game.hasLegalMoves(game.sideToMove());
                    if (!hasLegalMoves || puzzlePlayerMovesCount >= totalPlayerMoves) {
                        onPuzzleFailed();
                    } else {
                        chessBoardView.setInputEnabled(true);
                    }
                }
            });
        });
    }

    private void onPuzzleSolved() {
        isPuzzleSolved = true;
        updateUi();
        soundManager.play(ChessGame.MoveEvent.CHECKMATE);
        vibrate(200);
        PuzzleManager.markLevelCompleted(this, currentPuzzle.id);
        chessBoardView.setInputEnabled(false);
        showBanner(R.drawable.ic_trophy, R.color.gold_accent,
                "Puzzle Solved! Excellent tactic!", R.drawable.bg_banner_victory);
        updatePuzzlesProgressUi();
        if (puzzleAdapter != null) {
            puzzleAdapter.notifyDataSetChanged();
        }

        mainHandler.postDelayed(() -> {
            if (!isFinishing() && !isDestroyed()) {
                showPuzzleSolvedDialog(currentPuzzle);
            }
        }, 600);
    }

    private void onPuzzleFailed() {
        isPuzzleFailed = true;
        updateUi();
        soundManager.play(ChessGame.MoveEvent.DRAW);
        vibrate(250);
        chessBoardView.setInputEnabled(false);
        showBanner(R.drawable.ic_alert, R.color.red_accent,
                "Puzzle Failed! You lost this puzzle.", R.drawable.bg_banner_check);

        mainHandler.postDelayed(() -> {
            if (!isFinishing() && !isDestroyed()) {
                showPuzzleFailedDialog(currentPuzzle);
            }
        }, 700);
    }

    private void showPuzzleFailedDialog(Puzzle failedPuzzle) {
        if (isFinishing() || isDestroyed() || failedPuzzle == null) return;
        dismissActiveDialog();

        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_puzzle_failed);
        dialog.setCanceledOnTouchOutside(false);

        TextView tvSubtitle = dialog.findViewById(R.id.tvPuzzleFailedSubtitle);
        TextView tvDesc = dialog.findViewById(R.id.tvPuzzleFailedDesc);
        MaterialButton btnRetry = dialog.findViewById(R.id.btnPuzzleRetry);
        MaterialButton btnHome = dialog.findViewById(R.id.btnPuzzleHome);
        MaterialButton btnAllLevels = dialog.findViewById(R.id.btnPuzzleAllLevelsFailed);

        if (tvSubtitle != null) {
            tvSubtitle.setText("Level " + failedPuzzle.id + " • " + failedPuzzle.theme);
        }
        if (tvDesc != null) {
            int total = getPuzzleTotalPlayerMoves();
            if (isPuzzleDeviated) {
                tvDesc.setText("All " + total + " moves completed. The puzzle was not solved.");
            } else {
                tvDesc.setText("Incorrect move. Opponent Bot (" + PUZZLE_BOT_ELO + " Elo) countered decisively.");
            }
        }

        if (btnRetry != null) {
            btnRetry.setOnClickListener(v -> {
                dialog.dismiss();
                startPuzzle(failedPuzzle);
            });
        }

        if (btnHome != null) {
            btnHome.setOnClickListener(v -> {
                dialog.dismiss();
                showScreen(SCREEN_HOME);
            });
        }

        if (btnAllLevels != null) {
            btnAllLevels.setOnClickListener(v -> {
                dialog.dismiss();
                showScreen(SCREEN_PUZZLES_LIST);
            });
        }

        showCustomDialog(dialog);
    }

    private void showPuzzleSolvedDialog(Puzzle solvedPuzzle) {
        if (isFinishing() || isDestroyed() || solvedPuzzle == null) return;
        dismissActiveDialog();

        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_puzzle_solved);
        dialog.setCanceledOnTouchOutside(false);

        TextView tvSubtitle = dialog.findViewById(R.id.tvPuzzleSolvedSubtitle);
        TextView tvNextUnlock = dialog.findViewById(R.id.tvPuzzleNextUnlock);
        MaterialButton btnNext = dialog.findViewById(R.id.btnPuzzleNext);
        MaterialButton btnReplay = dialog.findViewById(R.id.btnPuzzleReplay);
        MaterialButton btnAllLevels = dialog.findViewById(R.id.btnPuzzleAllLevels);

        if (tvSubtitle != null) {
            tvSubtitle.setText("Level " + solvedPuzzle.id + " Completed • " + solvedPuzzle.theme);
        }

        int nextId = solvedPuzzle.id + 1;
        Puzzle nextPuzzle = PuzzleManager.getPuzzleById(this, nextId);
        if (nextPuzzle != null) {
            if (tvNextUnlock != null) {
                tvNextUnlock.setText("Level " + nextId + " Unlocked! Keep going!");
                tvNextUnlock.setVisibility(View.VISIBLE);
            }
            if (btnNext != null) {
                btnNext.setText("Next Puzzle (Level " + nextId + ")");
                btnNext.setOnClickListener(v -> {
                    dialog.dismiss();
                    startPuzzle(nextPuzzle);
                });
            }
        } else {
            if (tvNextUnlock != null) {
                tvNextUnlock.setText("🎉 Congratulations! You solved all 100 puzzles!");
                tvNextUnlock.setVisibility(View.VISIBLE);
            }
            if (btnNext != null) {
                btnNext.setText("All Levels");
                btnNext.setOnClickListener(v -> {
                    dialog.dismiss();
                    showScreen(SCREEN_PUZZLES_LIST);
                });
            }
        }

        if (btnReplay != null) {
            btnReplay.setOnClickListener(v -> {
                dialog.dismiss();
                startPuzzle(solvedPuzzle);
            });
        }

        if (btnAllLevels != null) {
            btnAllLevels.setOnClickListener(v -> {
                dialog.dismiss();
                showScreen(SCREEN_PUZZLES_LIST);
            });
        }

        showCustomDialog(dialog);
    }

    private void showConfirmExitPuzzleDialog() {
        if (isFinishing() || isDestroyed()) return;
        if (isAnyDialogShowing()) return;
        long now = SystemClock.elapsedRealtime();
        if (now - lastDialogLaunchTime < DIALOG_DEBOUNCE_MS) return;

        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_confirm_exit_puzzle);
        dialog.setCanceledOnTouchOutside(true);

        TextView tvSubtitle = dialog.findViewById(R.id.tvExitPuzzleSubtitle);
        MaterialButton btnExit = dialog.findViewById(R.id.btnExitPuzzle);
        MaterialButton btnStay = dialog.findViewById(R.id.btnStayPuzzle);

        if (tvSubtitle != null && currentPuzzle != null) {
            tvSubtitle.setText("Level " + currentPuzzle.id + " • " + currentPuzzle.theme);
        }

        if (btnStay != null) {
            btnStay.setOnClickListener(v -> dialog.dismiss());
        }

        if (btnExit != null) {
            btnExit.setOnClickListener(v -> {
                dialog.dismiss();
                showScreen(SCREEN_PUZZLES_LIST);
            });
        }

        showCustomDialog(dialog);
    }

    private void updatePuzzlesProgressUi() {
        int solvedCount = PuzzleManager.getCompletedCount(this);
        int totalCount = PuzzleManager.getTotalCount();
        if (tvPuzzlesSolvedCount != null) {
            tvPuzzlesSolvedCount.setText(solvedCount + " / " + totalCount + " Solved");
        }
        if (pbPuzzlesProgress != null) {
            pbPuzzlesProgress.setMax(totalCount);
            pbPuzzlesProgress.setProgress(solvedCount);
        }
        if (tvHomePuzzlesSubtitle != null) {
            if (solvedCount == 0) {
                tvHomePuzzlesSubtitle.setText("100 Curated Tactics • Beginner to Expert");
            } else if (solvedCount >= totalCount) {
                tvHomePuzzlesSubtitle.setText("All 100 Solved! • Master of Tactics");
            } else {
                tvHomePuzzlesSubtitle.setText(solvedCount + " / " + totalCount + " Solved • Level " + (solvedCount + 1));
            }
        }
    }

    private void updatePuzzleFilter(String filter, MaterialButton selectedBtn) {
        if (puzzleAdapter != null) {
            puzzleAdapter.setFilter(filter);
        }
        MaterialButton[] buttons = new MaterialButton[]{btnFilterAll, btnFilterBeginner, btnFilterIntermediate, btnFilterAdvanced};
        for (MaterialButton btn : buttons) {
            if (btn == null) continue;
            if (btn == selectedBtn) {
                btn.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.gold_accent)));
                btn.setTextColor(ContextCompat.getColor(this, R.color.bg_dark));
                btn.setStrokeWidth(0);
            } else {
                btn.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.surface_card)));
                btn.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
                btn.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.surface_card_border)));
                btn.setStrokeWidth((int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 1, getResources().getDisplayMetrics()));
            }
        }
    }
}
