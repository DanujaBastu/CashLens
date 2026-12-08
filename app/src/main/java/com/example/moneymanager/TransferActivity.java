package com.example.moneymanager;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;

import com.google.android.material.button.MaterialButton;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import static com.example.moneymanager.CashScreen.MATCH;
import static com.example.moneymanager.CashScreen.WRAP;

public class TransferActivity extends AppCompatActivity {
    static final String EXTRA_FROM_WALLET_ID = "from_wallet_id";
    private static final long[] QUICK_AMOUNTS = {50_000, 100_000, 250_000, 500_000};

    private final MaterialButton[] quickButtons = new MaterialButton[QUICK_AMOUNTS.length];
    private DBHelper db;
    private String userId;
    private CashScreen screen;
    private List<Wallet> wallets = new ArrayList<>();
    private long fromWalletId = -1;
    private long toWalletId = -1;
    private boolean saving;

    private ImageView fromIcon;
    private TextView fromTitle;
    private TextView fromDetail;
    private ImageView toIcon;
    private TextView toTitle;
    private TextView toDetail;
    private ImageButton swapButton;
    private TextView walletError;
    private CashScreen.Field amountField;
    private CashScreen.Field notesField;
    private MaterialButton submitButton;

    static Intent intent(Context context, long fromWalletId) {
        return new Intent(context, TransferActivity.class)
                .putExtra(EXTRA_FROM_WALLET_ID, fromWalletId);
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
        fromWalletId = state == null
                ? getIntent().getLongExtra(EXTRA_FROM_WALLET_ID, -1)
                : state.getLong("fromWalletId", -1);
        toWalletId = state == null ? -1 : state.getLong("toWalletId", -1);

        screen = new CashScreen(this, "Transfer antar kantong", this::finish, true);
        buildUi(state);
        setContentView(screen.root);
        screen.root.requestFocus();
        loadWallets();
    }

