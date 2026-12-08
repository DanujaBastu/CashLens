package com.example.moneymanager;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;

import com.example.moneymanager.databinding.ItemCashCategoryBinding;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.formatter.ValueFormatter;
import com.github.mikephil.charting.highlight.Highlight;
import com.github.mikephil.charting.listener.OnChartValueSelectedListener;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.example.moneymanager.CashScreen.MATCH;
import static com.example.moneymanager.CashScreen.WRAP;

public class AnalysisActivity extends AppCompatActivity {

    private static final int[] DONUT_PALETTE = {
            0xFF0E3B2E,
            0xFF174D38,
            0xFF2E7D5B,
            0xFF5EBE97,
            0xFF96DEC0,
            0xFFD6F7E8
    };

    private static final String TAB_EXPENSE = "expense";
    private static final String TAB_INCOME = "income";
    private static final String TAB_BUDGET = "budget";
    private static final String PAGE_CATEGORY_EDIT = "categoryEdit";
    private static final int TREND_MONTHS = 6;

    private final Calendar reportMonth = Calendar.getInstance();
    private final NumberFormat percent = NumberFormat.getPercentInstance(MainActivity.INDONESIAN);

    private DBHelper db;
    private String userId;
    private String activeTab = TAB_EXPENSE;
    private String editingCategory;
    private CashScreen.Field activeLimit;
    private String limitDraft;
    private boolean savingLimit;
    private int loadToken;
    private View currentRoot;
    private TextView exportStatusBanner;

