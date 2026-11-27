package me.nillerusr;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.IOException;
import java.io.InputStream;

/** Full-screen curtains for an ongoing online match. The initial launch uses its existing curtain. */
public final class CoopMatchScreens {
    private static final String GAME_OVER_ART = "hl2coop_game_over.webp";
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final int TEXT = 0xFFF5E9D7;
    private static final int AMBER = 0xFFFFAD42;
    private static final int RED = 0xFFF87464;

    private final Activity activity;
    private final ViewGroup parent;
    private final Runnable cancelGesture;
    private final String onlineMatch;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final boolean russian;
    private final Runnable countdown = this::updateCountdown;
    private final Runnable hideLoadedScene = this::finishSceneIfReady;

    private FrameLayout curtain;
    private ImageView image;
    private ProgressBar progress;
    private TextView value;
    private boolean gameWasActive;
    private boolean gameActive;
    private boolean sceneFinished;
    private boolean closing;
    private int artworkIndex;
    private int progressValue = -1;
    private long defeatDeadline = -1;

    public static CoopMatchScreens attach(Activity activity, ViewGroup parent, Runnable cancelGesture) {
        Intent intent = activity.getIntent();
        if (intent == null || !CoopConnectionArtwork.MODE_REMOTE.equals(
                intent.getStringExtra(CoopConnectionArtwork.MODE_EXTRA))) {
            return null;
        }
        return new CoopMatchScreens(activity, parent, cancelGesture,
                intent.getStringExtra(CoopEnginePreferences.ONLINE_MATCH_EXTRA),
                intent.getIntExtra(CoopConnectionArtwork.ARTWORK_EXTRA, -1));
    }

    private CoopMatchScreens(Activity activity, ViewGroup parent, Runnable cancelGesture, String onlineMatch,
            int launchedArt) {
        this.activity = activity;
        this.parent = parent;
        this.cancelGesture = cancelGesture;
        this.onlineMatch = onlineMatch;
        this.russian = CoopMainMenu.usesRussian(activity);
        this.artworkIndex = launchedArt;
    }

    public void gameActive(boolean active) {
        gameActive = active;
        gameWasActive |= active;
        if (active && sceneFinished) scheduleSceneReveal();
    }

