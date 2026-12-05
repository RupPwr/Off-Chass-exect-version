package com.ruplebs.chass.io;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

public final class SoundManager {

    private final SoundPool soundPool;
    private final int sndMove;
    private final int sndCapture;
    private final int sndCheck;
    private final int sndCastle;
    private final int sndPromotion;
    private final int sndVictory;
    private final int sndGameOver;
    private boolean enabled = true;
    private volatile boolean released = false;

    public SoundManager(Context context) {
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        soundPool = new SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(attrs)
                .build();

        sndMove = soundPool.load(context, R.raw.move, 1);
        sndCapture = soundPool.load(context, R.raw.capture, 1);
        sndCheck = soundPool.load(context, R.raw.check, 1);
        sndCastle = soundPool.load(context, R.raw.castling, 1);
        sndPromotion = soundPool.load(context, R.raw.promotion, 1);
        sndVictory = soundPool.load(context, R.raw.victory, 1);
        sndGameOver = soundPool.load(context, R.raw.game_over, 1);
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void autoPause() {
        if (!released) {
            try {
                soundPool.autoPause();
            } catch (Exception ignored) {}
        }
    }

    public void autoResume() {
        if (!released) {
            try {
                soundPool.autoResume();
            } catch (Exception ignored) {}
        }
    }

    public void play(ChessGame.MoveEvent event) {
        if (!enabled || released || event == null) return;
        switch (event) {
            case NORMAL:
                playSample(sndMove);
                break;
            case CAPTURE:
                playSample(sndCapture);
                break;
            case CASTLE:
                playSample(sndCastle);
                break;
            case PROMOTION:
                playSample(sndPromotion);
                break;
            case CHECK:
                playSample(sndCheck);
                break;
            case CHECKMATE:
                playSample(sndVictory);
                break;
            case DRAW:
                playSample(sndGameOver);
                break;
        }
    }

    private void playSample(int soundId) {
        if (!released && soundId != 0) {
            try {
                soundPool.play(soundId, 1.0f, 1.0f, 1, 0, 1.0f);
            } catch (Exception ignored) {}
        }
    }

    public void release() {
        if (!released) {
            released = true;
            try {
                soundPool.release();
            } catch (Exception ignored) {}
        }
    }
}