    private final ActivityResultLauncher<String> exportCsvLauncher =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("text/csv"),
                    uri -> exportReport(uri, false));

    private final ActivityResultLauncher<String> exportPdfLauncher =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("application/pdf"),
                    uri -> exportReport(uri, true));

    private AnalyticsSnapshot snapshot = AnalyticsSnapshot.empty();

    private static final class AnalyticsSnapshot {
        final String monthKey;
        final String monthTitle;
        final long monthlyBudget;
        final Map<String, Long> categoryBudgets;
        final Map<String, BigInteger> expenseByCategory;
        final Map<String, BigInteger> incomeByCategory;
        final BigInteger monthExpense;
        final BigInteger monthIncome;
        final String[] trendShortLabels;
        final String[] trendFullLabels;
        final BigInteger[] trendExpense;
        final BigInteger[] trendIncome;

        AnalyticsSnapshot(String monthKey, String monthTitle, long monthlyBudget,
                          Map<String, Long> categoryBudgets,
                          Map<String, BigInteger> expenseByCategory,
                          Map<String, BigInteger> incomeByCategory,
                          BigInteger monthExpense, BigInteger monthIncome,
                          String[] trendShortLabels, String[] trendFullLabels,
                          BigInteger[] trendExpense, BigInteger[] trendIncome) {
            this.monthKey = monthKey;
            this.monthTitle = monthTitle;
            this.monthlyBudget = monthlyBudget;
            this.categoryBudgets = categoryBudgets;
            this.expenseByCategory = expenseByCategory;
            this.incomeByCategory = incomeByCategory;
            this.monthExpense = monthExpense;
            this.monthIncome = monthIncome;
            this.trendShortLabels = trendShortLabels;
            this.trendFullLabels = trendFullLabels;
            this.trendExpense = trendExpense;
            this.trendIncome = trendIncome;
        }

        static AnalyticsSnapshot empty() {
            BigInteger[] zeros = new BigInteger[TREND_MONTHS];
            String[] labels = new String[TREND_MONTHS];
            for (int i = 0; i < TREND_MONTHS; i++) {
                zeros[i] = BigInteger.ZERO;
                labels[i] = "";
            }
            return new AnalyticsSnapshot("", "", 0, new HashMap<>(), new HashMap<>(),
                    new HashMap<>(), BigInteger.ZERO, BigInteger.ZERO, labels, labels, zeros, zeros);
        }
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        CashScreen.disableTabTransitions(this);
        userId = SessionManager.getActiveUserId(this);
        if (userId == null) {
            startActivity(AuthActivity.intent(this, false, false));
            finish();
            return;
        }
        reportMonth.set(Calendar.DAY_OF_MONTH, 1);
        percent.setMaximumFractionDigits(1);
        db = DBHelper.getInstance(this);

        if (saved != null) {
            activeTab = saved.getString("activeTab", TAB_EXPENSE);
            editingCategory = saved.getString("category");
            limitDraft = saved.getString("draft");
            reportMonth.setTimeInMillis(saved.getLong("reportMonth", reportMonth.getTimeInMillis()));
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                handleBack();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        userId = SessionManager.getActiveUserId(this);
        if (userId == null) {
            startActivity(AuthActivity.intent(this, false, false));
            finish();
            return;
        }
        AppLockHelper.enforceLock(this, userId, findViewById(android.R.id.content));
        loadData();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("activeTab", activeTab);
        state.putString("category", editingCategory);
        if (activeLimit != null) state.putString("draft", activeLimit.value());
        state.putLong("reportMonth", reportMonth.getTimeInMillis());
    }

    private void loadData() {
        final String activeUser = userId;
        final long selectedMillis = reportMonth.getTimeInMillis();
        final int token = ++loadToken;
        AppExecutors.diskIO(() -> {
            AnalyticsSnapshot computed = computeSnapshot(activeUser, selectedMillis);
            AppExecutors.mainThread(() -> {
                if (isFinishing() || isDestroyed() || token != loadToken) return;
                snapshot = computed;
                render();
            });
        });
    }

    private AnalyticsSnapshot computeSnapshot(String activeUser, long selectedMillis) {
        Calendar target = Calendar.getInstance();
        target.setTimeInMillis(selectedMillis);
        target.set(Calendar.DAY_OF_MONTH, 1);

        SimpleDateFormat keyFormat = new SimpleDateFormat("yyyy-MM", Locale.US);
        SimpleDateFormat fullFormat = new SimpleDateFormat("MMMM yyyy", MainActivity.INDONESIAN);
        SimpleDateFormat shortFormat = new SimpleDateFormat("MMM", MainActivity.INDONESIAN);

        String targetKey = keyFormat.format(target.getTime());
        String targetTitle = fullFormat.format(target.getTime());

        String[] trendShort = new String[TREND_MONTHS];
        String[] trendFull = new String[TREND_MONTHS];
        BigInteger[] trendExpense = new BigInteger[TREND_MONTHS];
        BigInteger[] trendIncome = new BigInteger[TREND_MONTHS];
        Map<String, Integer> trendIndexByKey = new HashMap<>();

        for (int i = 0; i < TREND_MONTHS; i++) {
            Calendar cursor = (Calendar) target.clone();
            cursor.add(Calendar.MONTH, i - (TREND_MONTHS - 1));
            String key = keyFormat.format(cursor.getTime());
            trendShort[i] = shortFormat.format(cursor.getTime());
            trendFull[i] = fullFormat.format(cursor.getTime());
            trendExpense[i] = BigInteger.ZERO;
            trendIncome[i] = BigInteger.ZERO;
            trendIndexByKey.put(key, i);
        }

        List<Transaction> all = db.getAll(activeUser);
        long budget = db.getMonthlyBudget(activeUser, targetKey);
        Map<String, Long> catBudgets = db.getCategoryBudgets(activeUser, targetKey);

        Map<String, BigInteger> expenseMap = new HashMap<>();
        Map<String, BigInteger> incomeMap = new HashMap<>();
        BigInteger totalExpense = BigInteger.ZERO;
        BigInteger totalIncome = BigInteger.ZERO;

        for (Transaction t : all) {
            if (t.isTransfer || t.amount <= 0 || t.date == null || t.date.length() < 7) continue;
            String txMonth = t.date.substring(0, 7);
            BigInteger amount = BigInteger.valueOf(t.amount);

            Integer trendIndex = trendIndexByKey.get(txMonth);
            if (trendIndex != null) {
                if (t.income) {
                    trendIncome[trendIndex] = trendIncome[trendIndex].add(amount);
                } else {
                    trendExpense[trendIndex] = trendExpense[trendIndex].add(amount);
                }
            }

            if (targetKey.equals(txMonth)) {
                String cat = Transaction.displayCategory(t.category);
                if (t.income) {
                    incomeMap.merge(cat, amount, BigInteger::add);
                    totalIncome = totalIncome.add(amount);
                } else {
                    expenseMap.merge(cat, amount, BigInteger::add);
                    totalExpense = totalExpense.add(amount);
                }
            }
        }

        return new AnalyticsSnapshot(
                targetKey, targetTitle, budget, catBudgets,
                expenseMap, incomeMap, totalExpense, totalIncome,
                trendShort, trendFull, trendExpense, trendIncome
        );
    }

    private void handleBack() {
        if (PAGE_CATEGORY_EDIT.equals(activeTab)) {
            limitDraft = null;
            activeTab = TAB_BUDGET;
            render();
            return;
        }
        finish();
    }

    private void render() {
        if (activeLimit != null && PAGE_CATEGORY_EDIT.equals(activeTab) && limitDraft == null) {
            limitDraft = activeLimit.value();
        }
        activeLimit = null;

        CashScreen screen;
        if (PAGE_CATEGORY_EDIT.equals(activeTab)) {
            screen = buildLimitEditor(editingCategory);
        } else {
            screen = buildInsightDashboard();
        }
        currentRoot = screen.root;
        setContentView(screen.root);
        screen.root.requestFocus();
    }

    private CashScreen buildInsightDashboard() {
        CashScreen screen = new CashScreen(this, getString(R.string.cash_insight), null, true);

        MaterialButton exportBtn = screen.button(getString(R.string.cash_export_short), false,
                () -> showExportFormatDialog(screen));
        exportBtn.setIconResource(R.drawable.ic_cash_export);
        exportBtn.setIconTintResource(R.color.cash_green);
        exportBtn.setIconPadding(screen.dp(6));
        exportBtn.setPadding(screen.dp(12), 0, screen.dp(12), 0);
        exportBtn.setContentDescription(getString(R.string.cash_export_report));
        screen.header.addView(exportBtn, screen.size(WRAP, 48));

        exportStatusBanner = screen.text("", 12, screen.green, true);
        exportStatusBanner.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        exportStatusBanner.setVisibility(View.GONE);
        screen.body.addView(exportStatusBanner, screen.size(MATCH, WRAP));

        addSubTabBar(screen);
        screen.space(screen.body, 12);
        addMonthPicker(screen);
        screen.space(screen.body, 14);

        if (TAB_BUDGET.equals(activeTab)) {
            buildBudgetTab(screen);
        } else {
            boolean isIncome = TAB_INCOME.equals(activeTab);
            buildAnalyticsTab(screen, isIncome);
        }

        screen.navigation(R.id.navInsight, this::navigateTab,
                () -> startActivity(new Intent(this, FormActivity.class)));
        return screen;
    }

    private void addSubTabBar(CashScreen screen) {
        LinearLayout container = screen.horizontal();
        container.setPadding(screen.dp(4), screen.dp(4), screen.dp(4), screen.dp(4));
        container.setBackground(screen.shape(screen.surface, 999, screen.outline));

        container.addView(subTabButton(screen, "Pengeluaran", TAB_EXPENSE),
                new LinearLayout.LayoutParams(0, WRAP, 1f));
        container.addView(subTabButton(screen, "Pemasukan", TAB_INCOME),
                new LinearLayout.LayoutParams(0, WRAP, 1f));
        container.addView(subTabButton(screen, "Anggaran", TAB_BUDGET),
                new LinearLayout.LayoutParams(0, WRAP, 1f));

        screen.body.addView(container, screen.size(MATCH, WRAP));
    }

    private TextView subTabButton(CashScreen screen, String label, String tabId) {
        boolean selected = tabId.equals(activeTab);
        TextView pill = screen.text(label, 13, selected ? 0xFFFFFFFF : screen.muted, true);
        pill.setGravity(Gravity.CENTER);
        pill.setMinHeight(screen.dp(42));
        pill.setPadding(screen.dp(8), screen.dp(10), screen.dp(8), screen.dp(10));
        pill.setBackground(selected
                ? screen.shape(screen.green, 999, 0)
                : screen.clickable(0x00000000, 999, 0));
        pill.setSelected(selected);
        pill.setFocusable(true);
        pill.setClickable(true);
        pill.setOnClickListener(v -> {
            if (!tabId.equals(activeTab)) {
                activeTab = tabId;
                render();
            }
        });
        return pill;
    }

    private void addMonthPicker(CashScreen screen) {
        LinearLayout picker = screen.horizontal();
        picker.setPadding(screen.dp(6), screen.dp(4), screen.dp(6), screen.dp(4));
        picker.setBackground(screen.shape(screen.surface, 16, screen.outline));

        TextView prev = screen.text("‹", 22, screen.green, true);
        prev.setGravity(Gravity.CENTER);
        prev.setBackground(screen.clickable(0x00000000, 24, 0));
        prev.setContentDescription("Bulan sebelumnya");
        prev.setFocusable(true);
        prev.setClickable(true);
        prev.setOnClickListener(v -> changeMonth(-1));
        picker.addView(prev, screen.size(48, 48));

        TextView label = screen.heading(snapshot.monthTitle + " ▾", 16);
        label.setGravity(Gravity.CENTER);
        label.setMinimumHeight(screen.dp(48));
        label.setPadding(screen.dp(8), 0, screen.dp(8), 0);
        label.setBackground(screen.clickable(0x00000000, 12, 0));
        label.setContentDescription("Pilih bulan dan tahun, saat ini " + snapshot.monthTitle);
        label.setClickable(true);
        label.setFocusable(true);
        label.setOnClickListener(v -> screen.showMonthYearPickerSheet(
                reportMonth.get(Calendar.YEAR),
                reportMonth.get(Calendar.MONTH),
                (year, monthZeroBased) -> {
                    reportMonth.set(Calendar.YEAR, year);
                    reportMonth.set(Calendar.MONTH, monthZeroBased);
                    reportMonth.set(Calendar.DAY_OF_MONTH, 1);
                    loadData();
                }));
        picker.addView(label, new LinearLayout.LayoutParams(0, screen.dp(48), 1f));

        TextView next = screen.text("›", 22, screen.green, true);
        next.setGravity(Gravity.CENTER);
        next.setBackground(screen.clickable(0x00000000, 24, 0));
        next.setContentDescription("Bulan berikutnya");
        next.setFocusable(true);
        next.setClickable(true);
        next.setOnClickListener(v -> changeMonth(1));
        picker.addView(next, screen.size(48, 48));

        screen.body.addView(picker, screen.size(MATCH, WRAP));
    }

    private void changeMonth(int delta) {
        reportMonth.add(Calendar.MONTH, delta);
        loadData();
    }

    private void buildAnalyticsTab(CashScreen screen, boolean isIncome) {
        Map<String, BigInteger> categoryTotals = isIncome
                ? snapshot.incomeByCategory : snapshot.expenseByCategory;
        BigInteger total = isIncome ? snapshot.monthIncome : snapshot.monthExpense;

        addDonutChartCard(screen, categoryTotals, total, isIncome);

        if (!isIncome) {
            screen.space(screen.body, 12);
            addContextualInsightBanner(screen);
        }

        screen.space(screen.body, 12);
        addSixMonthTrendCard(screen, isIncome);

        if (!categoryTotals.isEmpty()) {
            screen.space(screen.body, 12);
            addCategoryBreakdownCard(screen, categoryTotals, total);
        }
    }

    private void addDonutChartCard(CashScreen screen, Map<String, BigInteger> groups,
                                   BigInteger total, boolean isIncome) {
        LinearLayout card = screen.card();
        TextView title = screen.heading(
                isIncome ? "Distribusi Pemasukan" : "Distribusi Pengeluaran", 16);
        ViewCompat.setAccessibilityHeading(title, true);
        card.addView(title);

        if (total.signum() == 0 || groups.isEmpty()) {
            screen.space(card, 16);
            LinearLayout empty = screen.column();
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(screen.dp(12), screen.dp(12), screen.dp(12), screen.dp(8));

            ImageView icon = screen.icon(R.drawable.ic_cash_insight);
            icon.setBackgroundResource(R.drawable.cash_icon_background);
            icon.setPadding(screen.dp(14), screen.dp(14), screen.dp(14), screen.dp(14));
            empty.addView(icon, screen.size(56, 56));
            screen.space(empty, 12);

            TextView emptyTitle = screen.heading("Belum ada data bulan ini", 16);
            emptyTitle.setGravity(Gravity.CENTER);
            empty.addView(emptyTitle);
            screen.space(empty, 4);

            TextView emptyDesc = screen.text(
                    isIncome ? "Catat pemasukan untuk melihat proporsi sumber dana Anda."
                            : "Catat pengeluaran untuk melihat rincian kategori dan tren bulanan.",
                    13, screen.muted, false);
            emptyDesc.setGravity(Gravity.CENTER);
            empty.addView(emptyDesc);
            screen.space(empty, 14);

            empty.addView(screen.button("Catat transaksi", true,
                    () -> startActivity(new Intent(this, FormActivity.class))),
                    screen.size(MATCH, WRAP));
            card.addView(empty, screen.size(MATCH, WRAP));
            screen.body.addView(card, screen.size(MATCH, WRAP));
            return;
        }

        card.addView(screen.text("Ketuk segmen grafik untuk melihat nominal kategori",
                12, screen.muted, false));
        screen.space(card, 12);

        List<Map.Entry<String, BigInteger>> ordered = ordered(groups);
        List<PieEntry> entries = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        for (int i = 0; i < ordered.size(); i++) {
            Map.Entry<String, BigInteger> item = ordered.get(i);
            entries.add(new PieEntry(item.getValue().floatValue(), item.getKey(), item.getValue()));
            colors.add(DONUT_PALETTE[i % DONUT_PALETTE.length]);
        }

        PieChart pieChart = new PieChart(this);
        pieChart.setUsePercentValues(false);
        pieChart.getDescription().setEnabled(false);
        pieChart.getLegend().setEnabled(false);
        pieChart.setDrawEntryLabels(false);
        pieChart.setDrawHoleEnabled(true);
        pieChart.setHoleRadius(64f);
        pieChart.setTransparentCircleRadius(68f);
        pieChart.setCenterTextRadiusPercent(90f);
        pieChart.setHoleColor(Color.WHITE);
        pieChart.setTransparentCircleColor(Color.WHITE);
        pieChart.setTransparentCircleAlpha(110);
        pieChart.setRotationEnabled(false);
        pieChart.setHighlightPerTapEnabled(true);
        pieChart.setExtraOffsets(6f, 6f, 6f, 6f);

        Typeface boldFont = screen.fontBold();
        pieChart.setCenterTextTypeface(boldFont);

        String defaultCaption = isIncome ? "Total Masuk" : "Total Keluar";
        CharSequence defaultCenter = buildCenterText(defaultCaption, Transaction.rupiah(total), null);
        pieChart.setCenterText(defaultCenter);

        PieDataSet dataSet = new PieDataSet(entries, "");
        dataSet.setColors(colors);
        dataSet.setSliceSpace(3f);
        dataSet.setSelectionShift(6f);
        dataSet.setDrawValues(false);

        pieChart.setData(new PieData(dataSet));
        pieChart.setContentDescription(defaultCaption + " " + Transaction.rupiah(total));
        pieChart.setOnChartValueSelectedListener(new OnChartValueSelectedListener() {
            @Override
            public void onValueSelected(Entry e, Highlight h) {
                if (!(e instanceof PieEntry)) return;
                PieEntry pe = (PieEntry) e;
                BigInteger value = pe.getData() instanceof BigInteger
                        ? (BigInteger) pe.getData()
                        : BigInteger.valueOf(Math.round(pe.getValue()));
                String share = percent.format(value.doubleValue() / total.doubleValue());
                pieChart.setCenterText(buildCenterText(pe.getLabel(), Transaction.rupiah(value), share));
            }

            @Override
            public void onNothingSelected() {
                pieChart.setCenterText(defaultCenter);
            }
        });

        if (CashScreen.animationsEnabled(this)) {
            pieChart.animateY(450);
        } else {
            pieChart.invalidate();
        }

        card.addView(pieChart, screen.size(MATCH, 248));
        screen.space(card, 12);

        // Custom 2-column legend
        for (int i = 0; i < ordered.size(); i += 2) {
            LinearLayout row = screen.horizontal();
            row.setPadding(0, screen.dp(4), 0, screen.dp(4));
            row.addView(legendItem(screen, ordered.get(i), colors.get(i), total),
                    new LinearLayout.LayoutParams(0, WRAP, 1f));
            if (i + 1 < ordered.size()) {
                View gap = new View(this);
                row.addView(gap, screen.size(12, 1));
                row.addView(legendItem(screen, ordered.get(i + 1), colors.get(i + 1), total),
                        new LinearLayout.LayoutParams(0, WRAP, 1f));
            } else {
                row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
            }
            card.addView(row, screen.size(MATCH, WRAP));
        }

        screen.body.addView(card, screen.size(MATCH, WRAP));
    }

    private CharSequence buildCenterText(String caption, String amount, String extra) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        int startCaption = sb.length();
        sb.append(caption).append("\n");
        sb.setSpan(new ForegroundColorSpan(0xFF52665D),
                startCaption, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new AbsoluteSizeSpan(12, true),
                startCaption, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

        int amountSizeSp = amount.length() > 15 ? 15 : (amount.length() > 12 ? 16 : 19);
        int startAmount = sb.length();
        sb.append(amount);
        sb.setSpan(new ForegroundColorSpan(0xFF071D16),
                startAmount, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new AbsoluteSizeSpan(amountSizeSp, true),
                startAmount, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new StyleSpan(Typeface.BOLD),
                startAmount, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

        if (extra != null && !extra.isEmpty()) {
            int startExtra = sb.length();
            sb.append("\n").append(extra);
            sb.setSpan(new ForegroundColorSpan(getColor(R.color.cash_green)),
                    startExtra, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new AbsoluteSizeSpan(12, true),
                    startExtra, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return sb;
    }

    private LinearLayout legendItem(CashScreen screen, Map.Entry<String, BigInteger> item,
                                    int dotColor, BigInteger total) {
        LinearLayout cell = screen.horizontal();
        View dot = new View(this);
        dot.setBackground(screen.shape(dotColor, 999, 0));
        cell.addView(dot, screen.size(10, 10));

        TextView name = screen.text(item.getKey(), 12, screen.ink, false);
        name.setMaxLines(1);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setPadding(screen.dp(8), 0, screen.dp(6), 0);
        cell.addView(name, new LinearLayout.LayoutParams(0, WRAP, 1f));

        String share = percent.format(item.getValue().doubleValue() / total.doubleValue());
        TextView pct = screen.text(share, 12, screen.muted, true);
        pct.setFontFeatureSettings("tnum");
        cell.addView(pct, screen.size(WRAP, WRAP));
        return cell;
    }

    private void addContextualInsightBanner(CashScreen screen) {
        long budget = snapshot.monthlyBudget;
        BigInteger spent = snapshot.monthExpense;

        LinearLayout banner = screen.horizontal();
        banner.setPadding(screen.dp(14), screen.dp(14), screen.dp(14), screen.dp(14));

        int iconRes;
        int iconTint;
        int titleColor;
        int bodyColor;
        String headline;
        String detail;

        if (budget <= 0) {
            banner.setBackground(screen.clickable(screen.surface, 16, screen.outline));
            banner.setClickable(true);
            banner.setFocusable(true);
            banner.setOnClickListener(v ->
                    startActivity(BudgetActivity.intent(this, snapshot.monthKey, false)));
            iconRes = R.drawable.ic_cash_info;
            iconTint = screen.green;
            titleColor = screen.ink;
            bodyColor = screen.muted;
            headline = "Anggaran bulan ini belum diatur";
            detail = "Ketuk untuk menetapkan batas pengeluaran agar pemantauan lebih terarah.";
        } else if (spent.compareTo(BigInteger.valueOf(budget)) > 0) {
            banner.setBackground(screen.shape(screen.warningBg, 16, 0));
            BigInteger excess = spent.subtract(BigInteger.valueOf(budget));
            double ratio = spent.doubleValue() / budget;
            iconRes = R.drawable.ic_cash_warning;
            iconTint = screen.warningText;
            titleColor = screen.warningText;
            bodyColor = screen.warningText;
            headline = "Pengeluaran melebihi anggaran";
            detail = "Lebih " + Transaction.rupiah(excess) + " (" + percent.format(ratio) + " dari batas).";
        } else {
            banner.setBackground(screen.shape(screen.mint, 16, 0));
            BigInteger remaining = BigInteger.valueOf(budget).subtract(spent);
            double ratio = spent.doubleValue() / budget;
            iconRes = R.drawable.ic_cash_receipt_check;
            iconTint = screen.green;
            titleColor = screen.green;
            bodyColor = screen.ink;
            headline = "Pengeluaran masih terkendali";
            detail = "Sisa anggaran " + Transaction.rupiah(remaining) + " (" + percent.format(ratio) + " terpakai).";
        }

        ImageView icon = screen.icon(iconRes);
        icon.setColorFilter(iconTint);
        banner.addView(icon, screen.size(22, 22));

        LinearLayout copy = screen.column();
        copy.setPadding(screen.dp(12), 0, 0, 0);
        copy.addView(screen.text(headline, 14, titleColor, true));
        TextView detailView = screen.text(detail, 12, bodyColor, false);
        detailView.setPadding(0, screen.dp(2), 0, 0);
        detailView.setFontFeatureSettings("tnum");
        copy.addView(detailView);
        banner.addView(copy, new LinearLayout.LayoutParams(0, WRAP, 1f));

        screen.body.addView(banner, screen.size(MATCH, WRAP));
    }

    private void addSixMonthTrendCard(CashScreen screen, boolean isIncome) {
        LinearLayout card = screen.card();
        TextView title = screen.heading("Tren 6 Bulan Terakhir", 16);
        ViewCompat.setAccessibilityHeading(title, true);
        card.addView(title);
        card.addView(screen.text(
                isIncome ? "Pemasukan bulanan · ketuk batang untuk detail"
                        : "Pengeluaran bulanan · ketuk batang untuk detail",
                12, screen.muted, false));
        screen.space(card, 12);

        BigInteger[] values = isIncome ? snapshot.trendIncome : snapshot.trendExpense;
        boolean hasAnyData = false;
        for (BigInteger v : values) {
            if (v.signum() > 0) {
                hasAnyData = true;
                break;
            }
        }

        if (!hasAnyData) {
            card.addView(screen.text(
                    "Belum ada data transaksi dalam 6 bulan terakhir.",
                    13, screen.muted, false));
            screen.body.addView(card, screen.size(MATCH, WRAP));
            return;
        }

        List<BarEntry> entries = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        int activeColor = screen.forest;
        int mutedColor = getColor(R.color.cash_chart_muted);
        for (int i = 0; i < TREND_MONTHS; i++) {
            entries.add(new BarEntry(i, values[i].floatValue()));
            colors.add(i == TREND_MONTHS - 1 ? activeColor : mutedColor);
        }

        BarDataSet dataSet = new BarDataSet(entries, "");
        dataSet.setColors(colors);
        dataSet.setDrawValues(false);
        dataSet.setHighLightAlpha(36);

        BarData barData = new BarData(dataSet);
        barData.setBarWidth(0.52f);

        BarChart barChart = new BarChart(this);
        barChart.setData(barData);
        barChart.setRenderer(new RoundedBarChartRenderer(
                barChart, barChart.getAnimator(), barChart.getViewPortHandler(), screen.dp(8)));
        barChart.getDescription().setEnabled(false);
        barChart.getLegend().setEnabled(false);
        barChart.setDrawGridBackground(false);
        barChart.setDrawBarShadow(false);
        barChart.setScaleEnabled(false);
        barChart.setPinchZoom(false);
        barChart.setDoubleTapToZoomEnabled(false);
        barChart.setFitBars(true);
        barChart.setExtraTopOffset(24f);
        barChart.setExtraBottomOffset(6f);

        XAxis xAxis = barChart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setDrawGridLines(false);
        xAxis.setDrawAxisLine(false);
        xAxis.setGranularity(1f);
        xAxis.setLabelCount(TREND_MONTHS);
        xAxis.setTextColor(screen.muted);
        xAxis.setTextSize(11f);
        xAxis.setValueFormatter(new IndexAxisValueFormatter(snapshot.trendShortLabels));

        YAxis leftAxis = barChart.getAxisLeft();
        leftAxis.setAxisMinimum(0f);
        leftAxis.setDrawAxisLine(false);
        leftAxis.setGridColor(screen.outline);
        leftAxis.setGridLineWidth(1f);
        leftAxis.setLabelCount(4, false);
        leftAxis.setTextColor(screen.muted);
        leftAxis.setTextSize(11f);
        leftAxis.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                return formatCompactRupiah(value);
            }
        });
        barChart.getAxisRight().setEnabled(false);

        CashChartMarkerView marker = new CashChartMarkerView(this, snapshot.trendFullLabels, values);
        marker.setChartView(barChart);
        barChart.setMarker(marker);

        if (CashScreen.animationsEnabled(this)) {
            barChart.animateY(450);
        } else {
            barChart.invalidate();
        }

        card.addView(barChart, screen.size(MATCH, 212));
        screen.body.addView(card, screen.size(MATCH, WRAP));
    }

    private String formatCompactRupiah(float value) {
        if (value <= 0f) return "0";
        if (value >= 1_000_000_000f) {
            return String.format(MainActivity.INDONESIAN, "%.1fM", value / 1_000_000_000f);
        }
        if (value >= 1_000_000f) {
            float jt = value / 1_000_000f;
            return jt >= 10f
                    ? String.format(MainActivity.INDONESIAN, "%.0fjt", jt)
                    : String.format(MainActivity.INDONESIAN, "%.1fjt", jt);
        }
        if (value >= 1_000f) {
            return String.format(MainActivity.INDONESIAN, "%.0frb", value / 1_000f);
        }
        return String.format(MainActivity.INDONESIAN, "%.0f", value);
    }

    private void addCategoryBreakdownCard(CashScreen screen, Map<String, BigInteger> groups,
                                          BigInteger total) {
        LinearLayout card = screen.card();
        TextView heading = screen.heading("Rincian per kategori", 16);
        ViewCompat.setAccessibilityHeading(heading, true);
        card.addView(heading);
        screen.space(card, 10);

        List<Map.Entry<String, BigInteger>> ordered = ordered(groups);
        double totalVal = total.signum() > 0 ? total.doubleValue() : 1d;
        for (Map.Entry<String, BigInteger> item : ordered) {
            ItemCashCategoryBinding row = ItemCashCategoryBinding.inflate(getLayoutInflater(), card, false);
            double ratio = Math.min(1d, Math.max(0d, item.getValue().doubleValue() / totalVal));
            row.categoryName.setText(item.getKey() + " · " + percent.format(ratio));
            row.categoryAmount.setText(Transaction.rupiah(item.getValue()));
            row.categoryProgress.setProgress((int) Math.round(row.categoryProgress.getMax() * ratio));
            card.addView(row.getRoot());
        }

        Map.Entry<String, BigInteger> top = ordered.get(0);
        TextView summary = screen.text(
                top.getKey() + " mendominasi " + percent.format(top.getValue().doubleValue() / total.doubleValue())
                        + " dari total " + Transaction.rupiah(total) + ".",
                12, screen.muted, false);
        summary.setFontFeatureSettings("tnum");
        summary.setPadding(0, screen.dp(6), 0, 0);
        card.addView(summary);

        screen.body.addView(card, screen.size(MATCH, WRAP));
    }

    private void buildBudgetTab(CashScreen screen) {
        addBudgetHeroCard(screen);
        screen.space(screen.body, 12);

        screen.body.addView(screen.row(
                "Ubah anggaran bulanan",
                snapshot.monthlyBudget > 0
                        ? "Batas aktif · " + Transaction.rupiah(snapshot.monthlyBudget)
                        : "Belum diatur untuk " + snapshot.monthTitle,
                R.drawable.ic_cash_edit,
                () -> startActivity(BudgetActivity.intent(this, snapshot.monthKey, false))),
                screen.size(MATCH, WRAP));

        screen.space(screen.body, 18);
        TextView catHeading = screen.heading("Anggaran per kategori", 16);
        ViewCompat.setAccessibilityHeading(catHeading, true);
        screen.body.addView(catHeading);
        screen.space(screen.body, 8);

        for (String category : Transaction.CATEGORIES) {
            BigInteger used = snapshot.expenseByCategory.get(category);
            if (used == null) used = BigInteger.ZERO;
            Long stored = snapshot.categoryBudgets.get(category);
            long limit = stored == null ? 0 : stored;
            String detail = Transaction.rupiah(used) + (limit == 0
                    ? " · belum ada batas"
                    : " dari " + Transaction.rupiah(limit) + " · "
                    + percent.format(used.doubleValue() / limit));
            screen.body.addView(screen.row(category, detail, R.drawable.ic_cash_categories, () -> {
                editingCategory = category;
                limitDraft = null;
                activeTab = PAGE_CATEGORY_EDIT;
                render();
            }), screen.size(MATCH, WRAP));
            screen.space(screen.body, 8);
        }
    }

    private void addBudgetHeroCard(CashScreen screen) {
        long budget = snapshot.monthlyBudget;
        BigInteger spent = snapshot.monthExpense;
        double ratio = budget > 0 ? spent.doubleValue() / budget : 0d;
        boolean exceeded = budget > 0 && ratio > 1d;

        int white = 0xFFFFFFFF;
        int pale = getColor(R.color.cash_budget_text);
        int indicator = exceeded ? screen.warningBg : screen.mintAccent;
        int accent = exceeded ? screen.warningBg : white;

        LinearLayout card = screen.column();
        card.setPadding(screen.dp(20), screen.dp(18), screen.dp(20), screen.dp(18));
        card.setBackgroundResource(R.drawable.cash_hero_gradient);
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v ->
                startActivity(BudgetActivity.intent(this, snapshot.monthKey, false)));

        card.addView(screen.text("Pengeluaran · " + snapshot.monthTitle, 13, pale, true));
        screen.space(card, 4);
        TextView spentMoney = screen.money(Transaction.rupiah(spent), 28, white);
        spentMoney.setLetterSpacing(-0.02f);
        card.addView(spentMoney);
        screen.space(card, 12);

        LinearProgressIndicator bar = new LinearProgressIndicator(this);
        bar.setMax(1000);
        bar.setTrackThickness(screen.dp(7));
        bar.setTrackCornerRadius(screen.dp(4));
        bar.setTrackColor(getColor(R.color.cash_budget_track));
        bar.setIndicatorColor(indicator);
        bar.setProgress((int) Math.round(Math.min(ratio, 1d) * 1000));
        card.addView(bar, screen.size(MATCH, WRAP));
        screen.space(card, 6);

        String usage = budget == 0 ? "Ketuk untuk mengatur anggaran bulanan"
                : (exceeded ? "Melebihi anggaran · " : "Terpakai · ") + percent.format(ratio);
        TextView usageView = screen.text(usage, 12, accent, true);
        usageView.setFontFeatureSettings("tnum");
        card.addView(usageView);
        screen.space(card, 12);

        LinearLayout figures = screen.horizontal();
        BigInteger remainder = BigInteger.valueOf(budget).subtract(spent);
        addHeroFigure(screen, figures, "Anggaran", budget == 0 ? "—" : Transaction.rupiah(budget), false);
        addHeroFigure(screen, figures, exceeded ? "Kelebihan" : "Sisa anggaran",
                budget == 0 ? "—" : Transaction.rupiah(remainder.abs()), true);
        card.addView(figures, screen.size(MATCH, WRAP));

        screen.body.addView(card, screen.size(MATCH, WRAP));
    }

    private void addHeroFigure(CashScreen screen, LinearLayout figures,
                               String label, String value, boolean end) {
        LinearLayout figure = screen.column();
        if (end) figure.setGravity(Gravity.END);
        figure.addView(screen.text(label, 12, getColor(R.color.cash_budget_text), false));
        figure.addView(screen.money(value, 15, 0xFFFFFFFF));
        figures.addView(figure, new LinearLayout.LayoutParams(0, WRAP, 1f));
    }

    private CashScreen buildLimitEditor(String category) {
        CashScreen screen = new CashScreen(this, "Batas kategori", this::handleBack, true);
        Long stored = snapshot.categoryBudgets.get(category);
        long current = stored == null ? 0 : stored;

        screen.space(screen.body, 12);
        screen.body.addView(screen.heading(category, 24));
        screen.space(screen.body, 4);
        screen.body.addView(screen.text("Periode " + snapshot.monthTitle, 13, screen.muted, false));
        screen.space(screen.body, 24);

        activeLimit = screen.currency("Batas kategori", "Masukkan batas positif dalam rupiah");
        if (limitDraft == null) activeLimit.amount(current);
        else activeLimit.input.setText(limitDraft);
        screen.body.addView(activeLimit.group, screen.size(MATCH, WRAP));
        screen.space(screen.body, 20);
        screen.body.addView(screen.text(
                "Batas kategori membantu memantau pengeluaran khusus pada bulan terpilih.",
                14, screen.muted, false));

        LinearLayout actions = screen.column();
        actions.addView(screen.button("Simpan batas", true, () -> {
            if (savingLimit) return;
            try {
                long value = Long.parseLong(CashScreen.digits(activeLimit.value()));
                if (value <= 0) {
                    activeLimit.error("Masukkan batas lebih dari Rp0");
                    return;
                }
                savingLimit = true;
                final String activeUser = userId;
                final String targetMonth = snapshot.monthKey;
                AppExecutors.diskIO(() -> {
                    db.setCategoryBudget(activeUser, targetMonth, category, value);
                    AppExecutors.mainThread(() -> {
                        savingLimit = false;
                        if (isFinishing() || isDestroyed()) return;
                        Toast.makeText(this, "Batas tersimpan", Toast.LENGTH_SHORT).show();
                        limitDraft = null;
                        activeTab = TAB_BUDGET;
                        loadData();
                    });
                });
            } catch (NumberFormatException e) {
                activeLimit.error("Masukkan batas positif yang valid");
            }
        }), screen.size(MATCH, WRAP));
        screen.space(actions, 8);
        actions.addView(screen.button("Batalkan", false, this::handleBack), screen.size(MATCH, WRAP));
        screen.footer(actions);
        return screen;
    }

    private List<Map.Entry<String, BigInteger>> ordered(Map<String, BigInteger> groups) {
        List<Map.Entry<String, BigInteger>> items = new ArrayList<>(groups.entrySet());
        items.sort(Map.Entry.<String, BigInteger>comparingByValue().reversed()
                .thenComparing(Map.Entry.comparingByKey()));
        return items;
    }

    private void showExportFormatDialog(CashScreen screen) {
        String monthTitle = snapshot.monthTitle.isEmpty() ? snapshot.monthKey : snapshot.monthTitle;
        String[] formats = {
                getString(R.string.cash_export_csv),
                getString(R.string.cash_export_pdf)
        };
        String[] details = {
                "Cocok dibuka di Excel / Google Sheets",
                "Rekap visual siap cetak & dibagikan"
        };
        int[] icons = {
                R.drawable.ic_cash_export,
                R.drawable.ic_cash_receipt
        };
        screen.showChoiceSheet(
                getString(R.string.cash_export_report),
                getString(R.string.cash_export_choose, monthTitle),
                formats,
                details,
                icons,
                which -> {
                    String safeKey = snapshot.monthKey.isEmpty() ? MainActivity.currentMonthKey() : snapshot.monthKey;
                    if (which == 0) {
                        exportCsvLauncher.launch("CashLens_" + safeKey + ".csv");
                    } else {
                        exportPdfLauncher.launch("CashLens_" + safeKey + ".pdf");
                    }
                });
    }

    private void exportReport(Uri uri, boolean asPdf) {
        if (uri == null || userId == null) return;
        final String activeUser = userId;
        final String targetMonthKey = snapshot.monthKey.isEmpty()
                ? MainActivity.currentMonthKey() : snapshot.monthKey;
        final String targetMonthTitle = snapshot.monthTitle.isEmpty()
                ? targetMonthKey : snapshot.monthTitle;
        final String accountInfo = SessionManager.isSignedIn()
                ? SessionManager.getDisplayName(this)
                : getString(R.string.cash_account_guest);
        final String formatName = asPdf ? "PDF" : "CSV";

        AppExecutors.diskIO(() -> {
            boolean success;
            try {
                List<Transaction> all = db.getAll(activeUser);
                Map<Long, String> walletNames = db.getWalletNamesMap(activeUser);
                long budget = db.getMonthlyBudget(activeUser, targetMonthKey);

                List<Transaction> monthTransactions = new ArrayList<>();
                Map<String, BigInteger> expenseCategories = new HashMap<>();
                BigInteger totalIncome = BigInteger.ZERO;
                BigInteger totalExpense = BigInteger.ZERO;

                for (Transaction t : all) {
                    if (t.date == null || !t.date.startsWith(targetMonthKey + "-")) continue;
                    monthTransactions.add(t);
                    if (t.isTransfer || t.amount <= 0) continue;
                    BigInteger amount = BigInteger.valueOf(t.amount);
                    if (t.income) {
                        totalIncome = totalIncome.add(amount);
                    } else {
                        totalExpense = totalExpense.add(amount);
                        expenseCategories.merge(Transaction.displayCategory(t.category), amount, BigInteger::add);
                    }
                }

                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out == null) throw new IOException("Cannot open export destination.");
                    if (asPdf) {
                        ReportExporter.writePdf(out, targetMonthTitle, accountInfo, budget,
                                totalIncome, totalExpense, expenseCategories, monthTransactions, walletNames);
                    } else {
                        ReportExporter.writeCsv(out, monthTransactions, walletNames);
                    }
                    success = true;
                }
            } catch (IOException | RuntimeException ignored) {
                success = false;
            }

            final boolean exported = success;
            AppExecutors.mainThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                String msg = exported
                        ? getString(R.string.cash_export_success, formatName)
                        : getString(R.string.cash_export_failed);
                if (exportStatusBanner != null) {
                    exportStatusBanner.setText(msg);
                    exportStatusBanner.setTextColor(exported ? getColor(R.color.cash_green) : CashScreen.ERROR);
                    exportStatusBanner.setPadding(0, 0, 0, Math.round(8 * getResources().getDisplayMetrics().density));
                    exportStatusBanner.setVisibility(View.VISIBLE);
                }
                if (currentRoot != null) {
                    Snackbar.make(currentRoot, msg, Snackbar.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private void navigateTab(int id) {
        if (id == R.id.navInsight) return;
        if (id == R.id.navMap) {
            CashScreen.switchTab(this, new Intent(this, SpendingMapActivity.class));
            finish();
            return;
        }
        if (id == R.id.navHome || id == R.id.navHistory) {
            Intent intent = new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(MainActivity.EXTRA_INSIGHT_DESTINATION, id);
            CashScreen.switchTab(this, intent);
            finish();
        }
    }

    @Override
    public void finish() {
        super.finish();
        CashScreen.disableCloseTransition(this);
    }
}
