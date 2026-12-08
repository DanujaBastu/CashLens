package com.example.moneymanager;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import static com.example.moneymanager.CashScreen.MATCH;
import static com.example.moneymanager.CashScreen.WRAP;

public class OnboardingActivity extends AppCompatActivity {
    private static final String COMPLETE = "phase_05_onboarding_complete";
    private static final int SPLASH = -1;
    private static final int WELCOME = 0;
    private static final long SPLASH_DURATION_MS = 420;
    private static final int[] FEATURE_ART = {
            R.drawable.cash_intro_receipt_art, R.drawable.cash_intro_voice_art, R.drawable.cash_intro_location_art
    };
    private static final int[] FEATURE_TITLE = {
            R.string.cash_flow_receipt_title, R.string.cash_flow_voice_title, R.string.cash_flow_location_title
    };
    private static final int[] FEATURE_COPY = {
            R.string.cash_flow_receipt_intro, R.string.cash_flow_voice_intro, R.string.cash_flow_location_intro
    };

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable endSplash = () -> show(WELCOME);
    private final ActivityResultLauncher<Intent> budgetSetup = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) complete();
            });
    private SharedPreferences preferences;
    private int step;

    @Override
    protected void onCreate(Bundle state) {
        setTheme(R.style.Theme_CashLens_Home);
        super.onCreate(state);
        preferences = getSharedPreferences("cash_lens", MODE_PRIVATE);
        if (preferences.getBoolean(COMPLETE, false)) {
            if (SessionManager.hasActiveSession(this)) openHome();
            else openAuth(false);
            return;
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { back(); }
        });
        show(state == null ? SPLASH : state.getInt("step", WELCOME));
    }

    private void show(int next) {
        handler.removeCallbacks(endSplash);
        step = next;
        updateSystemBars(step == SPLASH);
        if (step == SPLASH) {
            showSplash();
            handler.postDelayed(endSplash, SPLASH_DURATION_MS);
        } else if (step == WELCOME) {
            showWelcome();
        } else {
            showFeature(step - 1);
        }
    }

    private void updateSystemBars(boolean splash) {
        if (splash) {
            getWindow().setStatusBarColor(getColor(R.color.emerald_deepest));
            getWindow().setNavigationBarColor(getColor(R.color.emerald_midnight));
        } else {
            int background = getColor(R.color.cash_flow_canvas);
            getWindow().setStatusBarColor(background);
            getWindow().setNavigationBarColor(background);
        }
        WindowInsetsControllerCompat insets = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        insets.setAppearanceLightStatusBars(!splash);
        insets.setAppearanceLightNavigationBars(!splash);
    }

    private void showSplash() {
        CashScreen screen = new CashScreen(this, null, null, true);
        LinearLayout root = screen.column();
        root.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{getColor(R.color.emerald_deepest), getColor(R.color.emerald_midnight)});
        root.setBackground(bg);

        LinearLayout content = screen.column();
        content.setGravity(Gravity.CENTER);

        android.widget.FrameLayout squircle = new android.widget.FrameLayout(this);
        squircle.setBackground(CashScreen.shape(
                this, getColor(R.color.emerald_forest), 28, getColor(R.color.emerald_vibrant), 1));
        ImageView logo = image(R.drawable.ic_cashlens_logo);
        android.widget.FrameLayout.LayoutParams logoParams = new android.widget.FrameLayout.LayoutParams(
                screen.dp(76), screen.dp(76), Gravity.CENTER);
        squircle.addView(logo, logoParams);
        content.addView(squircle, screen.size(96, 96));

        screen.space(content, 18);
        TextView brand = screen.heading(getString(R.string.cash_brand), 28);
        brand.setTextColor(0xFFFFFFFF);
        brand.setLetterSpacing(-0.02f);
        content.addView(brand, screen.size(WRAP, WRAP));

        screen.space(content, 6);
        TextView tagline = screen.text("Catat keuangan lebih cerdas", 14, getColor(R.color.emerald_mint), false);
        tagline.setTypeface(screen.fontMedium());
        content.addView(tagline, screen.size(WRAP, WRAP));

        root.addView(content, screen.size(WRAP, WRAP));
        setContentView(root);

        if (CashScreen.animationsEnabled(this)) {
            content.setAlpha(0f);
            content.setScaleX(0.92f);
            content.setScaleY(0.92f);
            content.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(300)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .start();
        }
    }

    private void showWelcome() {
        CashScreen screen = new CashScreen(this, null, null, true);
        screen.body.setPadding(screen.dp(20), screen.dp(30), screen.dp(20), screen.dp(16));
        LinearLayout brand = screen.horizontal();
        brand.addView(image(R.drawable.cash_intro_welcome_logo), screen.size(56, 56));
        TextView name = screen.heading(getString(R.string.cash_brand), 20);
        LinearLayout.LayoutParams nameParams = screen.size(WRAP, WRAP);
        nameParams.setMarginStart(screen.dp(10));
        brand.addView(name, nameParams);
        screen.body.addView(brand);
        screen.space(screen.body, 32);
        addHeading(screen, R.string.cash_flow_welcome_title);
        screen.space(screen.body, 16);
        addCopy(screen, R.string.cash_flow_welcome_intro);
        screen.space(screen.body, 44);
        screen.body.addView(image(R.drawable.cash_intro_welcome_art), screen.size(MATCH, WRAP));

        LinearLayout actions = screen.column();
        actions.addView(screen.button(getString(R.string.cash_flow_start), true, () -> show(1)),
                screen.size(MATCH, WRAP));
        screen.space(actions, 10);
        actions.addView(screen.button(getString(R.string.cash_flow_skip), false, this::complete),
                screen.size(MATCH, WRAP));
        screen.footer(actions, 26);
        setContentView(screen.root);
        screen.root.requestFocus();
    }

    private void showFeature(int index) {
        CashScreen screen = new CashScreen(this, getString(R.string.cash_flow_get_to_know), this::back, true);
        screen.space(screen.body, 4);
        screen.body.addView(image(FEATURE_ART[index]), screen.size(MATCH, WRAP));
        screen.space(screen.body, 32);
        addHeading(screen, FEATURE_TITLE[index]);
        screen.space(screen.body, 20);
        addCopy(screen, FEATURE_COPY[index]);
        screen.space(screen.body, 20);
        screen.body.addView(new View(this), new LinearLayout.LayoutParams(MATCH, 0, 1f));

        LinearLayout progress = screen.horizontal();
        for (int i = 0; i < FEATURE_ART.length; i++) {
            View pill = new View(this);
            pill.setBackground(screen.shape(i == index ? screen.green : getColor(R.color.cash_flow_line), 2, 0));
            LinearLayout.LayoutParams params = screen.size(18, 4);
            if (i > 0) params.setMarginStart(screen.dp(7));
            progress.addView(pill, params);
        }
        TextView counter = screen.text(getString(R.string.cash_flow_step, index + 1), 12, screen.muted, true);
        counter.setGravity(Gravity.END);
        progress.addView(counter, new LinearLayout.LayoutParams(0, WRAP, 1f));
        screen.body.addView(progress, screen.size(MATCH, WRAP));

        boolean last = index == FEATURE_ART.length - 1;
        LinearLayout actions = screen.horizontal();
        actions.addView(screen.button(getString(R.string.cash_flow_skip), false, this::complete), screen.size(96, WRAP));
        LinearLayout.LayoutParams nextParams = new LinearLayout.LayoutParams(0, WRAP, 1f);
        nextParams.setMarginStart(screen.dp(8));
        actions.addView(screen.button(getString(last ? R.string.cash_flow_budget : R.string.cash_flow_next), true, () -> {
            if (last) finishOnboardingWithBudget();
            else show(index + 2);
        }), nextParams);
        screen.footer(actions, 42);
        setContentView(screen.root);
        screen.root.requestFocus();
    }

    private void addHeading(CashScreen screen, int label) {
        TextView title = screen.heading(getString(label), 32);
        ViewCompat.setAccessibilityHeading(title, true);
        screen.body.addView(title, screen.size(MATCH, WRAP));
    }

    private void addCopy(CashScreen screen, int label) {
        TextView copy = screen.text(getString(label), 16, screen.ink, false);
        copy.setLineSpacing(screen.dp(4), 1f);
        screen.body.addView(copy, screen.size(MATCH, WRAP));
    }

    private ImageView image(int artwork) {
        ImageView view = new ImageView(this);
        view.setImageResource(artwork);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        view.setAdjustViewBounds(true);
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return view;
    }

    private void back() {
        if (step > WELCOME) show(step - 1);
        else finish();
    }

    private void finishOnboardingWithBudget() {
        preferences.edit().putBoolean(COMPLETE, true).apply();
        if (SessionManager.hasActiveSession(this)) {
            budgetSetup.launch(BudgetActivity.intent(this, MainActivity.currentMonthKey(), true));
        } else {
            openAuth(true);
        }
    }

    private void complete() {
        preferences.edit().putBoolean(COMPLETE, true).apply();
        if (SessionManager.hasActiveSession(this)) openHome();
        else openAuth(false);
    }

    private void openAuth(boolean postAuthBudget) {
        startActivity(AuthActivity.intent(this, false, postAuthBudget));
        finish();
    }

    private void openHome() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(MainActivity.EXTRA_INSIGHT_DESTINATION, R.id.navHome));
        finish();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("step", step);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(endSplash);
        super.onDestroy();
    }
}
