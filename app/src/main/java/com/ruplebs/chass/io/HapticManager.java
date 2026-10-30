package com.ruplebs.chass.io;

import android.content.Context;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

/**
 * हैप्टिक वाइब्रेशन प्रबंधक (Haptic Feedback Manager):
 * चेस ऐप के सभी स्पर्शनीय फीडबैक (Piece Move, Capture, Check, Checkmate, Selection, Error)
 * को सभी Android संस्करणों (Android 8 से Android 14+) पर बिना किसी देरी या डुप्लिकेट ट्रिगर के प्रबंधित करता है।
 */
public final class HapticManager {

    private final Vibrator vibrator;
    private final AudioAttributes hapticAudioAttributes;
    private boolean enabled = true;
    private long lastVibrateTime = 0L;
    private static final long DEBOUNCE_WINDOW_MS = 35L; // डुप्लिकेट ट्रिगर्स रोकने के लिए न्यूनतम अंतराल

    /**
     * हैप्टिक प्रबंधक का कंस्ट्रक्टर: डिवाइस संगतता के अनुसार उपयुक्त वाइब्रेटर और ऑडियो एट्रिब्यूट्स तैयार करता है।
     */
    public HapticManager(Context context) {
        Vibrator v = null;
        if (context != null) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    VibratorManager vm = (VibratorManager) context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                    if (vm != null) {
                        v = vm.getDefaultVibrator();
                    }
                }
            } catch (Throwable ignored) {}

            if (v == null) {
                try {
                    v = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
                } catch (Throwable ignored) {}
            }
        }
        this.vibrator = v;

        AudioAttributes attrs = null;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            attrs = new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .build();
        }
        this.hapticAudioAttributes = attrs;
    }

    /**
     * वाइब्रेशन को सक्षम या अक्षम करता है (सेटिंग्स टॉगल से नियंत्रित)।
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled && vibrator != null) {
            try {
                vibrator.cancel();
            } catch (Throwable ignored) {}
        }
    }

    /**
     * जाँचता है कि क्या वाइब्रेशन वर्तमान में सक्षम है।
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * चेस मूव इवेंट (सामान्य चाल, कैप्चर, चेक, चेकमेट आदि) के आधार पर उपयुक्त हैप्टिक फीडबैक चलाता है।
     */
    public void play(ChessGame.MoveEvent event) {
        if (!enabled || event == null) return;

        switch (event) {
            case NORMAL:
            case CASTLE:
                playMove();
                break;
            case CAPTURE:
                playCapture();
                break;
            case CHECK:
                playCheck();
                break;
            case CHECKMATE:
                playCheckmate();
                break;
            case PROMOTION:
                playPromotion();
                break;
            case DRAW:
                playMove();
                break;
        }
    }

    /**
     * सामान्य चाल (Normal Piece Move) पर हल्का, कुरकुरा (Crisp Click) फीडबैक देता है।
     */
    public void playMove() {
        executePredefinedOrOneShot(
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? VibrationEffect.EFFECT_CLICK : -1,
                26L,
                140
        );
    }

    /**
     * मोहरा कैप्चर (Capture) होने पर अधिक ठोस व प्रभावपूर्ण (Heavy Click) फीडबैक देता है।
     */
    public void playCapture() {
        executePredefinedOrOneShot(
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? VibrationEffect.EFFECT_HEAVY_CLICK : -1,
                48L,
                230
        );
    }

    /**
     * राजा पर शह (Check) होने पर स्पष्ट दोहरी पल्स (Double Pulse Warning) फीडबैक देता है।
     */
    public void playCheck() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            executePredefinedOrOneShot(VibrationEffect.EFFECT_DOUBLE_CLICK, 90L, 220);
        } else {
            long[] timings = new long[]{0, 35, 45, 40};
            int[] amplitudes = new int[]{0, 200, 0, 240};
            executeWaveform(timings, amplitudes, 90L);
        }
    }

    /**
     * चेकमेट या जीत (Checkmate / Victory) पर विशिष्ट त्रि-चरणीय पैटर्न चलाता है।
     */
    public void playCheckmate() {
        long[] timings = new long[]{0, 50, 45, 70, 55, 120};
        int[] amplitudes = new int[]{0, 200, 0, 230, 0, 255};
        executeWaveform(timings, amplitudes, 220L);
    }

    /**
     * प्यादे के वज़ीर/मोहरे में प्रमोशन होने पर उत्सवी फीडबैक देता है।
     */
    public void playPromotion() {
        long[] timings = new long[]{0, 40, 40, 60};
        int[] amplitudes = new int[]{0, 180, 0, 240};
        executeWaveform(timings, amplitudes, 80L);
    }

    /**
     * मोहरे को छूने या उठाने (Pick-up / Selection) पर बहुत हल्का सा टिक (Tick) फीडबैक देता है।
     */
    public void playTick() {
        executePredefinedOrOneShot(
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? VibrationEffect.EFFECT_TICK : -1,
                14L,
                100
        );
    }

    /**
     * अवैध चाल या रद्दीकरण (Error / Illegal Snap-back) पर चेतावनी फीडबैक देता है।
     */
    public void playError() {
        executePredefinedOrOneShot(-1, 32L, 110);
    }

    /**
     * कस्टम मिलीसेकंड अवधि के लिए सुरक्षित वाइब्रेशन चलाता है।
     */
    public void vibrateCustom(long ms) {
        if (!enabled || vibrator == null || ms <= 0) return;
        try {
            if (!vibrator.hasVibrator()) return;
        } catch (Throwable ignored) {
            return;
        }

        long now = SystemClock.uptimeMillis();
        if (now - lastVibrateTime < DEBOUNCE_WINDOW_MS) return;
        lastVibrateTime = now;

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                VibrationEffect effect = VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE);
                if (hapticAudioAttributes != null) {
                    vibrator.vibrate(effect, hapticAudioAttributes);
                } else {
                    vibrator.vibrate(effect);
                }
            } else {
                vibrator.vibrate(ms);
            }
        } catch (Throwable ignored) {}
    }

    /**
     * हार्डवेयर प्री-डिफ़ाइंड इफ़ेक्ट या वन-शॉट वाइब्रेशन को सुरक्षित रूप से निष्पादित करता है।
     */
    private void executePredefinedOrOneShot(int effectId, long fallbackDurationMs, int fallbackAmplitude) {
        if (!enabled || vibrator == null) return;
        try {
            if (!vibrator.hasVibrator()) return;
        } catch (Throwable ignored) {
            return;
        }

        long now = SystemClock.uptimeMillis();
        if (now - lastVibrateTime < DEBOUNCE_WINDOW_MS) return;
        lastVibrateTime = now;

        try {
            if (effectId >= 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    VibrationEffect effect = VibrationEffect.createPredefined(effectId);
                    if (hapticAudioAttributes != null) {
                        vibrator.vibrate(effect, hapticAudioAttributes);
                    } else {
                        vibrator.vibrate(effect);
                    }
                    return;
                } catch (Throwable ignored) {}
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                int amp = Math.max(1, Math.min(255, fallbackAmplitude));
                VibrationEffect effect = VibrationEffect.createOneShot(fallbackDurationMs, amp);
                if (hapticAudioAttributes != null) {
                    vibrator.vibrate(effect, hapticAudioAttributes);
                } else {
                    vibrator.vibrate(effect);
                }
            } else {
                vibrator.vibrate(fallbackDurationMs);
            }
        } catch (Throwable ignored) {}
    }

    /**
     * बहु-चरणीय वेवफॉर्म वाइब्रेशन को सुरक्षित रूप से निष्पादित करता है।
     */
    private void executeWaveform(long[] timings, int[] amplitudes, long fallbackMs) {
        if (!enabled || vibrator == null) return;
        try {
            if (!vibrator.hasVibrator()) return;
        } catch (Throwable ignored) {
            return;
        }

        long now = SystemClock.uptimeMillis();
        if (now - lastVibrateTime < DEBOUNCE_WINDOW_MS) return;
        lastVibrateTime = now;

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && amplitudes != null && amplitudes.length == timings.length) {
                VibrationEffect effect = VibrationEffect.createWaveform(timings, amplitudes, -1);
                if (hapticAudioAttributes != null) {
                    vibrator.vibrate(effect, hapticAudioAttributes);
                } else {
                    vibrator.vibrate(effect);
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                vibrator.vibrate(timings, -1);
            } else {
                vibrator.vibrate(fallbackMs);
            }
        } catch (Throwable ignored) {}
    }
}
