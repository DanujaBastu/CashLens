package com.example.moneymanager;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.view.ViewCompat;

import com.google.android.material.button.MaterialButton;

import static com.example.moneymanager.CashScreen.MATCH;
import static com.example.moneymanager.CashScreen.WRAP;

public class BudgetActivity extends AppCompatActivity {
    private static final String EXTRA_SETUP = "setup_budget";
    private static final String EXTRA_MONTH = "budget_month";
    private static final long[] PRESETS = {500_000, 1_000_000, 1_500_000, 2_000_000};

    private final MaterialButton[] presetButtons = new MaterialButton[PRESETS.length];
    private SharedPreferences preferences;
    private CashScreen screen;
    private CashScreen.Field amount;
    private String month;
    private boolean invalidAmount;

    static Intent intent(Context context, String month, boolean setup) {
        return new Intent(context, BudgetActivity.class)
                .putExtra(EXTRA_MONTH, month)
                .putExtra(EXTRA_SETUP, setup);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences("cash_lens", MODE_PRIVATE);
        boolean setup = getIntent().getBooleanExtra(EXTRA_SETUP, false);
        month = state == null ? getIntent().getStringExtra(EXTRA_MONTH) : state.getString(EXTRA_MONTH);
        if (month == null) month = MainActivity.currentMonthKey();
        long current = MainActivity.monthlyBudget(preferences, month);

        screen = new CashScreen(this, getString(R.string.cash_flow_budget), this::finish, true);
        screen.space(screen.body, setup ? 10 : 20);
        TextView heading = screen.heading(getString(setup
                ? R.string.cash_flow_budget_setup_heading : R.string.cash_flow_budget_edit_heading), 26);
        ViewCompat.setAccessibilityHeading(heading, true);
        screen.body.addView(heading);
        screen.space(screen.body, setup ? 12 : 40);
        if (setup) {
            screen.body.addView(screen.text(getString(R.string.cash_flow_budget_setup_intro), 16, screen.ink, false));
            screen.space(screen.body, 24);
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
        if (state == null) amount.amount(current);
        else {
            amount.input.setText(state.getString("draft", ""));
            invalidAmount = state.getBoolean("invalid");
        }
        screen.body.addView(amount.group);
        if (setup) {
            addPresets();
        } else {
            screen.space(screen.body, 34);
            screen.body.addView(screen.text(getString(R.string.cash_flow_budget_edit_intro), 16, screen.ink, false));
            if (current > 0) addClearMenu();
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
                if (setup) updatePresets();
            }
        });

        LinearLayout actions = screen.column();
        actions.addView(screen.button(getString(setup ? R.string.cash_flow_next : R.string.cash_flow_budget_save),
                true, () -> save(setup)), screen.size(MATCH, WRAP));
        if (setup) {
            screen.space(actions, 8);
            actions.addView(screen.button(getString(R.string.cash_flow_budget_skip), false, this::complete),
                    screen.size(MATCH, WRAP));
        }
        screen.footer(actions, setup ? 26 : 60);
        setContentView(screen.root);
        screen.root.requestFocus();
    }

    private void addPresets() {
        screen.space(screen.body, 24);
        screen.body.addView(screen.text(getString(R.string.cash_flow_budget_presets), 14, screen.ink, true));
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
                button.setCornerRadius(screen.dp(8));
                button.setMinWidth(0);
                button.setPadding(screen.dp(4), 0, screen.dp(4), 0);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, WRAP, 1f);
                if (index > i) params.setMarginStart(screen.dp(8));
                row.addView(button, params);
                presetButtons[index] = button;
            }
            screen.body.addView(row, screen.size(MATCH, WRAP));
        }
        screen.space(screen.body, 12);
        MaterialButton custom = screen.button(getString(R.string.cash_flow_budget_custom), false, () -> {
            amount.input.requestFocus();
            amount.input.setSelection(amount.input.length());
            getSystemService(InputMethodManager.class).showSoftInput(amount.input, InputMethodManager.SHOW_IMPLICIT);
        });
        custom.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        custom.setPadding(0, 0, 0, 0);
        screen.body.addView(custom, screen.size(MATCH, WRAP));
        updatePresets();
    }

    private void updatePresets() {
        String digits = CashScreen.digits(amount.value());
        for (int i = 0; i < PRESETS.length; i++) {
            MaterialButton button = presetButtons[i];
            boolean selected = digits.equals(Long.toString(PRESETS[i]));
            button.setChecked(selected);
            button.setBackgroundTintList(ColorStateList.valueOf(selected ? screen.mint : screen.surface));
            button.setStrokeColor(ColorStateList.valueOf(selected ? screen.green : getColor(R.color.cash_flow_line)));
            button.setStrokeWidth(screen.dp(selected ? 2 : 1));
        }
    }

    private void addClearMenu() {
        ImageButton button = new ImageButton(this);
        button.setImageResource(android.R.drawable.ic_menu_more);
        button.setImageTintList(ColorStateList.valueOf(screen.green));
        button.setBackground(screen.clickable(screen.surface, 24, 0));
        button.setPadding(0, 0, 0, 0);
        button.setContentDescription(getString(R.string.cash_flow_budget_actions));
        button.setOnClickListener(anchor -> {
            PopupMenu menu = new PopupMenu(this, anchor);
            menu.getMenu().add(R.string.cash_clear);
            menu.setOnMenuItemClickListener(item -> {
                preferences.edit().putLong(MainActivity.budgetKey(month), 0).apply();
                complete();
                return true;
            });
            menu.show();
        });
        screen.header.addView(button, screen.size(48, 48));
    }

    private void save(boolean setup) {
        try {
            long value = Long.parseLong(CashScreen.digits(amount.value()));
            if (value > 0) {
                preferences.edit().putLong(MainActivity.budgetKey(month), value).apply();
                if (!setup) Toast.makeText(this, R.string.cash_flow_budget_saved, Toast.LENGTH_SHORT).show();
                complete();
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
