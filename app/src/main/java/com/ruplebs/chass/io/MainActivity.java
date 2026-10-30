package com.ruplebs.chass.io;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.app.Dialog;
import android.content.Context;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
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
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity implements ChessBoardView.BoardListener {

    public static final int MODE_PC_VS_PLAYER = 0;
    public static final int MODE_TWO_PLAYER = 1;

    public static final int SCREEN_HOME = 0;
    public static final int SCREEN_GAME = 1;
    public static final int SCREEN_SETTINGS = 2;
    public static final int SCREEN_LEADERBOARD = 3;
    public static final int SCREEN_PROFILE_SETUP = 4;

    private static final String PREFS_NAME = "chass_prefs";
    private static final String KEY_SOUND = "sound_enabled";
    private static final String KEY_HAPTIC = "haptic_enabled";
    private static final String KEY_THEME = "board_theme";
    private static final String KEY_PIECES_THEME = "pieces_theme";
    private static final String KEY_ANIMATIONS = "animations_enabled";
    private static final String KEY_ARROW = "arrow_enabled";
    public static final String KEY_HIGHLIGHT_LAST_MOVE = "highlight_last_move";
    public static final String KEY_SHOW_LEGAL_MOVE_DOTS = "show_legal_move_dots";
    public static final String KEY_SHOW_COORDINATES = "show_coordinates";
    public static final String KEY_CHECK_INDICATOR = "check_indicator";
    public static final String KEY_ALWAYS_PROMOTE_QUEEN = "always_promote_queen";
    public static final String KEY_SHOW_ARROW_MOVE = "show_arrow_move";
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
    private TextView tvStatPlayed;
    private TextView tvStatWins;
    private TextView tvStatLosses;
    private TextView tvStatDraws;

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
    private SwitchMaterial switchShowArrowToMove;
    private SwitchMaterial switchSound;
    private SwitchMaterial switchVibration;

    private boolean highlightLastMove = true;
    private boolean showLegalMoveDots = true;
    private boolean showCoordinates = true;
    private boolean checkIndicator = true;
    private boolean alwaysPromoteToQueen = false;
    private boolean showArrowToMove = false;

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
        showArrowToMove = prefs.getBoolean(KEY_SHOW_ARROW_MOVE, prefs.getBoolean(KEY_ARROW, false));
        engineElo = progressToElo(eloToProgress(prefs.getInt(KEY_ELO, 1400)));
        gameMode = prefs.getInt(KEY_MODE, MODE_PC_VS_PLAYER);

        soundManager = new SoundManager(this);
        soundManager.setEnabled(soundEnabled);

        try {
            vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        } catch (Exception ignored) {}

        game = new ChessGame();

        initViews();
        setupListeners();

        // Apply saved visual preferences to ChessBoardView
        chessBoardView.setThemeIndex(themeIdx);
        chessBoardView.setPieceThemeIndex(pieceIdx);
        chessBoardView.setAnimationsEnabled(animsEnabled);
        chessBoardView.setHighlightLastMove(highlightLastMove);
        chessBoardView.setShowLegalMoveDots(showLegalMoveDots);
        chessBoardView.setShowCoordinates(showCoordinates);
        chessBoardView.setShowCheckIndicator(checkIndicator);
        chessBoardView.setAlwaysPromoteToQueen(alwaysPromoteToQueen);
        chessBoardView.setShowArrowToMove(showArrowToMove);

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
        tvStatPlayed = findViewById(R.id.tvStatPlayed);
        tvStatWins = findViewById(R.id.tvStatWins);
        tvStatLosses = findViewById(R.id.tvStatLosses);
        tvStatDraws = findViewById(R.id.tvStatDraws);

        // Game Screen Views
        chessBoardView = findViewById(R.id.chessBoardView);
        chessBoardView.setGame(game);
        chessBoardView.setBoardListener(this);

        cardTopPlayer = findViewById(R.id.cardTopPlayer);
        ivTopAvatar = findViewById(R.id.ivTopAvatar);
        tvTopName = findViewById(R.id.tvTopName);
        tvTopDiff = findViewById(R.id.tvTopDiff);
        tvTopStatus = findViewById(R.id.tvTopStatus);
        layoutTopCapturedContainer = findViewById(R.id.layoutTopCapturedContainer);
        layoutTopCapturedRow1 = findViewById(R.id.layoutTopCapturedRow1);
        layoutTopCapturedRow2 = findViewById(R.id.layoutTopCapturedRow2);

        cardBottomPlayer = findViewById(R.id.cardBottomPlayer);
        ivBottomAvatar = findViewById(R.id.ivBottomAvatar);
        tvBottomName = findViewById(R.id.tvBottomName);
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
        switchShowArrowToMove = findViewById(R.id.switchShowArrowToMove);
        switchAnimations = findViewById(R.id.switchAnimations);
        switchSound = findViewById(R.id.switchSound);
        switchVibration = findViewById(R.id.switchVibration);

        updateSoundButtonIcon();
    }

    private void setupListeners() {
        // Top Bar Navigation
        btnTopBack.setOnClickListener(v -> {
            if (currentScreen == SCREEN_GAME && game != null && !game.isGameOver()) {
                showConfirmExitGameDialog();
            } else {
                showScreen(SCREEN_HOME);
            }
        });
        btnTopProfileAvatar.setOnClickListener(v -> showProfileDialog());
        MaterialButton btnHomeEditProfile = findViewById(R.id.btnHomeEditProfile);
        if (btnHomeEditProfile != null) {
            btnHomeEditProfile.setOnClickListener(v -> showProfileDialog());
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
        cardModeAi.setOnClickListener(v -> showAiSetupDialog());
        cardModePassAndPlay.setOnClickListener(v -> {
            startNewGame(MODE_TWO_PLAYER, ChessGame.Side.WHITE, engineElo, true);
            showScreen(SCREEN_GAME);
        });
        btnHomeResumeMatch.setOnClickListener(v -> showScreen(SCREEN_GAME));

        // Game Screen Controls
        btnNewGame.setOnClickListener(v -> showNewGameDialog());
        btnUndo.setOnClickListener(v -> handleUndo());
        btnFlip.setOnClickListener(v -> chessBoardView.setFlipped(!chessBoardView.isFlipped()));
        if (btnResign != null) {
            btnResign.setOnClickListener(v -> showResignDialog());
        }

        // Settings Screen Controls
        btnSelectBoardTheme.setOnClickListener(v -> showBoardSelectionDialog());
        btnSelectPieceTheme.setOnClickListener(v -> showPieceSelectionDialog());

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

        switchShowArrowToMove.setOnCheckedChangeListener((btn, isChecked) -> {
            showArrowToMove = isChecked;
            chessBoardView.setShowArrowToMove(isChecked);
            savePrefBoolean(KEY_SHOW_ARROW_MOVE, isChecked);
            updateMoveHintArrow();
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
            savePrefBoolean(KEY_HAPTIC, isChecked);
        });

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
            boolean hasActiveGame = !game.getHistory().isEmpty() && !game.isGameOver();
            homeActiveMatchPanel.setVisibility(hasActiveGame ? View.VISIBLE : View.GONE);
            if (hasActiveGame) {
                int moves = (game.getHistory().size() + 1) / 2;
                String turn = (game.sideToMove() == ChessGame.Side.WHITE) ? "White" : "Black";
                tvHomeActiveDetail.setText("Move " + moves + " • " + turn + " to move");
            }
            updateHomeAiSubtitle();
            refreshStatsUi();
            updateProfileUi(AuthManager.getInstance().getCurrentProfile());
        } else if (screen == SCREEN_GAME) {
            btnTopBack.setVisibility(View.VISIBLE);
            ivBrandIcon.setVisibility(View.GONE);
            btnTopProfileAvatar.setVisibility(View.GONE);
            tvAppTitle.setText(gameMode == MODE_PC_VS_PLAYER ? "vs Computer" : "2-Player Match");
            chessBoardView.invalidate();
            stopCrownAnimation();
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

    private void toggleSound() {
        boolean newState = !soundManager.isEnabled();
        soundManager.setEnabled(newState);
        switchSound.setChecked(newState);
        savePrefBoolean(KEY_SOUND, newState);
        updateSoundButtonIcon();
        Toast.makeText(this, newState ? "Sound enabled" : "Sound muted", Toast.LENGTH_SHORT).show();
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
        if (switchShowArrowToMove != null) switchShowArrowToMove.setChecked(showArrowToMove);
        if (switchAnimations != null) switchAnimations.setChecked(anims);
        if (switchSound != null) switchSound.setChecked(sound);
        if (switchVibration != null) switchVibration.setChecked(haptic);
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
            DisplayMetrics dm = getResources().getDisplayMetrics();
            int screenWidth = dm.widthPixels;
            // 92% of screen width on phones, capped at 400dp on tablets
            int targetWidth = (int) (screenWidth * 0.92f);
            int maxWidth = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 400, dm);
            int finalWidth = Math.min(targetWidth, maxWidth);

            window.setLayout(finalWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.CENTER);
        }
    }

    private void showCustomDialog(Dialog dialog) {
        if (isFinishing() || isDestroyed() || dialog == null) return;
        setupDialogWindow(dialog);
        dialog.setOnShowListener(d -> setupDialogWindow(dialog));
        dialog.show();
    }

    private void showBoardSelectionDialog() {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_select_board);

        TextView btnClose = dialog.findViewById(R.id.btnCloseBoardDialog);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        int[] cardIds = {
                R.id.cardBoardTheme0, R.id.cardBoardTheme1, R.id.cardBoardTheme2, R.id.cardBoardTheme3,
                R.id.cardBoardTheme4, R.id.cardBoardTheme5, R.id.cardBoardTheme6, R.id.cardBoardTheme7
        };
        int[] miniIds = {
                R.id.miniBoard0, R.id.miniBoard1, R.id.miniBoard2, R.id.miniBoard3,
                R.id.miniBoard4, R.id.miniBoard5, R.id.miniBoard6, R.id.miniBoard7
        };
        int[] checkIds = {
                R.id.ivCheckBoard0, R.id.ivCheckBoard1, R.id.ivCheckBoard2, R.id.ivCheckBoard3,
                R.id.ivCheckBoard4, R.id.ivCheckBoard5, R.id.ivCheckBoard6, R.id.ivCheckBoard7
        };
        int[] nameIds = {
                R.id.tvBoardName0, R.id.tvBoardName1, R.id.tvBoardName2, R.id.tvBoardName3,
                R.id.tvBoardName4, R.id.tvBoardName5, R.id.tvBoardName6, R.id.tvBoardName7
        };

        int activeColor = ContextCompat.getColor(this, R.color.gold_accent);
        int inactiveColor = ContextCompat.getColor(this, R.color.text_secondary);

        for (int i = 0; i < 8; i++) {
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
                    selectBoardTheme(index);
                    dialog.dismiss();
                });
            }
        }

        showCustomDialog(dialog);
    }

    private void showPieceSelectionDialog() {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_select_pieces);

        TextView btnClose = dialog.findViewById(R.id.btnClosePiecesDialog);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        int[] cardIds = {
                R.id.cardPieceTheme0, R.id.cardPieceTheme1, R.id.cardPieceTheme2, R.id.cardPieceTheme3, R.id.cardPieceTheme4
        };
        int[] checkIds = {
                R.id.ivCheckPiece0, R.id.ivCheckPiece1, R.id.ivCheckPiece2, R.id.ivCheckPiece3, R.id.ivCheckPiece4
        };
        int[] nameIds = {
                R.id.tvPieceName0, R.id.tvPieceName1, R.id.tvPieceName2, R.id.tvPieceName3, R.id.tvPieceName4
        };

        int activeColor = ContextCompat.getColor(this, R.color.gold_accent);
        int inactiveColor = ContextCompat.getColor(this, R.color.text_secondary);

        for (int i = 0; i < PieceThemeManager.THEME_COUNT; i++) {
            final int index = i;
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
                    selectPieceTheme(index);
                    dialog.dismiss();
                });
            }
        }

        showCustomDialog(dialog);
    }

    private void refreshStatsUi() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        tvStatPlayed.setText(String.valueOf(prefs.getInt(KEY_STAT_PLAYED, 0)));
        tvStatWins.setText(String.valueOf(prefs.getInt(KEY_STAT_WINS, 0)));
        tvStatLosses.setText(String.valueOf(prefs.getInt(KEY_STAT_LOSSES, 0)));
        tvStatDraws.setText(String.valueOf(prefs.getInt(KEY_STAT_DRAWS, 0)));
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

        updateUi();

        if (notifyBanner) {
            if (gameMode == MODE_PC_VS_PLAYER) {
                if (humanSide == ChessGame.Side.WHITE) {
                    showBanner(R.drawable.ic_circle_status, R.color.green_accent,
                            "Game Started — You play White. Select a piece to move", R.drawable.bg_banner_normal);
                } else {
                    showBanner(R.drawable.ic_robot, R.color.gold_accent,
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

        // Player Labels and Avatars
        if (isAiMode) {
            tvTopName.setText("Computer (" + engineElo + " Elo)");
            ivTopAvatar.setImageResource(R.drawable.ic_robot);
            tvBottomName.setText(humanSide == ChessGame.Side.WHITE ? "You (White)" : "You (Black)");
            ivBottomAvatar.setImageResource(R.drawable.ic_person);
        } else {
            tvTopName.setText("Player 2 (Black)");
            ivTopAvatar.setImageResource(R.drawable.ic_person);
            tvBottomName.setText("Player 1 (White)");
            ivBottomAvatar.setImageResource(R.drawable.ic_person);
        }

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
            if (isAiMode) {
                isTopTurn = (game.sideToMove() != humanSide);
            } else {
                isTopTurn = !isWhiteTurn; // Black is player 2 (top)
            }

            if (isTopTurn) {
                if (cardTopPlayer != null) cardTopPlayer.setBackgroundResource(R.drawable.bg_player_card_active);
                if (cardBottomPlayer != null) cardBottomPlayer.setBackgroundResource(R.drawable.bg_player_card_inactive);
                tvTopStatus.setVisibility(View.VISIBLE);
                if (isAiMode) {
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
                String statusText = game.isCheck() ? "Check!" : (isAiMode ? "Your turn" : "To move");
                tvTurnIndicator.setText(statusText);
                tvTurnIndicator.setTextColor(ContextCompat.getColor(this, game.isCheck() ? R.color.red_accent : R.color.green_accent));
                tvTopStatus.setVisibility(View.GONE);
            }

            boolean isHumanTurn = !isAiMode || (game.sideToMove() == humanSide);
            chessBoardView.setInputEnabled(isHumanTurn);
        }

        // Move History List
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
        if (hsvMoveHistory != null) {
            hsvMoveHistory.post(() -> hsvMoveHistory.fullScroll(View.FOCUS_RIGHT));
        }

        chessBoardView.invalidate();
        updateMoveHintArrow();
    }

    private void updateMoveHintArrow() {
        if (!showArrowToMove || game == null || game.isGameOver()) {
            chessBoardView.clearHintMove();
            return;
        }

        aiExecutor.execute(() -> {
            try {
                String bestUci = ChessEngine.computeBestMove(game, 1000);
                if (bestUci != null && bestUci.length() >= 4) {
                    int from = ChessGame.parse(bestUci.substring(0, 2));
                    int to = ChessGame.parse(bestUci.substring(2, 4));
                    mainHandler.post(() -> {
                        if (showArrowToMove && game != null && !game.isGameOver()) {
                            chessBoardView.setHintMove(from, to);
                        } else {
                            chessBoardView.clearHintMove();
                        }
                    });
                } else {
                    mainHandler.post(() -> chessBoardView.clearHintMove());
                }
            } catch (Exception e) {
                mainHandler.post(() -> chessBoardView.clearHintMove());
            }
        });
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
            vibrate(220);
        } else if (event == ChessGame.MoveEvent.CHECK || game.isCheck()) {
            showBanner(R.drawable.ic_alert, R.color.red_accent,
                    "Check: " + explanation, R.drawable.bg_banner_check);
            vibrate(100);
        } else {
            showBanner(R.drawable.ic_chess, R.color.gold_accent,
                    explanation, R.drawable.bg_banner_normal);
        }
    }

    private void vibrate(long ms) {
        if (!hapticEnabled) return;
        if (vibrator != null && vibrator.hasVibrator()) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    vibrator.vibrate(ms);
                }
            } catch (Exception ignored) {}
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
            int resId = getPieceDrawableResForCurrentTheme(piece);
            if (resId == 0) continue;

            ImageView iv = new ImageView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(iconSize, iconSize);
            lp.setMarginEnd(iconMargin);
            iv.setLayoutParams(lp);
            iv.setImageResource(resId);
            iv.setContentDescription("Captured piece");

            if (i < 8) {
                row1.addView(iv);
            } else if (i < 16) {
                row2.addView(iv);
            } else {
                row2.addView(iv);
            }
        }
    }

    private String buildCapturedString(List<Character> list) {
        if (list == null || list.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (char c : list) {
            sb.append(Character.toUpperCase(c)).append(" ");
        }
        return sb.toString().trim();
    }

    @Override
    public void onMoveCompleted(ChessGame.MoveEvent event) {
        soundManager.play(event);
        if (event == ChessGame.MoveEvent.CHECK || event == ChessGame.MoveEvent.CHECKMATE) {
            vibrate(120);
        } else if (event == ChessGame.MoveEvent.CAPTURE) {
            vibrate(40);
        }

        updateUi();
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
        showBanner(R.drawable.ic_robot, R.color.gold_accent,
                "Computer is thinking (" + engineElo + " Elo)...", R.drawable.bg_banner_thinking);

        aiExecutor.execute(() -> {
            long startTime = System.currentTimeMillis();
            String bestUci = ChessEngine.computeBestMove(game, engineElo);
            long elapsed = System.currentTimeMillis() - startTime;

            long targetDelay = 700;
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
                            if (event == ChessGame.MoveEvent.CHECK || event == ChessGame.MoveEvent.CHECKMATE) {
                                vibrate(120);
                            } else if (event == ChessGame.MoveEvent.CAPTURE) {
                                vibrate(40);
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
                lastMatchDelta = LeaderboardRepository.calculateMatchPointsDelta(isHumanWin, isDraw, engineElo);
                lastMatchNewRating = Math.max(100L, Math.min(9999L, lastMatchPreviousRating + lastMatchDelta));

                LeaderboardRepository.getInstance(this).recordMatchResult(isHumanWin, isDraw, engineElo, new LeaderboardRepository.ScoreSyncCallback() {
                    @Override
                    public void onScoreUpdated(long newScore, int delta) {
                        mainHandler.post(() -> {
                            updateProfileUi(AuthManager.getInstance().getCurrentProfile());
                        });
                    }

                    @Override
                    public void onError(String errorMessage) {}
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

        refreshStatsUi();
    }

    private void showNewGameDialog() {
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
            startNewGame(selectedMode, side, chosenElo, true);
            showScreen(SCREEN_GAME);
        });

        showCustomDialog(dialog);
    }

    private void showResignDialog() {
        if (game == null || game.isGameOver()) {
            Toast.makeText(this, "No active match to resign", Toast.LENGTH_SHORT).show();
            return;
        }

        String title = "Resign Game?";
        String message = (gameMode == MODE_PC_VS_PLAYER)
                ? "Are you sure you want to resign against Computer?"
                : (game.sideToMove() == ChessGame.Side.WHITE ? "Player 1 (White)" : "Player 2 (Black)") + " will resign.";

        new MaterialAlertDialogBuilder(this)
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
                .show();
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
                lastMatchDelta = LeaderboardRepository.calculateMatchPointsDelta(isHumanWin, isDraw, engineElo);
                lastMatchNewRating = Math.max(100L, Math.min(9999L, lastMatchPreviousRating + lastMatchDelta));

                LeaderboardRepository.getInstance(this).recordMatchResult(isHumanWin, isDraw, engineElo, new LeaderboardRepository.ScoreSyncCallback() {
                    @Override
                    public void onScoreUpdated(long newScore, int delta) {
                        mainHandler.post(() -> {
                            updateProfileUi(AuthManager.getInstance().getCurrentProfile());
                        });
                    }

                    @Override
                    public void onError(String errorMessage) {}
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
        if (currentScreen == SCREEN_GAME && game != null && !game.isGameOver()) {
            showConfirmExitGameDialog();
        } else if (currentScreen != SCREEN_HOME) {
            showScreen(SCREEN_HOME);
        } else {
            super.onBackPressed();
        }
    }

    private void savePrefBoolean(String key, boolean value) {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit().putBoolean(key, value).apply();
    }

    private void savePrefInt(String key, int value) {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit().putInt(key, value).apply();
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
                            if (cachedScore >= 100L && profile.getCurrentSeasonScore() == PlayerProfile.DEFAULT_RATING && cachedScore != PlayerProfile.DEFAULT_RATING) {
                                profile.setCurrentSeasonScore(cachedScore);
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
                    } else {
                        updateProfileUi(profile);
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

        // Text change clears errors
        if (etName != null) {
            etName.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    if (tilName != null) tilName.setError(null);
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

        showCustomDialog(dialog);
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
        if (hapticEnabled && vibrator != null) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    vibrator.vibrate(50);
                }
            } catch (Exception ignored) {}
        }
        tvSetupErrorMessage.setText(message);
        layoutSetupError.setVisibility(View.VISIBLE);
    }

    private void showAiSetupDialog() {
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
                    Toast.makeText(MainActivity.this, "Switched to Guest Account", Toast.LENGTH_SHORT).show();
                });
            });
        });

        showCustomDialog(dialog);
    }

    private void showConfirmExitGameDialog() {
        if (isFinishing() || isDestroyed()) return;
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_confirm_exit_game);

        TextView btnClose = dialog.findViewById(R.id.btnCloseExitGame);
        MaterialButton btnCancel = dialog.findViewById(R.id.btnCancelExitGame);
        MaterialButton btnConfirm = dialog.findViewById(R.id.btnConfirmExitGame);

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }
        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> dialog.dismiss());
        }
        if (btnConfirm != null) {
            btnConfirm.setOnClickListener(v -> {
                dialog.dismiss();
                showScreen(SCREEN_HOME);
            });
        }

        showCustomDialog(dialog);
    }
}
