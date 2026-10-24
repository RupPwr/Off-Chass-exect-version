package com.ruplebs.chass.io;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import androidx.annotation.NonNull;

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

    private static AuthManager sInstance;

    private final FirebaseAuth mAuth;
    private final FirebaseFirestore mDb;
    private GoogleSignInClient mGoogleSignInClient;
    private PlayerProfile mCurrentProfile;
    private AuthListener mListener;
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
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            fetchOrCreateProfile(user, new ProfileCallback() {
                @Override
                public void onSuccess(PlayerProfile profile) {
                    mCurrentProfile = profile;
                    notifyStateChanged(user, profile);
                }

                @Override
                public void onFailure(Exception e) {
                    Log.w(TAG, "Failed to fetch profile: " + e.getMessage());
                    // Create fallback local profile
                    mCurrentProfile = new PlayerProfile(user.getUid(), buildGuestName(user.getUid()), PlayerProfile.ACCOUNT_TYPE_GUEST);
                    notifyStateChanged(user, mCurrentProfile);
                }
            });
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
                        fetchOrCreateProfile(user, new ProfileCallback() {
                            @Override
                            public void onSuccess(PlayerProfile profile) {
                                mCurrentProfile = profile;
                                notifyStateChanged(user, profile);
                            }

                            @Override
                            public void onFailure(Exception e) {
                                mCurrentProfile = new PlayerProfile(user.getUid(), buildGuestName(user.getUid()), PlayerProfile.ACCOUNT_TYPE_GUEST);
                                notifyStateChanged(user, mCurrentProfile);
                            }
                        });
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

        if (mCurrentProfile == null) {
            mCurrentProfile = new PlayerProfile(user.getUid(), name, PlayerProfile.ACCOUNT_TYPE_GOOGLE);
        } else {
            mCurrentProfile.setUid(user.getUid());
            mCurrentProfile.setDisplayName(name);
            mCurrentProfile.setAccountType(PlayerProfile.ACCOUNT_TYPE_GOOGLE);
            mCurrentProfile.setUpdatedAt(System.currentTimeMillis());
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
     * Fetches the player document from Firestore or creates it if missing.
     */
    public void fetchOrCreateProfile(@NonNull FirebaseUser user, ProfileCallback callback) {
        DocumentReference docRef = mDb.collection("players").document(user.getUid());
        docRef.get().addOnCompleteListener(task -> {
            if (task.isSuccessful() && task.getResult() != null && task.getResult().exists()) {
                PlayerProfile profile = PlayerProfile.fromMap(user.getUid(), task.getResult().getData());

                // Check for season rollover (e.g., transition from 2026-H1 to 2026-H2)
                String currentSeason = SeasonManager.getCurrentSeasonId();
                if (!currentSeason.equals(profile.getCurrentSeasonId())) {
                    profile.setCurrentSeasonId(currentSeason);
                    profile.setCurrentSeasonScore(PlayerProfile.DEFAULT_RATING); // Reset seasonal score to default base
                    profile.setUpdatedAt(System.currentTimeMillis());
                    saveProfile(profile, null);
                }

                if (callback != null) callback.onSuccess(profile);
            } else {
                // Document does not exist: Create initial document
                String accountType = user.isAnonymous() ? PlayerProfile.ACCOUNT_TYPE_GUEST : PlayerProfile.ACCOUNT_TYPE_GOOGLE;
                String displayName;
                if (user.isAnonymous()) {
                    displayName = buildGuestName(user.getUid());
                } else {
                    displayName = (user.getDisplayName() != null && !user.getDisplayName().trim().isEmpty())
                            ? user.getDisplayName().trim()
                            : "Player-" + user.getUid().substring(0, Math.min(4, user.getUid().length()));
                }

                PlayerProfile newProfile = new PlayerProfile(user.getUid(), displayName, accountType);
                saveProfile(newProfile, callback);
            }
        });
    }

    /**
     * Persists the player profile to Firestore.
     */
    public void saveProfile(PlayerProfile profile, ProfileCallback callback) {
        if (profile == null || profile.getUid().isEmpty()) return;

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
     * Signs out of Google and Firebase Auth, then seamlessly creates a new anonymous Guest account.
     * Properly awaits Google signOut completion to avoid race conditions.
     */
    public void signOut(Context context) {
        mCurrentProfile = null;
        if (mGoogleSignInClient != null) {
            mGoogleSignInClient.signOut().addOnCompleteListener(task -> {
                mAuth.signOut();
                // Automatically create a new Guest session so game is never unauthenticated
                signInAnonymously();
            });
        } else {
            mAuth.signOut();
            signInAnonymously();
        }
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