    private void buildUi(Bundle state) {
        screen.space(screen.body, 8);
        TextView heading = screen.heading("Pindahkan saldo kantong", 24);
        ViewCompat.setAccessibilityHeading(heading, true);
        screen.body.addView(heading, screen.size(MATCH, WRAP));
        screen.space(screen.body, 6);
        screen.body.addView(screen.text(
                "Transfer hanya memindahkan saldo antar kantong dan tidak dihitung sebagai pengeluaran atau pemasukan.",
                14, screen.muted, false), screen.size(MATCH, WRAP));
        screen.space(screen.body, 18);

        screen.body.addView(screen.text("Kantong asal", 12, screen.muted, true));
        screen.space(screen.body, 4);
        LinearLayout fromRow = screen.row("Memuat kantong…", "", R.drawable.ic_cash_wallet, () -> pickWallet(true));
        fromIcon = (ImageView) fromRow.getChildAt(0);
        LinearLayout fromLabels = (LinearLayout) fromRow.getChildAt(1);
        fromTitle = (TextView) fromLabels.getChildAt(0);
        fromDetail = (TextView) fromLabels.getChildAt(1);
        screen.body.addView(fromRow, screen.size(MATCH, WRAP));

        // Centered Circular Swap Button between Source & Destination Pockets
        LinearLayout swapBar = screen.horizontal();
        swapBar.setGravity(Gravity.CENTER);
        swapBar.setPadding(0, screen.dp(6), 0, screen.dp(2));
        View leftLine = new View(this);
        leftLine.setBackgroundColor(screen.outline);
        swapBar.addView(leftLine, new LinearLayout.LayoutParams(0, screen.dp(1), 1f));

        swapButton = new ImageButton(this);
        swapButton.setImageResource(R.drawable.ic_cash_swap_vert);
        swapButton.setImageTintList(ColorStateList.valueOf(screen.green));
        swapButton.setBackgroundResource(R.drawable.cash_circle_mint);
        swapButton.setPadding(screen.dp(12), screen.dp(12), screen.dp(12), screen.dp(12));
        swapButton.setContentDescription("Tukar kantong asal dan kantong tujuan");
        swapButton.setEnabled(false);
        swapButton.setOnClickListener(v -> swapWallets());
        LinearLayout.LayoutParams swapLp = screen.size(48, 48);
        swapLp.setMargins(screen.dp(12), 0, screen.dp(12), 0);
        swapBar.addView(swapButton, swapLp);

        View rightLine = new View(this);
        rightLine.setBackgroundColor(screen.outline);
        swapBar.addView(rightLine, new LinearLayout.LayoutParams(0, screen.dp(1), 1f));
        screen.body.addView(swapBar, screen.size(MATCH, WRAP));

        screen.body.addView(screen.text("Kantong tujuan", 12, screen.muted, true));
        screen.space(screen.body, 4);
        LinearLayout toRow = screen.row("Memuat kantong…", "", R.drawable.ic_cash_transfer, () -> pickWallet(false));
        toIcon = (ImageView) toRow.getChildAt(0);
        LinearLayout toLabels = (LinearLayout) toRow.getChildAt(1);
        toTitle = (TextView) toLabels.getChildAt(0);
        toDetail = (TextView) toLabels.getChildAt(1);
        screen.body.addView(toRow, screen.size(MATCH, WRAP));

        walletError = screen.text("", 12, CashScreen.ERROR, true);
        walletError.setPadding(0, screen.dp(4), 0, 0);
        walletError.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        walletError.setVisibility(View.GONE);
        screen.body.addView(walletError, screen.size(MATCH, WRAP));
        screen.space(screen.body, 16);

        amountField = screen.currency("Nominal transfer", "Masukkan nominal dalam rupiah");
        amountField.input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                updateQuickAmounts();
            }
        });
        screen.body.addView(amountField.group, screen.size(MATCH, WRAP));

        // Quick Amount Chips (Rp50.000, Rp100.000, Rp250.000, Rp500.000)
        addQuickAmountChips();
        screen.space(screen.body, 14);

        notesField = screen.field("Catatan (opsional)", "Contoh: Tarik tunai atau isi saldo", "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 16);
        screen.body.addView(notesField.group, screen.size(MATCH, WRAP));

        if (state != null) {
            amountField.input.setText(state.getString("amount", ""));
            notesField.input.setText(state.getString("notes", ""));
        }
        updateQuickAmounts();

        submitButton = screen.button("Transfer sekarang", true, this::submit);
        submitButton.setEnabled(false);
        screen.inlineFooter(submitButton, 24, 24);
    }

    private void addQuickAmountChips() {
        screen.space(screen.body, 10);
        for (int i = 0; i < QUICK_AMOUNTS.length; i += 2) {
            if (i > 0) screen.space(screen.body, 8);
            LinearLayout row = screen.horizontal();
            for (int index = i; index < i + 2; index++) {
                long value = QUICK_AMOUNTS[index];
                MaterialButton chip = screen.button(Transaction.rupiah(value), false, () -> {
                    amountField.amount(value);
                    amountField.error(null);
                    hideKeyboard();
                    screen.root.requestFocus();
                    updateQuickAmounts();
                });
                chip.setCheckable(true);
                chip.setCornerRadius(screen.dp(12));
                chip.setMinWidth(0);
                chip.setTextSize(13);
                chip.setFontFeatureSettings("tnum");
                chip.setPadding(screen.dp(6), 0, screen.dp(6), 0);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP, 1f);
                if (index > i) lp.setMarginStart(screen.dp(8));
                row.addView(chip, lp);
                quickButtons[index] = chip;
            }
            screen.body.addView(row, screen.size(MATCH, WRAP));
        }
    }

    private void updateQuickAmounts() {
        String digits = CashScreen.digits(amountField.value());
        for (int i = 0; i < QUICK_AMOUNTS.length; i++) {
            MaterialButton chip = quickButtons[i];
            if (chip == null) continue;
            boolean selected = digits.equals(Long.toString(QUICK_AMOUNTS[i]));
            chip.setChecked(selected);
            chip.setBackgroundTintList(ColorStateList.valueOf(selected ? screen.mint : screen.surface));
            chip.setTextColor(selected ? screen.green : screen.ink);
            chip.setStrokeColor(ColorStateList.valueOf(selected ? screen.green : screen.outline));
            chip.setStrokeWidth(screen.dp(selected ? 2 : 1));
        }
    }

    private void swapWallets() {
        if (wallets.size() < 2) return;
        long temp = fromWalletId;
        fromWalletId = toWalletId;
        toWalletId = temp;
        if (CashScreen.animationsEnabled(this) && swapButton != null) {
            swapButton.animate().rotationBy(180f).setDuration(220).start();
        }
        renderWalletSelections();
    }

    private void loadWallets() {
        AppExecutors.diskIO(() -> {
            List<Wallet> loaded = db.getWalletsWithBalances(userId);
            AppExecutors.mainThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                wallets = loaded;
                if (wallets.size() < 2) {
                    Toast.makeText(this, "Minimal diperlukan 2 kantong untuk transfer", Toast.LENGTH_SHORT).show();
                    finish();
                    return;
                }
                if (findWallet(fromWalletId) == null) fromWalletId = wallets.get(0).id;
                if (findWallet(toWalletId) == null || toWalletId == fromWalletId) {
                    for (Wallet w : wallets) {
                        if (w.id != fromWalletId) {
                            toWalletId = w.id;
                            break;
                        }
                    }
                }
                submitButton.setEnabled(true);
                if (swapButton != null) swapButton.setEnabled(true);
                renderWalletSelections();
            });
        });
    }

    private Wallet findWallet(long id) {
        for (Wallet wallet : wallets) {
            if (wallet.id == id) return wallet;
        }
        return null;
    }

    private void renderWalletSelections() {
        Wallet from = findWallet(fromWalletId);
        Wallet to = findWallet(toWalletId);
        if (from != null) {
            fromIcon.setImageResource(CashScreen.walletIcon(from));
            fromTitle.setText(from.name);
            fromDetail.setText("Saldo · " + Transaction.rupiah(from.balance));
            fromDetail.setVisibility(View.VISIBLE);
        }
        if (to != null) {
            toIcon.setImageResource(CashScreen.walletIcon(to));
            toTitle.setText(to.name);
            toDetail.setText("Saldo · " + Transaction.rupiah(to.balance));
            toDetail.setVisibility(View.VISIBLE);
        }
        if (from != null && to != null && from.id != to.id) {
            setWalletError(null);
        }
    }

    private void pickWallet(boolean isSource) {
        if (wallets.isEmpty()) return;
        hideKeyboard();
        long currentId = isSource ? fromWalletId : toWalletId;
        screen.showWalletPickerSheet(
                isSource ? "Pilih kantong asal" : "Pilih kantong tujuan",
                wallets,
                currentId,
                picked -> {
                    if (isSource) fromWalletId = picked.id;
                    else toWalletId = picked.id;
                    renderWalletSelections();
                });
    }

    private void setWalletError(String message) {
        if (message == null || message.isEmpty()) {
            walletError.setText("");
            walletError.setVisibility(View.GONE);
        } else {
            walletError.setText(message);
            walletError.setVisibility(View.VISIBLE);
        }
    }

    private void submit() {
        if (saving) return;
        hideKeyboard();
        Wallet from = findWallet(fromWalletId);
        Wallet to = findWallet(toWalletId);
        if (from == null || to == null) return;

        boolean valid = true;
        if (from.id == to.id) {
            setWalletError("Kantong asal dan kantong tujuan tidak boleh sama.");
            valid = false;
        } else {
            setWalletError(null);
        }

        long amount = 0;
        String amountError = null;
        String digits = CashScreen.digits(amountField.value());
        try {
            if (!digits.isEmpty()) amount = Long.parseLong(digits);
            if (amount <= 0) amountError = getString(R.string.cash_amount_positive);
        } catch (NumberFormatException e) {
            amountError = "Angka tidak valid";
        }
        amountField.error(amountError);
        if (amountError != null) valid = false;
        if (!valid) return;

        saving = true;
        submitButton.setEnabled(false);
        final long transferAmount = amount;
        final String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        final String notes = notesField.value();
        AppExecutors.diskIO(() -> {
            boolean ok = db.insertTransfer(userId, from, to, transferAmount, today, notes);
            AppExecutors.mainThread(() -> {
                saving = false;
                if (isFinishing() || isDestroyed()) return;
                submitButton.setEnabled(true);
                if (!ok) {
                    Toast.makeText(this, "Transfer gagal disimpan", Toast.LENGTH_SHORT).show();
                    return;
                }
                setResult(RESULT_OK);
                finish();
            });
        });
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus != null) {
            getSystemService(InputMethodManager.class)
                    .hideSoftInputFromWindow(focus.getWindowToken(), 0);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putLong("fromWalletId", fromWalletId);
        state.putLong("toWalletId", toWalletId);
        if (amountField != null) {
            state.putString("amount", amountField.value());
            state.putString("notes", notesField.value());
        }
    }
}
