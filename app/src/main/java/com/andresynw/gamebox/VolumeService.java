package com.andresynw.gamebox;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.os.Handler;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/**
 * Sustituye la barra de volumen de tablet por una de TV.
 * Solo atiende las teclas de volumen; no lee el contenido de la pantalla.
 */
public class VolumeService extends AccessibilityService {
    private final Handler handler = new Handler();
    private final Runnable hide = this::hide;
    private LinearLayout panel;
    private TextView label;
    private ProgressBar bar;

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        int direction;
        if (code == KeyEvent.KEYCODE_VOLUME_UP) direction = AudioManager.ADJUST_RAISE;
        else if (code == KeyEvent.KEYCODE_VOLUME_DOWN) direction = AudioManager.ADJUST_LOWER;
        else if (code == KeyEvent.KEYCODE_VOLUME_MUTE) direction = AudioManager.ADJUST_TOGGLE_MUTE;
        else return false;

        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            AudioManager audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            // Sin FLAG_SHOW_UI: Android no dibuja su propia barra.
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0);
            show(audio.isStreamMute(AudioManager.STREAM_MUSIC) ? 0 : audio.getStreamVolume(AudioManager.STREAM_MUSIC),
                    audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        }
        return true;
    }

    private void show(int volume, int max) {
        WindowManager windows = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        if (panel == null) {
            panel = new LinearLayout(this);
            panel.setGravity(Gravity.CENTER_VERTICAL);
            panel.setPadding(dp(24), dp(14), dp(24), dp(14));
            GradientDrawable background = new GradientDrawable();
            background.setColor(Color.argb(225, 10, 14, 20));
            background.setCornerRadius(dp(14));
            panel.setBackground(background);
            label = new TextView(this);
            label.setTextColor(Color.WHITE);
            label.setTextSize(18);
            panel.addView(label, new LinearLayout.LayoutParams(dp(150), LinearLayout.LayoutParams.WRAP_CONTENT));
            bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            panel.addView(bar, new LinearLayout.LayoutParams(dp(380), dp(14)));

            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                    PixelFormat.TRANSLUCENT);
            params.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            params.y = dp(56);
            windows.addView(panel, params);
        }
        label.setText(volume == 0 ? "Silencio" : "Volumen " + Math.round(volume * 100f / max));
        bar.setMax(max);
        bar.setProgress(volume);
        handler.removeCallbacks(hide);
        handler.postDelayed(hide, 2000);
    }

    private void hide() {
        if (panel == null) return;
        ((WindowManager) getSystemService(Context.WINDOW_SERVICE)).removeView(panel);
        panel = null;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(hide);
        hide();
        super.onDestroy();
    }
}
