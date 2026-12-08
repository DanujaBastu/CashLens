package com.example.moneymanager;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;

import com.google.android.material.button.MaterialButton;

import static com.example.moneymanager.CashScreen.MATCH;
import static com.example.moneymanager.CashScreen.WRAP;

public class BudgetActivity extends AppCompatActivity {
    private static final String EXTRA_SETUP = "setup_budget";
    private static final String EXTRA_MONTH = "budget_month";
    private static final long[] PRESETS = {500_000, 1_000_000, 2_000_000, 3_000_000};

    private final MaterialButton[] presetButtons = new MaterialButton[PRESETS.length];
    private DBHelper db;
    private String userId;
    private CashScreen screen;
    private CashScreen.Field amount;
    private ImageButton clearMenuButton;
    private String month;
    private boolean invalidAmount;
    private boolean saving;

    static Intent intent(Context context, String month, boolean setup) {
        return new Intent(context, BudgetActivity.class)
                .putExtra(EXTRA_MONTH, month)
                .putExtra(EXTRA_SETUP, setup);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        userId = SessionManager.getActiveUserId(this);
        if (userId == null) {
            startActivity(AuthActivity.intent(this, false, false));
            finish();
            return;
        }
        db = DBHelper.getInstance(this);
        boolean setup = getIntent().getBooleanExtra(EXTRA_SETUP, false);
        month = state == null ? getIntent().getStringExtra(EXTRA_MONTH) : state.getString(EXTRA_MONTH);
        if (month == null) month = MainActivity.currentMonthKey();

        screen = new CashScreen(this, getString(R.string.cash_flow_budget), this::finish, true);
        screen.space(screen.body, setup ? 10 : 16);
        TextView heading = screen.heading(getString(setup
                ? R.string.cash_flow_budget_setup_heading : R.string.cash_flow_budget_edit_heading), 26);
        ViewCompat.setAccessibilityHeading(heading, true);
        screen.body.addView(heading);
        screen.space(screen.body, setup ? 12 : 24);
        if (setup) {
            screen.body.addView(screen.text(getString(R.string.cash_flow_budget_setup_intro), 15, screen.muted, false));
            screen.space(screen.body, 22);
        }

        amount = screen.currency(getString(setup ? R.string.cash_flow_budget_setup_label
                        : R.string.cash_flow_budget_edit_label),
                getString(setup ? R.string.cash_flow_budget_optional : R.string.cash_flow_budget_edit_hint));
        amount.label.setPadding(0, 0, 0, screen.dp(4));
        amount.input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        amount.input.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            hideKeyboard();
            return true;
        });
        if (state != null) {
            amount.input.setText(state.getString("draft", ""));
            invalidAmount = state.getBoolean("invalid");
        }
        screen.body.addView(amount.group);

        // Quick Amount Chips available in both setup and edit modes
        addPresets(setup);

        if (!setup) {
            screen.space(screen.body, 20);
            screen.body.addView(screen.text(getString(R.string.cash_flow_budget_edit_intro), 14, screen.muted, false));
            addClearMenu();
            clearMenuButton.setVisibility(View.GONE);
        }
        if (invalidAmount) amount.error(getString(R.string.cash_flow_budget_invalid));
        amount.input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable text) {
                if (invalidAmount) {
                    amount.error(null);
                    invalidAmount = false;
                }
                updatePresets();
            }
        });

        LinearLayout actions = screen.column();
        actions.addView(screen.button(getString(setup ? R.string.cash_flow_next : R.string.cash_flow_budget_save),
                true, () -> save(setup)), screen.size(MATCH, WRAP));
        if (setup) {
            screen.space(actions, 8);
            actions.addView(screen.softPillButton(
                    getString(R.string.cash_flow_budget_skip),
                    screen.pillNeutral,
                    screen.green,
                    this::complete), screen.size(MATCH, WRAP));
        }
        screen.footer(actions, setup ? 26 : 32);
        setContentView(screen.root);
        screen.root.requestFocus();

        final boolean populateInput = state == null;
        AppExecutors.diskIO(() -> {
            long current = db.getMonthlyBudget(userId, month);
            AppExecutors.mainThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (populateInput && amount.value().isEmpty()) {
                    amount.amount(current);
                    updatePresets();
                }
                if (!setup && clearMenuButton != null) {
                    clearMenuButton.setVisibility(current > 0 ? View.VISIBLE : View.GONE);
                }
            });
        });
    }

    private void addPresets(boolean showCustomLink) {
        screen.space(screen.body, 18);
        screen.body.addView(screen.text(getString(R.string.cash_flow_budget_presets), 13, screen.muted, true));
        for (int i = 0; i < PRESETS.length; i += 2) {
            screen.space(screen.body, 8);
            LinearLayout row = screen.horizontal();
            for (int index = i; index < i + 2; index++) {
                long value = PRESETS[index];
                MaterialButton button = screen.button(Transaction.rupiah(value), false, () -> {
                    amount.amount(value);
                    hideKeyboard();
                    screen.root.requestFocus();
                    updatePresets();
                });
                button.setCheckable(true);
                button.setCornerRadius(screen.dp(12));
                button.setMinWidth(0);
                button.setTextSize(13);
                button.setFontFeatureSettings("tnum");
                button.setPadding(screen.dp(6), 0, screen.dp(6), 0);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, WRAP, 1f);
                if (index > i) params.setMarginStart(screen.dp(8));
                row.addView(button, params);
                presetButtons[index] = button;
            }
            screen.body.addView(row, screen.size(MATCH, WRAP));
        }
        if (showCustomLink) {
            screen.space(screen.body, 10);
            MaterialButton custom = screen.button(getString(R.string.cash_flow_budget_custom), false, () -> {
                amount.input.requestFocus();
                amount.input.setSelection(amount.input.length());
                getSystemService(InputMethodManager.class).showSoftInput(amount.input, InputMethodManager.SHOW_IMPLICIT);
            });
            custom.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            custom.setPadding(0, 0, 0, 0);
            screen.body.addView(custom, screen.size(MATCH, WRAP));
        }
        updatePresets();
    }

    private void updatePresets() {
        String digits = CashScreen.digits(amount.value());
        for (int i = 0; i < PRESETS.length; i++) {
            MaterialButton button = presetButtons[i];
            if (button == null) continue;
            boolean selected = digits.equals(Long.toString(PRESETS[i]));
            button.setChecked(selected);
            button.setBackgroundTintList(ColorStateList.valueOf(selected ? screen.mint : screen.surface));
            button.setTextColor(selected ? screen.green : screen.ink);
            button.setStrokeColor(ColorStateList.valueOf(selected ? screen.green : screen.outline));
            button.setStrokeWidth(screen.dp(selected ? 2 : 1));
        }
    }

    private void addClearMenu() {
        clearMenuButton = new ImageButton(this);
        clearMenuButton.setImageResource(R.drawable.ic_cash_more_vert);
        clearMenuButton.setImageTintList(ColorStateList.valueOf(screen.green));
        clearMenuButton.setBackground(screen.clickable(screen.surface, 24, 0));
        clearMenuButton.setPadding(0, 0, 0, 0);
        clearMenuButton.setContentDescription(getString(R.string.cash_flow_budget_actions));
        clearMenuButton.setOnClickListener(anchor -> {
            hideKeyboard();
            screen.showConfirmSheet(
                    getString(R.string.cash_clear) + "?",
                    "Batas anggaran bulan ini akan dihapus. Anda dapat mengaturnya kembali kapan saja.",
                    getString(R.string.cash_clear),
                    true,
                    () -> {
                        if (saving) return;
                        saving = true;
                        AppExecutors.diskIO(() -> {
                            db.setMonthlyBudget(userId, month, 0);
                            AppExecutors.mainThread(() -> {
                                saving = false;
                                if (isFinishing() || isDestroyed()) return;
                                complete();
                            });
                        });
                    });
        });
        screen.header.addView(clearMenuButton, screen.size(48, 48));
    }

    private void save(boolean setup) {
        if (saving) return;
        try {
            long value = Long.parseLong(CashScreen.digits(amount.value()));
            if (value > 0) {
                saving = true;
                AppExecutors.diskIO(() -> {
                    db.setMonthlyBudget(userId, month, value);
                    AppExecutors.mainThread(() -> {
                        saving = false;
                        if (isFinishing() || isDestroyed()) return;
                        if (!setup) Toast.makeText(this, R.string.cash_flow_budget_saved, Toast.LENGTH_SHORT).show();
                        complete();
                    });
                });
                return;
            }
        } catch (NumberFormatException ignored) {
            // A blank field or an amount outside the supported range remains editable.
        }
        invalidAmount = true;
        amount.error(getString(R.string.cash_flow_budget_invalid));
    }

    private void complete() {
        hideKeyboard();
        setResult(RESULT_OK);
        finish();
    }

    private void hideKeyboard() {
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(amount.input.getWindowToken(), 0);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(EXTRA_MONTH, month);
        state.putString("draft", amount.value());
        state.putBoolean("invalid", invalidAmount);
    }
}
