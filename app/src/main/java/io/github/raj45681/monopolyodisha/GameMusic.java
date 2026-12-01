package io.github.raj45681.monopolyodisha;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;

final class GameMusic {
    private final Context context;
    private final AudioManager audioManager;
    private final AudioFocusRequest focusRequest;
    private MediaPlayer player;
    private boolean hasFocus;
    private boolean shouldPlay;

    GameMusic(Context context) {
        this.context = context;
        audioManager = context.getSystemService(AudioManager.class);
        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build();
        focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener(this::focusChanged)
                .build();
    }

    void setPlaying(boolean playing) {
        if (playing == shouldPlay) {
            return;
        }
        shouldPlay = playing;
        if (playing) {
            hasFocus = audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        } else {
            audioManager.abandonAudioFocusRequest(focusRequest);
            hasFocus = false;
        }
        updatePlayback();
    }

    private void focusChanged(int change) {
        hasFocus = change == AudioManager.AUDIOFOCUS_GAIN;
        updatePlayback();
    }

    private void updatePlayback() {
        if (shouldPlay && hasFocus) {
            if (player == null) {
                player = MediaPlayer.create(context, R.raw.evening_table, focusRequest.getAudioAttributes(),
                        AudioManager.AUDIO_SESSION_ID_GENERATE);
                if (player != null) {
                    player.setLooping(true);
                    player.setVolume(0.34f, 0.34f);
                }
            }
            if (player != null && !player.isPlaying()) {
                player.start();
            }
        } else if (player != null && player.isPlaying()) {
            player.pause();
        }
    }

    void release() {
        setPlaying(false);
        if (player != null) {
            player.release();
            player = null;
        }
    }
}
