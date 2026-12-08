package com.example.moneymanager;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.app.DatePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.RoundedBitmapDrawable;
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory;
import androidx.core.view.ViewCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.moneymanager.databinding.ActivityMainBinding;
import com.example.moneymanager.databinding.ItemCashCategoryBinding;
import com.example.moneymanager.databinding.ItemCashWalletAddBinding;
import com.example.moneymanager.databinding.ItemCashWalletBinding;
import com.example.moneymanager.databinding.ItemTransactionBinding;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;
import java.math.BigInteger;
import java.text.NumberFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    static final Locale INDONESIAN = new Locale("id", "ID");
    static final String EXTRA_INSIGHT_DESTINATION = "insight_destination";
    private static final String HISTORY_KEY = "showing_history";
    private static final String PREFS = "cash_lens";
    private static final String KEY_HIDE_BALANCE = "hide_balance";
    private static final int RECENT_LIMIT = 3;

    private static final int FILTER_ALL = 0;
    private static final int FILTER_EXPENSE = 1;
    private static final int FILTER_INCOME = 2;
    private static final int FILTER_TRANSFER = 3;

    private static final int PERIOD_ALL = 0;
    private static final int PERIOD_LAST_DAYS = 1;
    private static final int PERIOD_DATE = 2;
    private static final int PERIOD_MONTH = 3;
    private static final int PERIOD_YEAR = 4;

    private ActivityMainBinding b;
    private DBHelper db;
    private TransactionAdapter adapter;
    private String userId;
    private int currentTabId = R.id.navHome;
    private boolean hideBalance;
    private BigInteger monthlyExpense = BigInteger.ZERO;
    private List<Transaction> cachedTransactions = new ArrayList<>();
    private List<Wallet> cachedWallets = new ArrayList<>();
    private Map<Long, String> cachedWalletNames = new HashMap<>();
    private long cachedBudget;
    private ObjectAnimator saveAnimation;
    private OnBackPressedCallback historyBack;
    private int loadToken;

    // History Search & Multi-Filter state
    private String searchQuery = "";
    private int filterType = FILTER_ALL;
    private String filterCategory = "";
    private long filterWalletId = -1;
    private int filterPeriodMode = PERIOD_MONTH;
    private int filterPeriodDays = 7;
    private String filterPeriodValue = "";
    private String filterPeriodLabel = "";

    private VoiceInputSheet activeVoiceSheet;

    private final ActivityResultLauncher<Intent> addTransaction =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                Intent data = result.getData();
                if (result.getResultCode() == RESULT_OK && data != null) {
                    showSaved(data.getBooleanExtra(FormActivity.EXTRA_INCOME, false));
                }
            });

    private final ActivityResultLauncher<Intent> transferLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    Snackbar.make(b.getRoot(), R.string.cash_transfer_saved, Snackbar.LENGTH_SHORT)
                            .setAnchorView(b.bottomNav.getRoot())
                            .show();
                }
            });

    private final ActivityResultLauncher<Intent> recognizeVoice =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != RESULT_OK || result.getData() == null) return;

                ArrayList<String> matches = result.getData()
                        .getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                if (matches == null) return;
                for (String transcript : matches) {
                    if (transcript == null || transcript.trim().isEmpty()) continue;
                    launchFormFromVoice(transcript);
                    break;
                }
            });

    private final ActivityResultLauncher<String> audioPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (isFinishing() || isDestroyed()) return;
                if (granted) {
                    openVoiceBottomSheet();
                } else {
                    Snackbar.make(b.getRoot(),
                                    "Izin mikrofon diperlukan untuk mencatat transaksi dengan suara.",
                                    Snackbar.LENGTH_LONG)
                            .setAnchorView(b.bottomNav.getRoot())
                            .show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        userId = SessionManager.getActiveUserId(this);
        if (userId == null) {
            openAuth();
            return;
        }
        b = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        hideBalance = prefs.getBoolean(KEY_HIDE_BALANCE, false);

        setDefaultCurrentMonthPeriod();
        if (savedInstanceState != null) {
            searchQuery = savedInstanceState.getString("searchQuery", "");
            filterType = savedInstanceState.getInt("filterType", FILTER_ALL);
            filterCategory = savedInstanceState.getString("filterCategory", "");
            filterWalletId = savedInstanceState.getLong("filterWalletId", -1);
            filterPeriodMode = savedInstanceState.getInt("filterPeriodMode", filterPeriodMode);
            filterPeriodDays = savedInstanceState.getInt("filterPeriodDays", 7);
            filterPeriodValue = savedInstanceState.getString("filterPeriodValue", filterPeriodValue);
            filterPeriodLabel = savedInstanceState.getString("filterPeriodLabel", filterPeriodLabel);
        }

        db = DBHelper.getInstance(this);
        adapter = new TransactionAdapter(this::showTransactionDetail);
        b.recycler.setLayoutManager(new LinearLayoutManager(this));
        b.recycler.setAdapter(adapter);

        historyBack = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                selectHomeTab(R.id.navHome);
            }
        };
        getOnBackPressedDispatcher().addCallback(this, historyBack);

        CashScreen.bindBottomNav(
                b.bottomNav,
                currentTabId,
                this::onBottomTabSelected,
                () -> addTransaction.launch(new Intent(this, FormActivity.class))
        );

        setupHistoryFilters();

        if (savedInstanceState != null && savedInstanceState.getBoolean(HISTORY_KEY)) {
            selectHomeTab(R.id.navHistory);
        }
        applyInsightDestination(getIntent());

        updateEyeToggleUi();
        b.btnToggleBalance.setOnClickListener(v -> toggleBalanceVisibility());
        b.btnAll.setOnClickListener(v -> selectHomeTab(R.id.navHistory));

        View.OnClickListener manualEntry = v -> addTransaction.launch(new Intent(this, FormActivity.class));
        b.btnManual.setOnClickListener(manualEntry);
        b.btnIncome.setOnClickListener(v -> addTransaction.launch(new Intent(this, FormActivity.class)
                .putExtra(FormActivity.EXTRA_PRESELECT_INCOME, true)));
        b.btnScan.setOnClickListener(v -> addTransaction.launch(new Intent(this, FormActivity.class)
                .putExtra(FormActivity.EXTRA_OPEN_RECEIPT, true)));
        b.btnVoice.setOnClickListener(v -> startVoiceEntry());
        b.btnAccount.setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));
        b.budgetCard.setOnClickListener(v -> editBudget());
        b.btnTransfer.setOnClickListener(v -> openTransferFrom(-1));
        b.btnCreatePocket.setOnClickListener(v -> openCreatePocket());
        b.btnResetFilter.setOnClickListener(v -> resetHistoryFilters());
    }

    private void setupHistoryFilters() {
        if (!searchQuery.isEmpty()) {
            b.etHistorySearch.setText(searchQuery);
        }
        b.etHistorySearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                searchQuery = s == null ? "" : s.toString();
                applyHistoryFilters();
            }
        });

        b.btnFilterTypeAll.setOnClickListener(v -> selectTypeFilter(FILTER_ALL));
        b.btnFilterTypeExpense.setOnClickListener(v -> selectTypeFilter(FILTER_EXPENSE));
        b.btnFilterTypeIncome.setOnClickListener(v -> selectTypeFilter(FILTER_INCOME));
        b.btnFilterTypeTransfer.setOnClickListener(v -> selectTypeFilter(FILTER_TRANSFER));

        b.btnFilterCategory.setOnClickListener(v -> openCategoryFilterSheet());
        b.btnFilterWallet.setOnClickListener(v -> openWalletFilterSheet());

        b.btnPeriodFilter.setOnClickListener(v -> showPeriodFilterSheet());
        b.btnClearPeriod.setOnClickListener(v -> {
            resetPeriodToCurrentMonth();
            applyHistoryFilters();
        });
        updatePeriodPillUi();
        updateHistoryFilterPillsUi();
    }

    private void selectTypeFilter(int type) {
        if (filterType == type) return;
        filterType = type;
        if (!filterCategory.isEmpty()) {
            if (filterType == FILTER_EXPENSE && !Transaction.isCategoryFor(filterCategory, false)) {
                filterCategory = "";
            } else if (filterType == FILTER_INCOME && !Transaction.isCategoryFor(filterCategory, true)) {
                filterCategory = "";
            }
        }
        updateHistoryFilterPillsUi();
        applyHistoryFilters();
    }

    private void openCategoryFilterSheet() {
        CashScreen helper = new CashScreen(this, null, null, true);
        String[] options = filterType == FILTER_INCOME
                ? Transaction.INCOME_CATEGORIES
                : (filterType == FILTER_EXPENSE ? Transaction.CATEGORIES : Transaction.allCategories());
        helper.showCategoryFilterSheet(options, filterCategory, selected -> {
            filterCategory = selected == null ? "" : selected;
            updateHistoryFilterPillsUi();
            applyHistoryFilters();
        });
    }

    private void openWalletFilterSheet() {
        CashScreen helper = new CashScreen(this, null, null, true);
        helper.showWalletFilterSheet(cachedWallets, filterWalletId, selectedId -> {
            filterWalletId = selectedId;
            updateHistoryFilterPillsUi();
            applyHistoryFilters();
        });
    }

    private void syncSelectedWalletFilter(List<Wallet> wallets) {
        if (filterWalletId > 0) {
            boolean exists = false;
            for (Wallet wallet : wallets) {
                if (wallet.id == filterWalletId) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                filterWalletId = -1;
            }
        }
        updateHistoryFilterPillsUi();
    }

    private void updateHistoryFilterPillsUi() {
        if (b == null) return;
        styleFilterPill(b.btnFilterTypeAll, b.tvFilterTypeAll, filterType == FILTER_ALL,
                getString(R.string.cash_filter_all),
                filterType == FILTER_ALL ? "Filter semua jenis transaksi, aktif" : "Filter semua jenis transaksi");
        styleFilterPill(b.btnFilterTypeExpense, b.tvFilterTypeExpense, filterType == FILTER_EXPENSE,
                getString(R.string.cash_filter_expense),
                filterType == FILTER_EXPENSE ? "Filter pengeluaran, aktif" : "Filter pengeluaran");
        styleFilterPill(b.btnFilterTypeIncome, b.tvFilterTypeIncome, filterType == FILTER_INCOME,
                getString(R.string.cash_filter_income),
                filterType == FILTER_INCOME ? "Filter pemasukan, aktif" : "Filter pemasukan");
        styleFilterPill(b.btnFilterTypeTransfer, b.tvFilterTypeTransfer, filterType == FILTER_TRANSFER,
                getString(R.string.cash_filter_transfer),
                filterType == FILTER_TRANSFER ? "Filter transfer, aktif" : "Filter transfer");

        boolean catActive = filterCategory != null && !filterCategory.isEmpty();
        String catText = catActive ? filterCategory + " ▾" : "Kategori ▾";
        styleFilterPill(b.btnFilterCategory, b.tvFilterCategory, catActive, catText,
                catActive ? "Filter kategori aktif: " + filterCategory + ". Ketuk untuk mengubah."
                        : "Filter kategori: Semua kategori. Ketuk untuk memilih.");

        String selectedWalletName = filterWalletId > 0 ? cachedWalletNames.get(filterWalletId) : null;
        boolean walletActive = selectedWalletName != null && !selectedWalletName.isEmpty();
        String walletText = walletActive ? selectedWalletName + " ▾" : "Kantong ▾";
        styleFilterPill(b.btnFilterWallet, b.tvFilterWallet, walletActive, walletText,
                walletActive ? "Filter kantong aktif: " + selectedWalletName + ". Ketuk untuk mengubah."
                        : "Filter kantong: Semua kantong. Ketuk untuk memilih.");
    }

    private void styleFilterPill(View container, TextView label, boolean active, String text, String contentDesc) {
        int fill = active ? getColor(R.color.emerald_ice) : Color.WHITE;
        int stroke = active ? getColor(R.color.emerald_midnight) : getColor(R.color.cash_outline);
        int textColor = active ? getColor(R.color.emerald_midnight) : getColor(R.color.cash_secondary);

        label.setText(text);
        label.setTextColor(textColor);
        label.setTypeface(active ? CashScreen.fontSemiBold(this) : CashScreen.fontMedium(this));
        label.setBackground(new RippleDrawable(
                ColorStateList.valueOf(0x200E3B2E),
                CashScreen.shape(this, fill, 999, stroke, 1),
                null));
        container.setSelected(active);
        container.setContentDescription(contentDesc);
    }

    private void setDefaultCurrentMonthPeriod() {
        Calendar now = Calendar.getInstance();
        filterPeriodMode = PERIOD_MONTH;
        filterPeriodValue = new SimpleDateFormat("yyyy-MM", Locale.US).format(now.getTime());
        filterPeriodLabel = new SimpleDateFormat("MMM yyyy", INDONESIAN).format(now.getTime());
    }

    private boolean isCustomPeriodSelected() {
        if (filterPeriodMode != PERIOD_MONTH) return true;
        String currentMonth = new SimpleDateFormat("yyyy-MM", Locale.US).format(Calendar.getInstance().getTime());
        return !currentMonth.equals(filterPeriodValue);
    }

    private void resetPeriodToCurrentMonth() {
        setDefaultCurrentMonthPeriod();
        updatePeriodPillUi();
    }

    private void updatePeriodPillUi() {
        if (b == null) return;
        boolean customPeriod = isCustomPeriodSelected();
        int fill = customPeriod ? getColor(R.color.emerald_ice) : Color.WHITE;
        int stroke = customPeriod ? getColor(R.color.emerald_midnight) : getColor(R.color.cash_outline);
        int textColor = customPeriod ? getColor(R.color.emerald_midnight) : getColor(R.color.cash_text);
        int iconTint = getColor(R.color.emerald_midnight);

        String displayLabel = filterPeriodMode == PERIOD_ALL
                ? "Semua waktu"
                : (filterPeriodLabel == null || filterPeriodLabel.isEmpty()
                ? new SimpleDateFormat("MMM yyyy", INDONESIAN).format(Calendar.getInstance().getTime())
                : filterPeriodLabel);

        b.periodPillBg.setBackground(new RippleDrawable(
                ColorStateList.valueOf(0x200E3B2E),
                CashScreen.shape(this, fill, 999, stroke, 1),
                null));
        ImageViewCompat.setImageTintList(b.iconPeriodFilter, ColorStateList.valueOf(iconTint));
        b.tvPeriodFilter.setTextColor(textColor);
        b.tvPeriodFilter.setTypeface(customPeriod ? CashScreen.fontSemiBold(this) : CashScreen.fontMedium(this));
        b.tvPeriodFilter.setText(displayLabel + " ▾");
        b.btnPeriodFilter.setSelected(customPeriod);
        b.btnPeriodFilter.setContentDescription(customPeriod
                ? "Filter periode aktif: " + displayLabel + ". Ketuk untuk mengubah."
                : "Filter periode bulan ini: " + displayLabel + ". Ketuk untuk mengubah periode.");
        b.clearPeriodBg.setBackground(new RippleDrawable(
                ColorStateList.valueOf(0x200E3B2E),
                CashScreen.shape(this, getColor(R.color.emerald_ice), 999, getColor(R.color.emerald_midnight), 1),
                null));
        b.btnClearPeriod.setContentDescription("Reset filter periode ke bulan ini");
        b.btnClearPeriod.setVisibility(customPeriod ? View.VISIBLE : View.GONE);
    }

    private void showPeriodFilterSheet() {
        CashScreen screen = new CashScreen(this, null, null, true);
        ScrollView scroller = new ScrollView(this);
        scroller.setVerticalScrollBarEnabled(false);

        LinearLayout content = screen.column();
        TextView heading = screen.heading("Filter Periode", 19);
        ViewCompat.setAccessibilityHeading(heading, true);
        content.addView(heading, screen.size(CashScreen.MATCH, CashScreen.WRAP));
        screen.space(content, 14);

        final BottomSheetDialog[] sheetHolder = new BottomSheetDialog[1];

        // Bagian A — Rentang Hari Terakhir (1–30 Hari)
        content.addView(screen.text("Rentang Hari Terakhir (1–30 Hari)", 13, screen.muted, true),
                screen.size(CashScreen.MATCH, CashScreen.WRAP));
        screen.space(content, 8);

        LinearLayout rangeCard = screen.card();
        final int[] presets = {1, 7, 14, 30};
        final MaterialButton[] presetBtns = new MaterialButton[presets.length];
        final int[] draftDays = {Math.max(1, Math.min(30, filterPeriodDays))};

        TextView daysLabel = screen.heading("", 16);
        daysLabel.setTextColor(screen.green);
        daysLabel.setFontFeatureSettings("tnum");
        daysLabel.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);

        SeekBar seekBar = new SeekBar(this);
        seekBar.setMax(29);
        seekBar.setProgress(draftDays[0] - 1);
        seekBar.setProgressTintList(ColorStateList.valueOf(screen.green));
        seekBar.setThumbTintList(ColorStateList.valueOf(screen.green));
        seekBar.setContentDescription("Pilih jumlah hari terakhir dari 1 sampai 30 hari");

        Runnable syncRangeUi = () -> {
            int d = draftDays[0];
            daysLabel.setText(d == 1 ? "1 hari terakhir (Hari ini)" : d + " hari terakhir");
            for (int i = 0; i < presets.length; i++) {
                MaterialButton btn = presetBtns[i];
                if (btn == null) continue;
                boolean selected = presets[i] == d;
                btn.setBackgroundTintList(ColorStateList.valueOf(selected ? screen.green : screen.surface));
                btn.setTextColor(selected ? Color.WHITE : screen.ink);
                btn.setStrokeColor(ColorStateList.valueOf(selected ? screen.green : screen.outline));
                btn.setStrokeWidth(screen.dp(1));
            }
        };

        LinearLayout presetRow = screen.horizontal();
        for (int i = 0; i < presets.length; i++) {
            final int presetVal = presets[i];
            MaterialButton chipBtn = screen.button(presetVal + " hr", false, () -> {
                draftDays[0] = presetVal;
                seekBar.setProgress(presetVal - 1);
                syncRangeUi.run();
            });
            chipBtn.setCornerRadius(screen.dp(12));
            chipBtn.setTextSize(13);
            chipBtn.setMinWidth(0);
            chipBtn.setPadding(screen.dp(4), 0, screen.dp(4), 0);
            chipBtn.setContentDescription(presetVal == 1 ? "1 hari (Hari ini)" : presetVal + " hari terakhir");
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, screen.dp(48), 1f);
            if (i > 0) lp.setMarginStart(screen.dp(6));
            presetRow.addView(chipBtn, lp);
            presetBtns[i] = chipBtn;
        }
        rangeCard.addView(presetRow, screen.size(CashScreen.MATCH, CashScreen.WRAP));
        screen.space(rangeCard, 12);

        rangeCard.addView(daysLabel, screen.size(CashScreen.MATCH, CashScreen.WRAP));
        screen.space(rangeCard, 6);

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                draftDays[0] = progress + 1;
                syncRangeUi.run();
            }

            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        rangeCard.addView(seekBar, screen.size(CashScreen.MATCH, CashScreen.WRAP));

        LinearLayout boundsRow = screen.horizontal();
        TextView minLbl = screen.text("1 hari", 11, screen.muted, false);
        boundsRow.addView(minLbl, new LinearLayout.LayoutParams(0, CashScreen.WRAP, 1f));
        TextView maxLbl = screen.text("30 hari", 11, screen.muted, false);
        maxLbl.setGravity(Gravity.END);
        boundsRow.addView(maxLbl, new LinearLayout.LayoutParams(0, CashScreen.WRAP, 1f));
        rangeCard.addView(boundsRow, screen.size(CashScreen.MATCH, CashScreen.WRAP));
        screen.space(rangeCard, 12);

        syncRangeUi.run();

        MaterialButton applyRangeBtn = screen.button("Terapkan Rentang", true, () -> {
            filterPeriodMode = PERIOD_LAST_DAYS;
            filterPeriodDays = draftDays[0];
            filterPeriodValue = "";
            filterPeriodLabel = draftDays[0] == 1 ? "Hari ini" : draftDays[0] + " hari terakhir";
            if (sheetHolder[0] != null) sheetHolder[0].dismiss();
            updatePeriodPillUi();
            applyHistoryFilters();
        });
        rangeCard.addView(applyRangeBtn, screen.size(CashScreen.MATCH, CashScreen.WRAP));
        content.addView(rangeCard, screen.size(CashScreen.MATCH, CashScreen.WRAP));

        screen.space(content, 16);

        // Bagian B — Pilih Langsung Tanggal, Bulan, atau Tahun
        content.addView(screen.text("Pilih Langsung Tanggal, Bulan, atau Tahun", 13, screen.muted, true),
                screen.size(CashScreen.MATCH, CashScreen.WRAP));
        screen.space(content, 8);

        content.addView(screen.row(
                "Pilih Tanggal Spesifik",
                "Saring transaksi pada 1 tanggal tertentu",
                R.drawable.ic_cash_calendar,
                () -> {
                    if (sheetHolder[0] != null) sheetHolder[0].dismiss();
                    openSpecificDatePicker();
                }), screen.size(CashScreen.MATCH, CashScreen.WRAP));
        screen.space(content, 8);

        content.addView(screen.row(
                "Pilih Bulan & Tahun",
                "Tampilkan seluruh transaksi dalam 1 bulan",
                R.drawable.ic_cash_calendar,
                () -> {
                    if (sheetHolder[0] != null) sheetHolder[0].dismiss();
                    openHistoryMonthYearPicker();
                }), screen.size(CashScreen.MATCH, CashScreen.WRAP));
        screen.space(content, 8);

        content.addView(screen.row(
                "Pilih Tahun",
                "Tampilkan seluruh transaksi dalam 1 tahun penuh",
                R.drawable.ic_cash_calendar,
                () -> {
                    if (sheetHolder[0] != null) sheetHolder[0].dismiss();
                    openHistoryYearPicker();
                }), screen.size(CashScreen.MATCH, CashScreen.WRAP));
        screen.space(content, 8);

        content.addView(screen.row(
                "Semua Waktu",
                "Tampilkan seluruh riwayat transaksi tanpa batas tanggal",
                R.drawable.ic_cash_calendar,
                () -> {
                    if (sheetHolder[0] != null) sheetHolder[0].dismiss();
                    filterPeriodMode = PERIOD_ALL;
                    filterPeriodValue = "";
                    filterPeriodLabel = "Semua waktu";
                    updatePeriodPillUi();
                    applyHistoryFilters();
                }), screen.size(CashScreen.MATCH, CashScreen.WRAP));

        screen.space(content, 16);

        MaterialButton resetCurrentMonth = screen.softPillButton(
                "Reset ke Bulan Ini",
                screen.pillNeutral,
                screen.ink,
                () -> {
                    if (sheetHolder[0] != null) sheetHolder[0].dismiss();
                    resetPeriodToCurrentMonth();
                    applyHistoryFilters();
                });
        content.addView(resetCurrentMonth, screen.size(CashScreen.MATCH, CashScreen.WRAP));

        scroller.addView(content, new ScrollView.LayoutParams(CashScreen.MATCH, CashScreen.WRAP));
        sheetHolder[0] = CashScreen.createBottomSheet(this, scroller);
        sheetHolder[0].show();
    }

    private void openSpecificDatePicker() {
        Calendar cal = Calendar.getInstance();
        if (filterPeriodMode == PERIOD_DATE && !filterPeriodValue.isEmpty()) {
            try {
                Date parsed = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(filterPeriodValue);
                if (parsed != null) cal.setTime(parsed);
            } catch (ParseException ignored) {
            }
        }
        DatePickerDialog picker = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    Calendar picked = Calendar.getInstance();
                    picked.set(year, month, dayOfMonth);
                    filterPeriodMode = PERIOD_DATE;
                    filterPeriodValue = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(picked.getTime());
                    filterPeriodLabel = new SimpleDateFormat("d MMM yyyy", INDONESIAN).format(picked.getTime());
                    updatePeriodPillUi();
                    applyHistoryFilters();
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH));
        picker.show();
    }

    private void openHistoryMonthYearPicker() {
        Calendar cal = Calendar.getInstance();
        if (filterPeriodMode == PERIOD_MONTH && filterPeriodValue.length() == 7) {
            try {
                Date parsed = new SimpleDateFormat("yyyy-MM", Locale.US).parse(filterPeriodValue);
                if (parsed != null) cal.setTime(parsed);
            } catch (ParseException ignored) {
            }
        }
        CashScreen helper = new CashScreen(this, null, null, true);
        helper.showMonthYearPickerSheet(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                (year, monthZeroBased) -> {
                    Calendar picked = Calendar.getInstance();
                    picked.set(Calendar.YEAR, year);
                    picked.set(Calendar.MONTH, monthZeroBased);
                    picked.set(Calendar.DAY_OF_MONTH, 1);
                    filterPeriodMode = PERIOD_MONTH;
                    filterPeriodValue = new SimpleDateFormat("yyyy-MM", Locale.US).format(picked.getTime());
                    filterPeriodLabel = new SimpleDateFormat("MMM yyyy", INDONESIAN).format(picked.getTime());
                    updatePeriodPillUi();
                    applyHistoryFilters();
                });
    }

    private void openHistoryYearPicker() {
        int initialYear = Calendar.getInstance().get(Calendar.YEAR);
        if (filterPeriodMode == PERIOD_YEAR && filterPeriodValue.length() == 4) {
            try {
                initialYear = Integer.parseInt(filterPeriodValue);
            } catch (NumberFormatException ignored) {
            }
        }
        CashScreen helper = new CashScreen(this, null, null, true);
        helper.showYearPickerSheet(initialYear, year -> {
            filterPeriodMode = PERIOD_YEAR;
            filterPeriodValue = String.valueOf(year);
            filterPeriodLabel = "Tahun " + year;
            updatePeriodPillUi();
            applyHistoryFilters();
        });
    }

    private void resetHistoryFilters() {
        searchQuery = "";
        filterType = FILTER_ALL;
        filterCategory = "";
        filterWalletId = -1;
        resetPeriodToCurrentMonth();

        b.etHistorySearch.setText("");
        updateHistoryFilterPillsUi();
        applyHistoryFilters();
    }

    private boolean hasActiveHistoryFilter() {
        return !searchQuery.trim().isEmpty()
                || filterType != FILTER_ALL
                || !filterCategory.isEmpty()
                || filterWalletId > 0
                || isCustomPeriodSelected();
    }

    private boolean matchesPeriod(Transaction t, String rangeStartKey, String rangeEndKey) {
        if (filterPeriodMode == PERIOD_ALL) return true;
        String d = t.date;
        if (d == null || d.length() < 4) return false;
        switch (filterPeriodMode) {
            case PERIOD_LAST_DAYS:
                return d.length() >= 10
                        && d.substring(0, 10).compareTo(rangeStartKey) >= 0
                        && d.substring(0, 10).compareTo(rangeEndKey) <= 0;
            case PERIOD_DATE:
                return d.equals(filterPeriodValue);
            case PERIOD_MONTH:
                return d.startsWith(filterPeriodValue + "-");
            case PERIOD_YEAR:
                return d.startsWith(filterPeriodValue + "-");
            default:
                return true;
        }
    }

    private void applyHistoryFilters() {
        if (b == null) return;
        String needle = searchQuery == null ? "" : searchQuery.trim().toLowerCase(INDONESIAN);
        String rangeStartKey = "";
        String rangeEndKey = "";
        if (filterPeriodMode == PERIOD_LAST_DAYS) {
            SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            Calendar end = Calendar.getInstance();
            rangeEndKey = iso.format(end.getTime());
            Calendar start = (Calendar) end.clone();
            start.add(Calendar.DAY_OF_YEAR, -(Math.max(1, Math.min(30, filterPeriodDays)) - 1));
            rangeStartKey = iso.format(start.getTime());
        }

        List<Transaction> filtered = new ArrayList<>();
        BigInteger filteredIncome = BigInteger.ZERO;
        BigInteger filteredExpense = BigInteger.ZERO;

        for (Transaction t : cachedTransactions) {
            if (!matchesPeriod(t, rangeStartKey, rangeEndKey)) continue;
            if (filterType == FILTER_EXPENSE && (t.isTransfer || t.income)) continue;
            if (filterType == FILTER_INCOME && (t.isTransfer || !t.income)) continue;
            if (filterType == FILTER_TRANSFER && !t.isTransfer) continue;

            if (!filterCategory.isEmpty()
                    && !filterCategory.equals(Transaction.displayCategory(t.category == null ? "" : t.category))) {
                continue;
            }
            if (filterWalletId > 0 && t.walletId != filterWalletId) continue;

            if (!needle.isEmpty() && !matchesSearch(t, needle)) continue;

            filtered.add(t);
            if (!t.isTransfer) {
                BigInteger amount = BigInteger.valueOf(t.amount);
                if (t.income) {
                    filteredIncome = filteredIncome.add(amount);
                } else {
                    filteredExpense = filteredExpense.add(amount);
                }
            }
        }

        adapter.submit(filtered, cachedWalletNames);

        boolean activeFilter = hasActiveHistoryFilter();
        if (filtered.isEmpty()) {
            b.historyEmptyContainer.setVisibility(View.VISIBLE);
            b.historyEmpty.setText(cachedTransactions.isEmpty()
                    ? R.string.cash_empty_transactions
                    : R.string.cash_empty_filtered);
            b.btnResetFilter.setVisibility(activeFilter ? View.VISIBLE : View.GONE);
        } else {
            b.historyEmptyContainer.setVisibility(View.GONE);
        }

        String incomeText = "+" + Transaction.rupiah(filteredIncome);
        String expenseText = "-" + Transaction.rupiah(filteredExpense);
        b.tvHistoryIncome.setText(incomeText);
        b.tvHistoryExpense.setText(expenseText);
        b.historySummaryCard.setContentDescription(
                "Ringkasan riwayat: Pemasukan " + Transaction.rupiah(filteredIncome)
                        + ", Pengeluaran " + Transaction.rupiah(filteredExpense));
    }

    private boolean matchesSearch(Transaction t, String needle) {
        return containsIgnoreCase(t.title, needle)
                || containsIgnoreCase(t.store, needle)
                || containsIgnoreCase(t.notes, needle);
    }

    private boolean containsIgnoreCase(String field, String needle) {
        return field != null && field.toLowerCase(INDONESIAN).contains(needle);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (historyBack != null) outState.putBoolean(HISTORY_KEY, historyBack.isEnabled());
        outState.putString("searchQuery", searchQuery);
        outState.putInt("filterType", filterType);
        outState.putString("filterCategory", filterCategory);
        outState.putLong("filterWalletId", filterWalletId);
        outState.putInt("filterPeriodMode", filterPeriodMode);
        outState.putInt("filterPeriodDays", filterPeriodDays);
        outState.putString("filterPeriodValue", filterPeriodValue);
        outState.putString("filterPeriodLabel", filterPeriodLabel);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        applyInsightDestination(intent);
    }

    private void onBottomTabSelected(int id) {
        if (id == R.id.navInsight) {
            CashScreen.switchTab(this, new Intent(this, AnalysisActivity.class));
            return;
        }
        if (id == R.id.navMap) {
            CashScreen.switchTab(this, new Intent(this, SpendingMapActivity.class));
            return;
        }
        selectHomeTab(id);
    }

    private void selectHomeTab(int id) {
        currentTabId = id == R.id.navHistory ? R.id.navHistory : R.id.navHome;
        CashScreen.updateBottomNavSelection(b.bottomNav, currentTabId);
        showHistory(currentTabId == R.id.navHistory);
    }

    private void applyInsightDestination(Intent intent) {
        if (b == null) return;
        int item = intent.getIntExtra(EXTRA_INSIGHT_DESTINATION, 0);
        if (item == R.id.navHome || item == R.id.navHistory) {
            selectHomeTab(item);
            intent.removeExtra(EXTRA_INSIGHT_DESTINATION);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        userId = SessionManager.getActiveUserId(this);
        if (userId == null) {
            openAuth();
            return;
        }
        if (b != null) {
            AppLockHelper.enforceLock(this, userId, b.getRoot());
            CashScreen.updateBottomNavSelection(b.bottomNav, currentTabId);
            loadHeaderAvatar();
        }
        reloadData();
    }

    private void loadHeaderAvatar() {
        if (b == null || userId == null) return;
        final String activeUser = userId;
        final int targetPx = CashScreen.dp(this, 48);
        AppExecutors.diskIO(() -> {
            Bitmap bmp = SessionManager.loadProfileAvatar(this, activeUser, targetPx);
            AppExecutors.mainThread(() -> {
                if (isFinishing() || isDestroyed() || b == null) return;
                if (bmp != null) {
                    RoundedBitmapDrawable circular = RoundedBitmapDrawableFactory.create(getResources(), bmp);
                    circular.setCircular(true);
                    int inset = CashScreen.dp(this, 2);
                    b.btnAccount.setPadding(inset, inset, inset, inset);
                    b.btnAccount.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    b.btnAccount.setImageDrawable(circular);
                } else {
                    int pad = CashScreen.dp(this, 12);
                    b.btnAccount.setPadding(pad, pad, pad, pad);
                    b.btnAccount.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                    b.btnAccount.setImageResource(R.drawable.ic_cash_account);
                }
            });
        });
    }

    private void reloadData() {
        if (userId == null) return;
        final String activeUser = userId;
        final String month = currentMonthKey();
        final int token = ++loadToken;
        AppExecutors.diskIO(() -> {
            List<Wallet> wallets = db.getWalletsWithBalances(activeUser);
            Map<Long, String> walletNames = db.getWalletNamesMap(activeUser);
            List<Transaction> transactions = db.getAll(activeUser);
            long budget = db.getMonthlyBudget(activeUser, month);
            AppExecutors.mainThread(() -> {
                if (isFinishing() || isDestroyed() || token != loadToken) return;
                cachedTransactions = transactions;
                cachedBudget = budget;
                cachedWallets = wallets;
                cachedWalletNames = walletNames;
                render(transactions, budget, wallets);
            });
        });
    }

    private void openCreatePocket() {
        if (userId == null) return;
        PocketSheets.showEditor(this, userId, null, message -> {
            reloadData();
            Snackbar.make(b.getRoot(), message, Snackbar.LENGTH_SHORT)
                    .setAnchorView(b.bottomNav.getRoot())
                    .show();
        });
    }

    private void openTransferFrom(long fromWalletId) {
        if (cachedWallets.size() < 2) {
            Snackbar.make(b.getRoot(), "Buat minimal 2 kantong untuk memindahkan saldo", Snackbar.LENGTH_SHORT)
                    .setAnchorView(b.bottomNav.getRoot())
                    .show();
            return;
        }
        transferLauncher.launch(TransferActivity.intent(this, fromWalletId));
    }

    @Override
    protected void onDestroy() {
        if (saveAnimation != null) saveAnimation.cancel();
        if (activeVoiceSheet != null) {
            activeVoiceSheet.dismiss();
            activeVoiceSheet = null;
        }
        super.onDestroy();
    }

    private void toggleBalanceVisibility() {
        hideBalance = !hideBalance;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean(KEY_HIDE_BALANCE, hideBalance)
                .apply();
        updateEyeToggleUi();
        render(cachedTransactions, cachedBudget, cachedWallets);
    }

    private void updateEyeToggleUi() {
        b.btnToggleBalance.setImageResource(hideBalance ? R.drawable.ic_cash_eye_off : R.drawable.ic_cash_eye);
        b.btnToggleBalance.setContentDescription(getString(
                hideBalance ? R.string.cash_show_balance : R.string.cash_hide_balance));
    }

    private String formatAmount(BigInteger amount) {
        return hideBalance ? getString(R.string.cash_balance_masked) : Transaction.rupiah(amount);
    }

    private String formatAmount(long amount) {
        return hideBalance ? getString(R.string.cash_balance_masked) : Transaction.rupiah(amount);
    }

    private void openAuth() {
        startActivity(AuthActivity.intent(this, false, false)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }

    private void showHistory(boolean show) {
        b.historyContent.setVisibility(show ? View.VISIBLE : View.GONE);
        b.homeContent.setVisibility(show ? View.GONE : View.VISIBLE);
        historyBack.setEnabled(show);
    }

    private void showTransactionDetail(Transaction transaction) {
        TransactionDetailSheet.show(this, transaction, cachedWalletNames, new TransactionDetailSheet.Listener() {
            @Override
            public void onEdit(Transaction target) {
                editTransaction(target);
            }

            @Override
            public void onDelete(Transaction target) {
                deleteTransaction(target);
            }
        });
    }

    private void deleteTransaction(Transaction transaction) {
        if (userId == null || transaction == null) return;
        final String activeUser = userId;
        final long deleteId = transaction.id;
        final String photoPath = transaction.photoPath;
        AppExecutors.diskIO(() -> {
            boolean ok = db.delete(activeUser, deleteId) == 1;
            if (ok && photoPath != null && !photoPath.trim().isEmpty()) {
                new File(photoPath).delete();
            }
            AppExecutors.mainThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (ok) {
                    reloadData();
                    Snackbar.make(b.getRoot(), "Transaksi dihapus", Snackbar.LENGTH_SHORT)
                            .setAnchorView(b.bottomNav.getRoot())
                            .show();
                } else {
                    Snackbar.make(b.getRoot(), "Transaksi gagal dihapus", Snackbar.LENGTH_SHORT)
                            .setAnchorView(b.bottomNav.getRoot())
                            .show();
                }
            });
        });
    }

    private void editTransaction(Transaction transaction) {
        startActivity(new Intent(this, FormActivity.class).putExtra("id", transaction.id));
    }

    private void startVoiceEntry() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            startLegacyVoiceEntry();
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            audioPermission.launch(Manifest.permission.RECORD_AUDIO);
            return;
        }
        openVoiceBottomSheet();
    }

    private void openVoiceBottomSheet() {
        if (activeVoiceSheet != null) {
            activeVoiceSheet.dismiss();
        }
        activeVoiceSheet = VoiceInputSheet.show(this, this::launchFormFromVoice);
    }

    private void startLegacyVoiceEntry() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, INDONESIAN.toLanguageTag())
                .putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.cash_voice_prompt));
        try {
            recognizeVoice.launch(intent);
        } catch (ActivityNotFoundException e) {
            Snackbar.make(b.getRoot(), R.string.cash_voice_unavailable, Snackbar.LENGTH_SHORT)
                    .setAnchorView(b.bottomNav.getRoot())
                    .show();
        }
    }

    private void launchFormFromVoice(String transcript) {
        if (transcript == null || transcript.trim().isEmpty()) return;
        VoiceExpense expense = VoiceExpense.parse(transcript);
        addTransaction.launch(new Intent(this, FormActivity.class)
                .putExtra(FormActivity.EXTRA_AMOUNT, expense.amount)
                .putExtra(FormActivity.EXTRA_TITLE, expense.title)
                .putExtra(FormActivity.EXTRA_CATEGORY, expense.category)
                .putExtra(FormActivity.EXTRA_PRESELECT_INCOME, expense.income));
    }

    private void showSaved(boolean income) {
        if (b.homeContent.getVisibility() == View.VISIBLE && CashScreen.animationsEnabled(this)) {
            if (saveAnimation != null) saveAnimation.cancel();
            float offset = 10 * getResources().getDisplayMetrics().density;
            saveAnimation = ObjectAnimator.ofPropertyValuesHolder(b.tvTotal,
                    PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, -offset, 0f),
                    PropertyValuesHolder.ofFloat(View.ALPHA, 0.5f, 1f));
            saveAnimation.setDuration(280);
            saveAnimation.setInterpolator(new DecelerateInterpolator());
            saveAnimation.start();
        }

        Snackbar.make(b.getRoot(),
                        income ? "Pemasukan ditambahkan" : "Pengeluaran ditambahkan",
                        Snackbar.LENGTH_SHORT)
                .setAnchorView(b.bottomNav.getRoot())
                .show();
    }

    private String greetingText() {
        String raw = SessionManager.getDisplayName(this);
        if (raw == null || raw.trim().isEmpty()
                || raw.equals(getString(R.string.cash_account_guest))) {
            return getString(R.string.cash_greeting_guest);
        }
        String display = raw.trim();
        int at = display.indexOf('@');
        if (at > 0) display = display.substring(0, at);
        int space = display.indexOf(' ');
        if (space > 0) display = display.substring(0, space);
        return getString(R.string.cash_greeting, display);
    }

    private void render(List<Transaction> transactions, long budget, List<Wallet> wallets) {
        Date now = new Date();
        String monthKey = new SimpleDateFormat("yyyy-MM", Locale.US).format(now);
        String monthPrefix = monthKey + "-";
        String monthLabel = new SimpleDateFormat("MMMM yyyy", INDONESIAN).format(now);

        b.tvGreeting.setText(greetingText());
        b.tvMonth.setText(getString(R.string.cash_subtitle_month, monthLabel));

        Map<Long, String> walletNames = new HashMap<>(cachedWalletNames);
        BigInteger totalWalletBalance = BigInteger.ZERO;
        for (Wallet wallet : wallets) {
            walletNames.put(wallet.id, wallet.name);
            totalWalletBalance = totalWalletBalance.add(wallet.balance);
        }
        cachedWalletNames = walletNames;

        Calendar previous = Calendar.getInstance();
        int todayDay = previous.get(Calendar.DAY_OF_MONTH);
        previous.set(Calendar.DAY_OF_MONTH, 1);
        previous.add(Calendar.MONTH, -1);
        int cutoff = Math.min(todayDay, previous.getActualMaximum(Calendar.DAY_OF_MONTH));
        String prevPrefix = new SimpleDateFormat("yyyy-MM-", Locale.US).format(previous.getTime());

        Map<String, BigInteger> categoryTotals = new HashMap<>();
        BigInteger currentRangeExpense = BigInteger.ZERO;
        BigInteger prevRangeExpense = BigInteger.ZERO;
        monthlyExpense = BigInteger.ZERO;

        for (Transaction transaction : transactions) {
            if (transaction.isTransfer) continue;
            BigInteger amount = BigInteger.valueOf(transaction.amount);
            if (!transaction.income) {
                if (transaction.date.startsWith(monthPrefix)) {
                    monthlyExpense = monthlyExpense.add(amount);
                    if (amount.signum() > 0) {
                        categoryTotals.merge(Transaction.displayCategory(transaction.category), amount, BigInteger::add);
                    }
                    if (dayOf(transaction.date) <= cutoff) {
                        currentRangeExpense = currentRangeExpense.add(amount);
                    }
                } else if (transaction.date.startsWith(prevPrefix) && dayOf(transaction.date) <= cutoff) {
                    prevRangeExpense = prevRangeExpense.add(amount);
                }
            }
        }

        b.tvTotal.setText(formatAmount(totalWalletBalance));
        b.tvComparisonPill.setText(comparisonLabel(currentRangeExpense, prevRangeExpense));
        renderBudget(budget);
        renderWallets(wallets);
        renderCategories(categoryTotals);
        renderRecentTransactions(transactions, walletNames);
        syncSelectedWalletFilter(wallets);
        applyHistoryFilters();
    }

    private int dayOf(String date) {
        if (date == null || date.length() != 10) return 32;
        try {
            return Integer.parseInt(date.substring(8));
        } catch (NumberFormatException e) {
            return 32;
        }
    }

    private String comparisonLabel(BigInteger current, BigInteger previous) {
        if (previous.signum() == 0) {
            return "Pengeluaran bulan ini · " + formatAmount(monthlyExpense);
        }
        double delta = (current.doubleValue() - previous.doubleValue()) / previous.doubleValue();
        long pct = Math.round(Math.abs(delta) * 100d);
        if (pct == 0) {
            return "Pengeluaran stabil dibanding bulan lalu";
        }
        if (delta < 0) {
            return "↓ " + pct + "% lebih hemat dari bulan lalu";
        }
        return "↑ " + pct + "% lebih tinggi dari bulan lalu";
    }

    private void renderWallets(List<Wallet> wallets) {
        b.walletCards.removeAllViews();
        final int activeCount = wallets.size();
        for (Wallet wallet : wallets) {
            ItemCashWalletBinding card = ItemCashWalletBinding.inflate(getLayoutInflater(), b.walletCards, false);
            card.walletIcon.setImageResource(CashScreen.walletIcon(wallet));
            card.walletName.setText(wallet.name);
            if (wallet.hasLinkedCategory()) {
                card.walletCategory.setText("Auto · " + wallet.shortLinkedCategory());
                card.walletCategory.setVisibility(View.VISIBLE);
            } else {
                card.walletCategory.setVisibility(View.GONE);
            }

            String balanceText = formatAmount(wallet.balance);
            card.walletBalance.setText(balanceText);

            StringBuilder desc = new StringBuilder(wallet.name)
                    .append(", saldo ").append(balanceText);
            if (wallet.hasLinkedCategory()) {
                desc.append(", otomatis untuk ").append(wallet.linkedCategory);
            }
            if (wallet.hasTarget()) {
                int pct = wallet.getProgressPercent();
                card.walletTargetGroup.setVisibility(View.VISIBLE);
                card.walletTargetProgress.setProgress(pct);
                card.walletTargetPercent.setText(pct + "% dari target");
                desc.append(", tercapai ").append(pct).append(" persen dari target");
            } else {
                card.walletTargetGroup.setVisibility(View.GONE);
            }
            card.getRoot().setContentDescription(desc.toString());
            card.getRoot().setOnClickListener(v -> PocketSheets.showDetail(
                    this,
                    userId,
                    wallet,
                    activeCount,
                    hideBalance,
                    new PocketSheets.DetailListener() {
                        @Override
                        public void onAddMoney(Wallet target) {
                            addTransaction.launch(new Intent(MainActivity.this, FormActivity.class)
                                    .putExtra(FormActivity.EXTRA_PRESELECT_INCOME, true)
                                    .putExtra(FormActivity.EXTRA_PRESELECT_WALLET_ID, target.id));
                        }

                        @Override
                        public void onTransfer(Wallet target) {
                            openTransferFrom(target.id);
                        }

                        @Override
                        public void onPocketChanged(String message) {
                            reloadData();
                            Snackbar.make(b.getRoot(), message, Snackbar.LENGTH_SHORT)
                                    .setAnchorView(b.bottomNav.getRoot())
                                    .show();
                        }
                    }));
            b.walletCards.addView(card.getRoot());
        }

        ItemCashWalletAddBinding addCard = ItemCashWalletAddBinding.inflate(
                getLayoutInflater(), b.walletCards, false);
        addCard.getRoot().setOnClickListener(v -> openCreatePocket());
        b.walletCards.addView(addCard.getRoot());
    }

    private void renderBudget(long budget) {
        int mintAccent = getColor(R.color.emerald_mint);
        int white = 0xFFFFFFFF;
        int warning = getColor(R.color.cash_warning_bg);
        if (budget == 0) {
            b.budgetProgress.setProgress(0);
            b.budgetProgress.setIndicatorColor(mintAccent);
            b.tvBudgetUsed.setTextColor(getColor(R.color.cash_budget_text));
            b.tvBudgetUsed.setText("Belum diatur");
            b.tvBudgetSpent.setText("Terpakai " + formatAmount(monthlyExpense));
            b.tvBudget.setText("Ketuk atur batas");
            return;
        }

        double used = monthlyExpense.doubleValue() / budget;
        boolean exceeded = used > 1d;
        NumberFormat percent = NumberFormat.getPercentInstance(INDONESIAN);
        percent.setMaximumFractionDigits(1);
        b.budgetProgress.setIndicatorColor(exceeded ? warning : mintAccent);
        b.budgetProgress.setProgress((int) Math.round(Math.min(used, 1d) * b.budgetProgress.getMax()));
        b.tvBudgetUsed.setTextColor(exceeded ? warning : white);
        b.tvBudgetUsed.setText((exceeded ? "Melebihi · " : "") + percent.format(used));
        b.tvBudgetSpent.setText("Terpakai " + formatAmount(monthlyExpense));
        b.tvBudget.setText("Batas " + formatAmount(budget));
    }

    private void editBudget() {
        startActivity(BudgetActivity.intent(this, currentMonthKey(), false));
    }

    static String currentMonthKey() {
        return new SimpleDateFormat("yyyy-MM", Locale.US).format(new Date());
    }

    private void renderCategories(Map<String, BigInteger> totals) {
        b.categoryRows.removeAllViews();
        b.categoriesEmpty.setVisibility(totals.isEmpty() ? View.VISIBLE : View.GONE);
        if (totals.isEmpty()) return;

        List<Map.Entry<String, BigInteger>> sorted = new ArrayList<>(totals.entrySet());
        sorted.sort(Map.Entry.<String, BigInteger>comparingByValue().reversed()
                .thenComparing(Map.Entry.comparingByKey()));
        double totalSpent = monthlyExpense.signum() > 0 ? monthlyExpense.doubleValue() : 1d;
        for (Map.Entry<String, BigInteger> entry : sorted) {
            ItemCashCategoryBinding row = ItemCashCategoryBinding.inflate(getLayoutInflater(), b.categoryRows, false);
            double ratio = Math.min(1d, Math.max(0d, entry.getValue().doubleValue() / totalSpent));
            int pct = (int) Math.round(ratio * 100d);
            row.categoryName.setText(entry.getKey() + " · " + pct + "%");
            row.categoryAmount.setText(Transaction.rupiah(entry.getValue()));
            row.categoryProgress.setProgress((int) Math.round(ratio * row.categoryProgress.getMax()));
            b.categoryRows.addView(row.getRoot());
        }
    }

    private void renderRecentTransactions(List<Transaction> transactions, Map<Long, String> walletNames) {
        b.recentEmpty.setVisibility(transactions.isEmpty() ? View.VISIBLE : View.GONE);
        b.recentRows.removeAllViews();
        for (int index = 0; index < Math.min(RECENT_LIMIT, transactions.size()); index++) {
            ItemTransactionBinding row = ItemTransactionBinding.inflate(getLayoutInflater(), b.recentRows, false);
            TransactionAdapter.bind(row, transactions.get(index), walletNames, this::showTransactionDetail);
            b.recentRows.addView(row.getRoot());
        }
    }
}
