package com.zeus.browser.arcade;

import android.app.Activity;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.VideoView;

public class ArcadeActivity extends Activity implements ArcadeView.GameEvents {
    private ArcadeView game;
    private FrameLayout root;
    private VideoView finalVideo;
    private TextView continuePrompt;
    private boolean finalVideoActive = false;
    private boolean finalVideoFinished = false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("Charlie's Bark Blasters");
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().getDecorView().setSystemUiVisibility(
                5894 | 1024 | 512 | 4096);

        root = new FrameLayout(this);
        game = new ArcadeView(this);
        game.setGameEvents(this);
        root.addView(game, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        finalVideo = new VideoView(this);
        finalVideo.setVisibility(View.GONE);
        root.addView(finalVideo, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        continuePrompt = new TextView(this);
        continuePrompt.setText("PRESS OK TO CONTINUE");
        continuePrompt.setTextColor(Color.rgb(255, 211, 105));
        continuePrompt.setTextSize(25f);
        continuePrompt.setTypeface(android.graphics.Typeface.create(
                "sans-serif-condensed", android.graphics.Typeface.BOLD));
        continuePrompt.setGravity(Gravity.CENTER);
        continuePrompt.setBackgroundColor(0xB8001028);
        continuePrompt.setPadding(28, 18, 28, 18);
        continuePrompt.setVisibility(View.GONE);
        FrameLayout.LayoutParams promptParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        promptParams.bottomMargin = 42;
        root.addView(continuePrompt, promptParams);

        finalVideo.setOnCompletionListener(mp -> {
            finalVideoFinished = true;
            continuePrompt.setVisibility(View.VISIBLE);
        });
        finalVideo.setOnErrorListener((mp, what, extra) -> {
            finalVideoFinished = true;
            continuePrompt.setText("VIDEO UNAVAILABLE - PRESS OK TO CONTINUE");
            continuePrompt.setVisibility(View.VISIBLE);
            return true;
        });
        continuePrompt.setOnClickListener(v -> {
            if (finalVideoActive && finalVideoFinished) finishFinalVideo();
        });
        finalVideo.setOnTouchListener((v, event) -> {
            if (event.getAction() == android.view.MotionEvent.ACTION_UP
                    && finalVideoActive && finalVideoFinished) finishFinalVideo();
            return true;
        });

        setContentView(root);
        game.requestFocus();
    }

    @Override public void onFinalVideoRequested() {
        if (finalVideoActive) return;
        finalVideoActive = true;
        finalVideoFinished = false;
        game.setVisibility(View.GONE);
        continuePrompt.setVisibility(View.GONE);
        finalVideo.setVisibility(View.VISIBLE);
        finalVideo.setVideoURI(Uri.parse("android.resource://" + getPackageName()
                + "/" + R.raw.game_over));
        finalVideo.start();
    }

    private void finishFinalVideo() {
        finalVideo.stopPlayback();
        finalVideo.setVisibility(View.GONE);
        continuePrompt.setVisibility(View.GONE);
        finalVideoActive = false;
        finalVideoFinished = false;
        game.setVisibility(View.VISIBLE);
        game.returnToTitleAfterFinalVideo();
        game.requestFocus();
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512 | 4096);
        }
    }

    @Override protected void onPause() {
        if (game != null) game.pauseGame();
        if (finalVideoActive && finalVideo.isPlaying()) finalVideo.pause();
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (finalVideoActive && !finalVideoFinished) finalVideo.start();
        if (game != null) game.resumeGame();
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (finalVideoActive) {
            if (finalVideoFinished && (keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                    || keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_SPACE)) {
                finishFinalVideo();
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (game != null && game.handleKey(keyCode, true)) return true;
            finish();
            return true;
        }
        return game != null && game.handleKey(keyCode, true)
                || super.onKeyDown(keyCode, event);
    }

    @Override public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (finalVideoActive) return true;
        return game != null && game.handleKey(keyCode, false)
                || super.onKeyUp(keyCode, event);
    }
}
