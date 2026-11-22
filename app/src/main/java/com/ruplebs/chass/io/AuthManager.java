package com.ruplebs.chass.io;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

/**
 * Manages Firebase Authentication lifecycle:
 * - Anonymous Guest Login (Zero friction, instant local-friendly auth)
 * - Google Sign-In with Seamless Account Linking (Preserves game history & points)
 * - Safe Collision Resolution (Handles existing Google accounts gracefully)
 * - Strict Privacy (Emails are never exposed publicly)
 */
public class AuthManager {

    private static final String TAG = "AuthManager";
    public static final int RC_GOOGLE_SIGN_IN = 9001;

    public static final String PREFS_NAME = "chass_prefs";
    public static final String PREF_GUEST_NAME = "guest_backup_name";
    public static final String PREF_GUEST_PLAYER_UID = "guest_backup_player_uid";
    public static final String PREF_GUEST_COUNTRY = "guest_backup_country";
    public static final String PREF_GUEST_LEVEL = "guest_backup_level";
    public static final String PREF_GUEST_RATING = "guest_backup_rating";
    public static final String PREF_GUEST_WINS = "guest_backup_wins";
    public static final String PREF_GUEST_LOSSES = "guest_backup_losses";
    public static final String PREF_GUEST_DRAWS = "guest_backup_draws";
    public static final String PREF_GUEST_COMPLETED = "guest_backup_completed";
    public static final String PREF_GUEST_AVATAR = "guest_backup_avatar";

    private static AuthManager sInstance;

    private final FirebaseAuth mAuth;
    private final FirebaseFirestore mDb;
    private GoogleSignInClient mGoogleSignInClient;
    private PlayerProfile mCurrentProfile;
    private AuthListener mListener;
    private Context mAppContext;
    /** Guards against concurrent sign-in attempts (e.g., double-tap on Google button). */
    private volatile boolean mSignInInProgress = false;

    public interface AuthListener {
        void onAuthStateChanged(FirebaseUser user, PlayerProfile profile);
        void onAuthError(String errorMessage);
    }

    public interface ProfileCallback {
        void onSuccess(PlayerProfile profile);
        void onFailure(Exception e);
    }

    public interface SignOutCallback {
        void onSignOutComplete();
    }

    private AuthManager() {
        mAuth = FirebaseAuth.getInstance();
        mDb = FirebaseFirestore.getInstance();
    }

    public static synchronized AuthManager getInstance() {
        if (sInstance == null) {
            sInstance = new AuthManager();
        }
        return sInstance;
    }

    public void setListener(AuthListener listener) {
        this.mListener = listener;
    }

    /**
     * Initializes GoogleSignInClient with Web Client ID from resources.
     */
    public void setupGoogleClient(Context context) {
        if (context != null) {
            this.mAppContext = context.getApplicationContext();
        }
        String webClientId = getWebClientId(context);

        GoogleSignInOptions.Builder gsoBuilder = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail();

        if (webClientId != null && !webClientId.isEmpty()) {
            gsoBuilder.requestIdToken(webClientId);
        }

        mGoogleSignInClient = GoogleSignIn.getClient(context, gsoBuilder.build());
    }

    private String getWebClientId(Context context) {
        try {
            int resId = context.getResources().getIdentifier("default_web_client_id", "string", context.getPackageName());
            if (resId != 0) {
                return context.getString(resId);
            }
        } catch (Exception e) {
            Log.w(TAG, "default_web_client_id not found in resources: " + e.getMessage());
        }
        return "1063255847337-9n3mq7umvaj7lhal7ql9mo602edrfn12.apps.googleusercontent.com";
    }