    public void beginScene() {
        if (!gameWasActive || closing || defeatDeadline >= 0 || curtain != null) return;
        sceneFinished = false;
        artworkIndex = CoopConnectionArtwork.nextArtwork(artworkIndex);
        LinearLayout panel = showCurtain(CoopConnectionArtwork.artworkName(artworkIndex), AMBER, false);
        panel.addView(text(tr("Загрузка сцены", "Loading scene"), 20, TEXT),
                new LinearLayout.LayoutParams(0, WRAP, 1));
        value = text("", 22, AMBER);
        panel.addView(value, new LinearLayout.LayoutParams(WRAP, WRAP));
        progress = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setIndeterminateTintList(ColorStateList.valueOf(AMBER));
        progress.setProgressTintList(ColorStateList.valueOf(AMBER));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF4D4235));
        progress.setIndeterminate(true);
        LinearLayout column = (LinearLayout) panel.getParent();
        LinearLayout.LayoutParams track = new LinearLayout.LayoutParams(MATCH, dp(12));
        track.topMargin = dp(9);
        column.addView(progress, track);
        addExit(column, tr("Отмена", "Cancel"), AMBER);
    }

    public void sceneProgress(int percent) {
        if (progress == null || sceneFinished || percent <= progressValue || percent > 100) return;
        progressValue = percent;
        progress.setIndeterminate(false);
        progress.setProgress(percent);
        value.setText(percent + "%");
    }

    public void endScene(boolean failed) {
        if (progress == null) return;
        if (failed) {
            removeCurtain();
            return;
        }
        sceneProgress(100);
        sceneFinished = true;
        if (gameActive) scheduleSceneReveal();
    }

    public void defeat(int seconds, boolean afk) {
        if (closing || seconds < 0 || seconds > 10) return;
        final long deadline = SystemClock.elapsedRealtime() + seconds * 1000L;
        if (defeatDeadline < 0) {
            removeCurtain();
            defeatDeadline = deadline;
            LinearLayout panel = showCurtain(GAME_OVER_ART, RED, true);
            String title = afk ? tr("Матч завершён из-за бездействия", "Match ended due to inactivity")
                    : tr("Конец матча", "Match ended");
            panel.addView(text(title, 20, TEXT),
                    new LinearLayout.LayoutParams(0, WRAP, 1));
            value = text("", 26, RED);
            panel.addView(value, new LinearLayout.LayoutParams(WRAP, WRAP));
            addExit((LinearLayout) panel.getParent(), tr("Выйти в главное меню", "Exit to main menu"), RED);
        } else {
            // Repeated world messages or reconnects may only shorten the original timer.
            defeatDeadline = Math.min(defeatDeadline, deadline);
        }
        updateCountdown();
    }

    public boolean consumeBack() {
        if (defeatDeadline < 0) return false;
        leave();
        return true;
    }

    public void close() {
        closing = true;
        main.removeCallbacks(countdown);
        removeCurtain();
    }

    private void scheduleSceneReveal() {
        main.removeCallbacks(hideLoadedScene);
        // Give the SurfaceView time to present the first active world frames after sign-on.
        main.postDelayed(hideLoadedScene, 180);
    }

    private void finishSceneIfReady() {
        if (sceneFinished && gameActive) removeCurtain();
    }

    private void updateCountdown() {
        main.removeCallbacks(countdown);
        if (closing || defeatDeadline < 0) return;
        final long remaining = defeatDeadline - SystemClock.elapsedRealtime();
        if (remaining <= 0) {
            leave();
            return;
        }
        final int seconds = (int) ((remaining + 999) / 1000);
        value.setText(seconds + tr(" с", " s"));
        main.postDelayed(countdown, remaining - (seconds - 1L) * 1000 + 1);
    }

    private LinearLayout showCurtain(String asset, int accent, boolean slide) {
        cancelGesture.run();
        curtain = new FrameLayout(activity);
        curtain.setBackgroundColor(0xFF101216);
        curtain.setClickable(true);
        curtain.setFocusable(true);
        image = new ImageView(activity);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        try (InputStream input = activity.getAssets().open(asset)) {
            image.setImageDrawable(Drawable.createFromStream(input, asset));
        } catch (IOException ignored) {
            // Timer and menu controls remain accessible if the texture cannot load.
        }
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        curtain.addView(image, new FrameLayout.LayoutParams(MATCH, MATCH));

        View shade = new View(activity);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { Color.TRANSPARENT, 0xDC000000 }));
        curtain.addView(shade, new FrameLayout.LayoutParams(MATCH, dp(155), Gravity.BOTTOM));

        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_VERTICAL);
        column.setPadding(dp(16), dp(10), dp(16), dp(10));
        GradientDrawable surface = new GradientDrawable();
        surface.setColor(0xEC181716);
        surface.setCornerRadius(dp(8));
        surface.setStroke(dp(1), accent);
        column.setBackground(surface);
        int screen = parent.getWidth();
        if (screen <= 0) screen = activity.getResources().getDisplayMetrics().widthPixels;
        int width = Math.min(dp(460), screen - dp(36));
        FrameLayout.LayoutParams position = new FrameLayout.LayoutParams(width > 0 ? width : MATCH,
                WRAP, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        position.bottomMargin = dp(16);
        curtain.addView(column, position);
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        column.addView(row, MATCH, WRAP);

        final FrameLayout attached = curtain;
        if (slide) attached.setTranslationY(-Math.max(1, parent.getHeight()));
        parent.addView(attached, MATCH, MATCH);
        attached.bringToFront();
        attached.requestFocus();
        if (slide) {
            attached.animate().translationY(0f).setDuration(360).start();
        }
        return row;
    }

    private void addExit(LinearLayout panel, String label, int accent) {
        Button button = new Button(activity);
        button.setAllCaps(false);
        button.setText(label);
        button.setTextColor(accent);
        button.setTextSize(14);
        button.setBackgroundTintList(ColorStateList.valueOf(0xFF403431));
        button.setOnClickListener(view -> leave());
        button.setMinHeight(dp(44));
        LinearLayout.LayoutParams placement = new LinearLayout.LayoutParams(WRAP, WRAP);
        placement.gravity = Gravity.END;
        placement.topMargin = dp(4);
        panel.addView(button, placement);
    }

    private void removeCurtain() {
        main.removeCallbacks(hideLoadedScene);
        if (curtain != null) {
            curtain.animate().cancel();
            parent.removeView(curtain);
        }
        if (image != null) image.setImageDrawable(null);
        curtain = null;
        image = null;
        value = null;
        progress = null;
        progressValue = -1;
        sceneFinished = false;
    }

    private void leave() {
        if (closing) return;
        closing = true;
        main.removeCallbacks(countdown);
        main.removeCallbacks(hideLoadedScene);
        if (defeatDeadline >= 0) CoopEnginePreferences.reportOnlineDefeat(activity, onlineMatch);
        activity.finish();
    }

    private TextView text(String label, int size, int color) {
        TextView view = new TextView(activity);
        view.setText(label);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private String tr(String ru, String en) { return russian ? ru : en; }
    private int dp(int value) {
        return Math.round(activity.getResources().getDisplayMetrics().density * value);
    }
}