    /**
     * Auto-login on launch: Restores existing session or signs in anonymously as a Guest.
     */
    public void checkAndAutoLogin(Context context) {
        if (context != null) {
            this.mAppContext = context.getApplicationContext();
        }
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            if (user.isAnonymous()) {
                // Guest session: Load strictly from local storage (never poll or write to Firestore leaderboard)
                PlayerProfile guest = getSavedGuestProfile(context, user.getUid());
                mCurrentProfile = guest;
                notifyStateChanged(user, guest);
            } else {
                fetchOrCreateProfile(user, new ProfileCallback() {
                    @Override
                    public void onSuccess(PlayerProfile profile) {
                        mCurrentProfile = profile;
                        notifyStateChanged(user, profile);
                    }

                    @Override
                    public void onFailure(Exception e) {
                        Log.w(TAG, "Failed to fetch profile: " + e.getMessage());
                        // Create fallback local profile for Google user
                        PlayerProfile fallback = new PlayerProfile(user.getUid(), (user.getDisplayName() != null) ? user.getDisplayName() : "Player", PlayerProfile.ACCOUNT_TYPE_GOOGLE);
                        fallback.setPlayerUid(PlayerProfile.generate10DigitNumericUidForGoogleUser(user.getUid()));
                        if (mAppContext != null) {
                            SharedPreferences p = mAppContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                            long cachedElo = p.getLong("player_elo_rating_" + user.getUid(), PlayerProfile.DEFAULT_RATING);
                            fallback.setCurrentSeasonScore(Math.max(PlayerProfile.MIN_RATING, Math.min(PlayerProfile.MAX_RATING, cachedElo)));
                            fallback.setTotalWins(p.getInt("stat_wins_" + user.getUid(), 0));
                            fallback.setTotalLosses(p.getInt("stat_losses_" + user.getUid(), 0));
                            fallback.setTotalDraws(p.getInt("stat_draws_" + user.getUid(), 0));
                            fallback.setCountry(p.getString("player_country_" + user.getUid(), "India"));
                            fallback.setChessLevel(p.getString("player_level_" + user.getUid(), "Beginner"));
                            fallback.setProfileCompleted(p.getBoolean("profile_completed_" + user.getUid(), true));
                        }
                        mCurrentProfile = fallback;
                        notifyStateChanged(user, mCurrentProfile);
                    }
                });
            }
        } else {
            // No session -> Auto-create Guest Account
            signInAnonymously();
        }
    }

    /**
     * Creates an anonymous Guest account with zero user friction.
     */
    public void signInAnonymously() {
        mAuth.signInAnonymously()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful() && mAuth.getCurrentUser() != null) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        PlayerProfile guest = getSavedGuestProfile(mAppContext, user.getUid());
                        mCurrentProfile = guest;
                        notifyStateChanged(user, guest);
                    } else {
                        String err = (task.getException() != null) ? task.getException().getMessage() : "Guest login failed";
                        Log.e(TAG, "Anonymous sign-in failed: " + err);
                        if (mListener != null) {
                            mListener.onAuthError(err);
                        }
                    }
                });
    }

    /**
     * Returns Intent to trigger Google Sign-In modal.
     */
    public Intent getGoogleSignInIntent() {
        if (mGoogleSignInClient != null) {
            return mGoogleSignInClient.getSignInIntent();
        }
        return null;
    }

    /**
     * Handles the result of Google Sign-In Activity.
     * Performs account linking if user is currently a Guest, or sign-in if not.
     */
    public void handleGoogleSignInResult(Intent data, Activity activity) {
        Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(data);
        try {
            GoogleSignInAccount account = task.getResult(ApiException.class);
            if (account != null && account.getIdToken() != null) {
                linkOrSignInWithGoogle(account.getIdToken(), account.getDisplayName());
            } else {
                if (mListener != null) {
                    mListener.onAuthError("Google account details not received.");
                }
            }
        } catch (ApiException e) {
            Log.e(TAG, "Google sign in failed code=" + e.getStatusCode() + ": " + e.getMessage());
            if (mListener != null) {
                mListener.onAuthError("Google Sign-In failed: " + e.getStatusCode());
            }
        }
    }

    private void linkOrSignInWithGoogle(String idToken, String googleDisplayName) {
        if (mSignInInProgress) {
            Log.w(TAG, "Sign-in already in progress, ignoring duplicate request.");
            return;
        }
        mSignInInProgress = true;

        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        FirebaseUser currentUser = mAuth.getCurrentUser();

        if (currentUser != null && currentUser.isAnonymous()) {
            final String orphanUid = currentUser.getUid();
            // Preserve the current guest profile before linking or switching accounts
            if (mCurrentProfile != null && !mCurrentProfile.isGoogleAccount()) {
                backupGuestProfile(mAppContext, mCurrentProfile);
            }
            // Attempt to link current anonymous Guest account to Google
            currentUser.linkWithCredential(credential)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            // Linking succeeded! Upgrade profile from guest to google
                            FirebaseUser updatedUser = task.getResult().getUser();
                            upgradeProfileToGoogle(updatedUser, googleDisplayName);
                        } else {
                            Exception exception = task.getException();
                            if (exception instanceof FirebaseAuthUserCollisionException) {
                                // Account collision: Google account already belongs to another user.
                                // Clean up the orphaned anonymous Firestore document.
                                Log.i(TAG, "Account collision detected. Cleaning orphan " + orphanUid + " and signing in with Google.");
                                cleanupOrphanProfile(orphanUid);
                                signInDirectWithCredential(credential, googleDisplayName);
                            } else {
                                mSignInInProgress = false;
                                String err = (exception != null) ? exception.getMessage() : "Linking failed";
                                Log.e(TAG, "Link failed: " + err);
                                if (mListener != null) {
                                    mListener.onAuthError(err);
                                }
                            }
                        }
                    });
        } else {
            // Normal sign in
            signInDirectWithCredential(credential, googleDisplayName);
        }
    }

    private void signInDirectWithCredential(AuthCredential credential, String googleDisplayName) {
        mAuth.signInWithCredential(credential)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful() && task.getResult() != null) {
                        FirebaseUser user = task.getResult().getUser();
                        fetchOrCreateProfile(user, new ProfileCallback() {
                            @Override
                            public void onSuccess(PlayerProfile profile) {
                                if (!profile.isGoogleAccount()) {
                                    upgradeProfileToGoogle(user, googleDisplayName);
                                } else {
                                    mSignInInProgress = false;
                                    mCurrentProfile = profile;
                                    notifyStateChanged(user, profile);
                                }
                            }

                            @Override
                            public void onFailure(Exception e) {
                                upgradeProfileToGoogle(user, googleDisplayName);
                            }
                        });
                    } else {
                        mSignInInProgress = false;
                        String err = (task.getException() != null) ? task.getException().getMessage() : "Sign-in failed";
                        if (mListener != null) {
                            mListener.onAuthError(err);
                        }
                    }
                });
    }

    private void upgradeProfileToGoogle(FirebaseUser user, String googleDisplayName) {
        if (user == null) {
            mSignInInProgress = false;
            return;
        }
        String name = (googleDisplayName != null && !googleDisplayName.trim().isEmpty())
                ? googleDisplayName.trim()
                : "Player-" + user.getUid().substring(0, Math.min(4, user.getUid().length()));

        // Enforce displayName length limit to match Firestore security rules (max 50 chars)
        if (name.length() > 50) {
            name = name.substring(0, 50);
        }

        String permanentUid = (mCurrentProfile != null && mCurrentProfile.getPlayerUid() != null && mCurrentProfile.getPlayerUid().length() == 10)
                ? mCurrentProfile.getPlayerUid()
                : PlayerProfile.generate10DigitNumericUidForGoogleUser(user.getUid());

        if (mCurrentProfile == null) {
            mCurrentProfile = new PlayerProfile(user.getUid(), name, PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        } else {
            mCurrentProfile.setUid(user.getUid());
            mCurrentProfile.setDisplayName(name);
            mCurrentProfile.setAccountType(PlayerProfile.ACCOUNT_TYPE_GOOGLE);
            mCurrentProfile.setUpdatedAt(System.currentTimeMillis());
        }
        mCurrentProfile.setPlayerUid(permanentUid);

        if (mAppContext != null) {
            mAppContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                    .putString("player_numeric_uid_" + user.getUid(), permanentUid)
                    .apply();
            // Sync puzzle progression to upgraded profile
            PuzzleManager.syncWithCloud(mAppContext, user.getUid(), mCurrentProfile);
        }

        saveProfile(mCurrentProfile, new ProfileCallback() {
            @Override
            public void onSuccess(PlayerProfile profile) {
                mSignInInProgress = false;
                mCurrentProfile = profile;
                notifyStateChanged(user, profile);
            }

            @Override
            public void onFailure(Exception e) {
                mSignInInProgress = false;
                Log.w(TAG, "Failed to upgrade profile to Google: " + e.getMessage());
                notifyStateChanged(user, mCurrentProfile);
            }
        });
    }

    /**
     * Attempts to remove the orphaned anonymous player document from Firestore after a collision.
     * NOTE: Current Firestore rules (allow delete: if false) will reject this call. The failure is
     * silently logged. Orphaned guest documents are benign (they decay from the leaderboard on
     * season rollover) and can be batch-cleaned from Firebase Console if needed. If server-side
     * cleanup is ever added (e.g., via Cloud Functions on Blaze plan), this client-side attempt
     * can be removed.
     */
    private void cleanupOrphanProfile(String orphanUid) {
        if (orphanUid == null || orphanUid.isEmpty()) return;
        mDb.collection("players").document(orphanUid).delete()
                .addOnSuccessListener(aVoid -> Log.i(TAG, "Orphan profile " + orphanUid + " cleaned up."))
                .addOnFailureListener(e -> Log.w(TAG, "Failed to clean orphan " + orphanUid + ": " + e.getMessage()));
    }

    /**
     * Fetches the player document from Firestore for verified Google accounts, or loads locally for guests.
     */
    public void fetchOrCreateProfile(@NonNull FirebaseUser user, ProfileCallback callback) {
        if (user.isAnonymous()) {
            // Guests are strictly maintained locally and NEVER poll or write to Firestore
            PlayerProfile guest = getSavedGuestProfile(mAppContext, user.getUid());
            mCurrentProfile = guest;
            if (callback != null) callback.onSuccess(guest);
            return;
        }

        DocumentReference docRef = mDb.collection("players").document(user.getUid());
        docRef.get().addOnCompleteListener(task -> {
            if (task.isSuccessful() && task.getResult() != null && task.getResult().exists()) {
                PlayerProfile profile = PlayerProfile.fromMap(user.getUid(), task.getResult().getData());

                // Google Accounts: Ensure permanent 10-digit UID is assigned & persisted
                if (profile.getPlayerUid() == null || profile.getPlayerUid().length() != 10) {
                    String googleUid = PlayerProfile.generate10DigitNumericUidForGoogleUser(user.getUid());
                    profile.setPlayerUid(googleUid);
                    profile.setUpdatedAt(System.currentTimeMillis());
                    saveProfile(profile, null);
                }

                // Check for season rollover: update season ID without wiping earned rating!
                String currentSeason = SeasonManager.getCurrentSeasonId();
                if (!currentSeason.equals(profile.getCurrentSeasonId())) {
                    profile.setCurrentSeasonId(currentSeason);
                    profile.setUpdatedAt(System.currentTimeMillis());
                    saveProfile(profile, null);
                }

                // Restore/sync puzzle progress with Cloud
                if (mAppContext != null) {
                    PuzzleManager.syncWithCloud(mAppContext, user.getUid(), profile);
                }

                // Synchronize with local cache: check if offline games were played
                if (mAppContext != null) {
                    SharedPreferences p = mAppContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                    long localScore = p.getLong("player_elo_rating_" + user.getUid(), -1L);
                    int localWins = p.getInt("stat_wins_" + user.getUid(), -1);
                    int localLosses = p.getInt("stat_losses_" + user.getUid(), -1);
                    int localDraws = p.getInt("stat_draws_" + user.getUid(), -1);

                    int localGames = (localWins >= 0 ? localWins : 0) + (localLosses >= 0 ? localLosses : 0) + (localDraws >= 0 ? localDraws : 0);
                    int serverGames = profile.getTotalWins() + profile.getTotalLosses() + profile.getTotalDraws();

                    if (localGames > serverGames && localScore >= 0L) {
                        // Offline games were played locally: sync local rating & stats to Firestore
                        profile.setCurrentSeasonScore(Math.max(PlayerProfile.MIN_RATING, Math.min(PlayerProfile.MAX_RATING, localScore)));
                        if (localWins >= 0) profile.setTotalWins(localWins);
                        if (localLosses >= 0) profile.setTotalLosses(localLosses);
                        if (localDraws >= 0) profile.setTotalDraws(localDraws);
                        profile.setUpdatedAt(System.currentTimeMillis());
                        saveProfile(profile, null);
                    } else {
                        // Server is up to date: store server score & stats in local cache
                        p.edit()
                                .putLong("player_elo_rating_" + user.getUid(), profile.getCurrentSeasonScore())
                                .putInt("stat_wins_" + user.getUid(), profile.getTotalWins())
                                .putInt("stat_losses_" + user.getUid(), profile.getTotalLosses())
                                .putInt("stat_draws_" + user.getUid(), profile.getTotalDraws())
                                .putInt("stat_played_" + user.getUid(), profile.getTotalWins() + profile.getTotalLosses() + profile.getTotalDraws())
                                .apply();
                    }

                    // Restore user profile & account settings to local cache
                    p.edit()
                            .putBoolean("profile_completed_" + user.getUid(), profile.isProfileCompleted())
                            .putString("player_numeric_uid_" + user.getUid(), profile.getPlayerUid())
                            .putString("player_name_" + user.getUid(), profile.getDisplayName())
                            .putString("player_country_" + user.getUid(), profile.getCountry())
                            .putString("player_level_" + user.getUid(), profile.getChessLevel())
                            .putString("player_avatar_" + user.getUid(), profile.getAvatarId())
                            .putBoolean("sound_enabled", profile.isSoundEnabled())
                            .putBoolean("haptic_enabled", profile.isHapticEnabled())
                            .putInt("board_theme", profile.getBoardThemeIndex())
                            .putInt("pieces_theme", profile.getPieceThemeIndex())
                            .putBoolean("animations_enabled", profile.isAnimationsEnabled())
                            .putBoolean("highlight_last_move", profile.isHighlightLastMove())
                            .putBoolean("show_legal_move_dots", profile.isShowLegalMoveDots())
                            .putBoolean("show_coordinates", profile.isShowCoordinates())
                            .putBoolean("check_indicator", profile.isCheckIndicator())
                            .putBoolean("always_promote_queen", profile.isAlwaysPromoteToQueen())
                            .apply();
                }

                profile.setCurrentSeasonScore(Math.max(PlayerProfile.MIN_RATING, Math.min(PlayerProfile.MAX_RATING, profile.getCurrentSeasonScore())));
                if (callback != null) callback.onSuccess(profile);
            } else {
                // Document does not exist: Create initial Google account document with 250 base rating
                String displayName = (user.getDisplayName() != null && !user.getDisplayName().trim().isEmpty())
                        ? user.getDisplayName().trim()
                        : "Player-" + user.getUid().substring(0, Math.min(4, user.getUid().length()));

                PlayerProfile newProfile = new PlayerProfile(user.getUid(), displayName, PlayerProfile.ACCOUNT_TYPE_GOOGLE);
                newProfile.setPlayerUid(PlayerProfile.generate10DigitNumericUidForGoogleUser(user.getUid()));
                newProfile.setCurrentSeasonScore(PlayerProfile.DEFAULT_RATING);

                if (mAppContext != null) {
                    SharedPreferences p = mAppContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                    newProfile.setSoundEnabled(p.getBoolean("sound_enabled", true));
                    newProfile.setHapticEnabled(p.getBoolean("haptic_enabled", true));
                    newProfile.setBoardThemeIndex(p.getInt("board_theme", 0));
                    newProfile.setPieceThemeIndex(p.getInt("pieces_theme", 0));
                    newProfile.setAnimationsEnabled(p.getBoolean("animations_enabled", true));
                    newProfile.setHighlightLastMove(p.getBoolean("highlight_last_move", true));
                    newProfile.setShowLegalMoveDots(p.getBoolean("show_legal_move_dots", true));
                    newProfile.setShowCoordinates(p.getBoolean("show_coordinates", true));
                    newProfile.setCheckIndicator(p.getBoolean("check_indicator", true));
                    newProfile.setAlwaysPromoteToQueen(p.getBoolean("always_promote_queen", false));

                    p.edit()
                            .putLong("player_elo_rating_" + user.getUid(), PlayerProfile.DEFAULT_RATING)
                            .putString("player_numeric_uid_" + user.getUid(), newProfile.getPlayerUid())
                            .apply();

                    // Sync any existing local puzzle progress to newly created Google account profile
                    PuzzleManager.syncWithCloud(mAppContext, user.getUid(), newProfile);
                }

                saveProfile(newProfile, callback);
            }
        });
    }

    /**
     * Persists the player profile to Firestore.
     * Strictly restricted to Google accounts; guest accounts are never written to Firestore.
     */
    public void saveProfile(PlayerProfile profile, ProfileCallback callback) {
        if (profile == null || profile.getUid().isEmpty()) return;

        // GUEST ACCOUNTS: Never write guest profiles to Firestore 'players' collection
        if (!profile.isGoogleAccount()) {
            if (callback != null) callback.onSuccess(profile);
            return;
        }

        profile.setUpdatedAt(System.currentTimeMillis());
        mDb.collection("players").document(profile.getUid())
                .set(profile.toMap(), SetOptions.merge())
                .addOnSuccessListener(aVoid -> {
                    if (callback != null) callback.onSuccess(profile);
                })
                .addOnFailureListener(e -> {
                    Log.w(TAG, "Error saving profile to Firestore: " + e.getMessage());
                    if (callback != null) callback.onFailure(e);
                });
    }

    /**
     * Signs out of Google and Firebase Auth, then seamlessly restores the user's previous Guest account.
     * Properly awaits Google signOut completion to avoid race conditions.
     */
    public void signOut(Context context) {
        signOut(context, null);
    }

    public void signOut(Context context, @Nullable SignOutCallback callback) {
        mCurrentProfile = null;
        if (context != null) {
            this.mAppContext = context.getApplicationContext();
        }
        if (mGoogleSignInClient != null) {
            mGoogleSignInClient.signOut().addOnCompleteListener(task -> {
                mAuth.signOut();
                signInAnonymouslyRestoringGuest(context, callback);
            });
        } else {
            mAuth.signOut();
            signInAnonymouslyRestoringGuest(context, callback);
        }
    }

    private void signInAnonymouslyRestoringGuest(Context context, @Nullable SignOutCallback callback) {
        mAuth.signInAnonymously().addOnCompleteListener(task -> {
            if (task.isSuccessful() && mAuth.getCurrentUser() != null) {
                FirebaseUser user = mAuth.getCurrentUser();
                PlayerProfile restoredProfile = getSavedGuestProfile(context, user.getUid());

                Context ctx = (context != null) ? context : mAppContext;
                if (ctx != null) {
                    SharedPreferences p = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                    p.edit()
                            .putBoolean("profile_completed_" + user.getUid(), true)
                            .putString("player_numeric_uid_" + user.getUid(), restoredProfile.getPlayerUid())
                            .putString("player_name_" + user.getUid(), restoredProfile.getDisplayName())
                            .putString("player_country_" + user.getUid(), restoredProfile.getCountry())
                            .putString("player_level_" + user.getUid(), restoredProfile.getChessLevel())
                            .putLong("player_elo_rating_" + user.getUid(), restoredProfile.getCurrentSeasonScore())
                            .apply();
                }

                // Restored guest profile is maintained locally only (do not write to Firestore)
                mCurrentProfile = restoredProfile;
                notifyStateChanged(user, restoredProfile);
                if (callback != null) {
                    callback.onSignOutComplete();
                }
            } else {
                String err = (task.getException() != null) ? task.getException().getMessage() : "Guest login failed";
                Log.e(TAG, "Anonymous sign-in after logout failed: " + err);
                if (mListener != null) {
                    mListener.onAuthError(err);
                }
            }
        });
    }

    public void backupGuestProfile(Context context, PlayerProfile profile) {
        if (profile == null || profile.isGoogleAccount()) return;
        Context ctx = (context != null) ? context : mAppContext;
        if (ctx == null) return;

        SharedPreferences p = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        p.edit()
                .putString(PREF_GUEST_NAME, profile.getDisplayName())
                .putString(PREF_GUEST_PLAYER_UID, profile.getPlayerUid())
                .putString(PREF_GUEST_AVATAR, profile.getAvatarId())
                .putString(PREF_GUEST_COUNTRY, profile.getCountry())
                .putString(PREF_GUEST_LEVEL, profile.getChessLevel())
                .putLong(PREF_GUEST_RATING, Math.max(PlayerProfile.MIN_RATING, Math.min(PlayerProfile.MAX_RATING, profile.getCurrentSeasonScore())))
                .putInt(PREF_GUEST_WINS, profile.getTotalWins())
                .putInt(PREF_GUEST_LOSSES, profile.getTotalLosses())
                .putInt(PREF_GUEST_DRAWS, profile.getTotalDraws())
                .putBoolean(PREF_GUEST_COMPLETED, profile.isProfileCompleted())
                .apply();
        Log.d(TAG, "Backed up guest profile: " + profile.getDisplayName() + " (" + profile.getCurrentSeasonScore() + " PTS)");
    }

    public PlayerProfile getSavedGuestProfile(Context context, String newUid) {
        Context ctx = (context != null) ? context : mAppContext;
        if (ctx == null) {
            PlayerProfile fallback = new PlayerProfile(newUid, buildGuestName(newUid), PlayerProfile.ACCOUNT_TYPE_GUEST);
            fallback.setProfileCompleted(true);
            return fallback;
        }

        SharedPreferences p = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String name = p.getString(PREF_GUEST_NAME, null);
        String playerUid = p.getString(PREF_GUEST_PLAYER_UID, null);
        String avatarId = p.getString(PREF_GUEST_AVATAR, AvatarManager.DEFAULT_AVATAR);
        String country = p.getString(PREF_GUEST_COUNTRY, "India");
        String level = p.getString(PREF_GUEST_LEVEL, "Beginner");
        long rating = p.getLong(PREF_GUEST_RATING, PlayerProfile.DEFAULT_RATING);
        int wins = p.getInt(PREF_GUEST_WINS, 0);
        int losses = p.getInt(PREF_GUEST_LOSSES, 0);
        int draws = p.getInt(PREF_GUEST_DRAWS, 0);

        if (name == null || name.trim().isEmpty()) {
            name = buildGuestName(newUid);
        }

        // Guest accounts never have a UID
        PlayerProfile guest = new PlayerProfile(newUid, name, PlayerProfile.ACCOUNT_TYPE_GUEST);
        guest.setPlayerUid("");
        guest.setAvatarId(avatarId);
        guest.setCountry(country);
        guest.setChessLevel(level);
        guest.setCurrentSeasonScore(Math.max(PlayerProfile.MIN_RATING, Math.min(PlayerProfile.MAX_RATING, rating)));
        guest.setTotalWins(wins);
        guest.setTotalLosses(losses);
        guest.setTotalDraws(draws);
        guest.setProfileCompleted(true);
        return guest;
    }

    public PlayerProfile getCurrentProfile() {
        return mCurrentProfile;
    }

    public FirebaseUser getCurrentUser() {
        return mAuth.getCurrentUser();
    }

    public boolean isGuest() {
        FirebaseUser user = mAuth.getCurrentUser();
        return user == null || user.isAnonymous();
    }

    private void notifyStateChanged(FirebaseUser user, PlayerProfile profile) {
        if (mListener != null) {
            mListener.onAuthStateChanged(user, profile);
        }
    }

    private String buildGuestName(String uid) {
        if (uid == null || uid.isEmpty()) return "Guest #1000";
        String suffix = uid.length() >= 4 ? uid.substring(uid.length() - 4).toUpperCase() : uid.toUpperCase();
        return "Guest #" + suffix;
    }
}
