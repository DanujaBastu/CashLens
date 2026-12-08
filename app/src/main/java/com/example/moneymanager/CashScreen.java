package com.example.moneymanager;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.view.ViewCompat;
import androidx.core.widget.ImageViewCompat;

import com.example.moneymanager.databinding.ViewCashBottomNavBinding;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;

import java.math.BigInteger;
import java.text.NumberFormat;
import java.util.List;

final class CashScreen {
    interface OnTabSelected {
        void onSelect(int tabId);
    }

    interface OnWalletSelected {
        void onSelect(Wallet wallet);
    }

    interface OnChoiceSelected {
        void onSelect(int index);
    }

    interface OnMonthYearSelected {
        void onSelect(int year, int monthZeroBased);
    }

    interface OnYearSelected {
        void onSelect(int year);
    }

    interface OnCategorySelected {
        void onSelect(String category);
    }

    interface OnWalletFilterSelected {
        void onSelect(long walletId);
    }

    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    static final int FIELD_OUTLINE = 0xFF8DA096;
    static final int ERROR = 0xFFB91C1C;

    final AppCompatActivity context;
    final LinearLayout root;
    final LinearLayout header;
    final TextView headerTitle;
    final LinearLayout body;
    final ScrollView scroll;
    final int green;
    final int greenDark;
    final int forest;
    final int vibrant;
    final int mintAccent;
    final int ink;
    final int muted;
    final int surface;
    final int surfaceSoft;
    final int outline;
    final int mint;
    final int pillTrack;
    final int pillNeutral;
    final int warningBg;
    final int warningText;
    final int dangerBg;
    final int dangerText;
    final int incomeText;
    private final boolean phaseFlow;

    CashScreen(AppCompatActivity context, String title, Runnable back) {
        this(context, title, back, false);
    }

    CashScreen(AppCompatActivity context, String title, Runnable back, boolean phaseFlow) {
        this.context = context;
        this.phaseFlow = phaseFlow;
        green = context.getColor(R.color.emerald_midnight);
        greenDark = context.getColor(R.color.emerald_deepest);
        forest = context.getColor(R.color.emerald_forest);
        vibrant = context.getColor(R.color.emerald_vibrant);
        mintAccent = context.getColor(R.color.emerald_mint);
        ink = context.getColor(R.color.cash_text);
        muted = context.getColor(R.color.cash_secondary);
        surface = context.getColor(R.color.cash_surface);
        surfaceSoft = context.getColor(R.color.emerald_surface_soft);
        outline = context.getColor(R.color.cash_outline);
        mint = context.getColor(R.color.emerald_ice);
        pillTrack = context.getColor(R.color.emerald_pill_track);
        pillNeutral = context.getColor(R.color.emerald_pill_neutral);
        warningBg = context.getColor(R.color.cash_warning_bg);
        warningText = context.getColor(R.color.cash_warning_text);
        dangerBg = context.getColor(R.color.cash_danger_bg);
        dangerText = context.getColor(R.color.cash_danger_text);
        incomeText = context.getColor(R.color.cash_income_text);

        root = column();
        root.setBackgroundColor(context.getColor(R.color.cash_background));
        root.setClipChildren(true);
        root.setClipToPadding(true);
        root.setFocusableInTouchMode(true);

        header = horizontal();
        if (title != null) {
            header.setMinimumHeight(dp(60));
            header.setPadding(dp(8), dp(4), dp(12), dp(4));
            header.setBackground(headerBackground());
            header.setTranslationZ(dp(4));
            if (back != null) {
                ImageButton arrow = new ImageButton(context);
                arrow.setImageResource(phaseFlow ? R.drawable.cash_flow_back : R.drawable.ic_back);
                arrow.setImageTintList(ColorStateList.valueOf(green));
                arrow.setBackground(clickable(context.getColor(R.color.cash_background), 24, 0));
                arrow.setContentDescription(context.getString(R.string.cash_flow_back));
                arrow.setOnClickListener(view -> back.run());
                header.addView(arrow, size(48, 48));
            }
            TextView heading = heading(title, 20);
            ViewCompat.setAccessibilityHeading(heading, true);
            heading.setPadding(dp(back != null ? 6 : 8), 0, 0, 0);
            header.addView(heading, new LinearLayout.LayoutParams(0, WRAP, 1f));
            headerTitle = heading;
            root.addView(header, size(MATCH, WRAP));
        } else {
            headerTitle = null;
        }

        scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setClipChildren(true);
        scroll.setClipToPadding(true);
        scroll.setClipToOutline(true);
        scroll.setVerticalScrollBarEnabled(false);
        body = column();
        body.setClipChildren(true);
        body.setClipToPadding(true);
        body.setPadding(dp(16), dp(16), dp(16), dp(24));
        scroll.addView(body, new ScrollView.LayoutParams(MATCH, WRAP));
        root.addView(scroll, new LinearLayout.LayoutParams(MATCH, 0, 1f));
    }

    static Typeface fontRegular(Context context) {
        return loadFont(context, R.font.cash_jakarta, Typeface.SANS_SERIF);
    }

    static Typeface fontMedium(Context context) {
        return loadFont(context, R.font.cash_jakarta_medium, Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    static Typeface fontSemiBold(Context context) {
        return loadFont(context, R.font.cash_jakarta_semibold, Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    static Typeface fontBold(Context context) {
        return loadFont(context, R.font.cash_jakarta_bold, Typeface.create("sans-serif", Typeface.BOLD));
    }

    private static Typeface loadFont(Context context, int resId, Typeface fallback) {
        try {
            Typeface loaded = ResourcesCompat.getFont(context, resId);
            if (loaded != null) return loaded;
        } catch (Exception ignored) {
            // Fallback cleanly when Google Play Services font provider is unavailable offline.
        }
        return fallback;
    }

    Typeface fontRegular() { return fontRegular(context); }
    Typeface fontMedium() { return fontMedium(context); }
    Typeface fontSemiBold() { return fontSemiBold(context); }
    Typeface fontBold() { return fontBold(context); }

    static int walletIcon(Wallet wallet) {
        if (wallet == null) return R.drawable.ic_cash_wallet;
        return walletIconByKey(wallet.iconKey != null && !wallet.iconKey.isEmpty()
                ? wallet.iconKey : Wallet.defaultIconForType(wallet.type));
    }

    static int walletIcon(String type) {
        return walletIconByKey(Wallet.defaultIconForType(type));
    }

    static int walletIconByKey(String iconKey) {
        if (iconKey == null) return R.drawable.ic_cash_wallet;
        switch (iconKey) {
            case Wallet.ICON_CASH: return R.drawable.ic_cash_money;
            case Wallet.ICON_BANK: return R.drawable.ic_cash_bank;
            case Wallet.ICON_EWALLET: return R.drawable.ic_cash_ewallet;
            case Wallet.ICON_SAVING: return R.drawable.ic_cash_saving;
            case Wallet.ICON_WEDDING: return R.drawable.ic_cash_wedding;
            case Wallet.ICON_FOOD: return R.drawable.ic_cash_food;
            case Wallet.ICON_TRANSPORT: return R.drawable.ic_cash_transport;
            case Wallet.ICON_EDUCATION: return R.drawable.ic_cash_education;
            case Wallet.ICON_HEALTH: return R.drawable.ic_cash_health;
            case Wallet.ICON_TRAVEL: return R.drawable.ic_cash_travel;
            default: return R.drawable.ic_cash_wallet;
        }
    }

    void setTitle(String title) {
        if (headerTitle != null && title != null) {
            headerTitle.setText(title);
        }
    }

    static int categoryIcon(String category) {
        if (category == null || category.isEmpty()) return R.drawable.ic_cash_receipt;
        switch (Transaction.displayCategory(category)) {
            case "Makanan dan minuman": return R.drawable.ic_cash_food;
            case "Transportasi": return R.drawable.ic_cash_transport;
            case "Belanja": return R.drawable.ic_cash_shopping;
            case "Pendidikan": return R.drawable.ic_cash_education;
            case "Kesehatan": return R.drawable.ic_cash_health;
            case "Gaji": return R.drawable.ic_cash_money;
            case "Bonus & THR": return R.drawable.ic_cash_saving;
            case "Freelance & Usaha": return R.drawable.ic_cash_wallet;
            case "Uang Saku": return R.drawable.ic_cash_ewallet;
            case "Investasi & Dividen": return R.drawable.ic_cash_bank;
            case "Hadiah & Cashback": return R.drawable.ic_cash_transfer;
            default: return R.drawable.ic_cash_receipt;
        }
    }

    private LayerDrawable headerBackground() {
        GradientDrawable line = new GradientDrawable();
        line.setColor(outline);
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(context.getColor(R.color.cash_background));
        LayerDrawable layer = new LayerDrawable(new android.graphics.drawable.Drawable[]{line, fill});
        layer.setLayerInset(1, 0, 0, 0, dp(1));
        return layer;
    }

    MaterialButton addHeaderAction(String label, Runnable action) {
        MaterialButton btn = button(label, false, action);
        btn.setTextSize(13);
        btn.setMinWidth(dp(48));
        btn.setMinHeight(dp(48));
        btn.setPadding(dp(12), 0, dp(12), 0);
        btn.setCornerRadius(dp(12));
        header.addView(btn, size(WRAP, 48));
        return btn;
    }

    int dp(float value) {
        return dp(context, value);
    }

    static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    LinearLayout.LayoutParams size(int width, int height) {
        return new LinearLayout.LayoutParams(width < 0 ? width : dp(width), height < 0 ? height : dp(height));
    }

    LinearLayout column() {
        LinearLayout view = new LinearLayout(context);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    LinearLayout horizontal() {
        LinearLayout view = new LinearLayout(context);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    LinearLayout card() {
        LinearLayout view = column();
        view.setPadding(dp(16), dp(16), dp(16), dp(16));
        view.setBackground(shape(surface, 20, outline));
        return view;
    }

    TextView text(String value, float size, int color, boolean medium) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(medium ? fontSemiBold() : fontRegular());
        return view;
    }

    TextView heading(String value, float size) {
        TextView view = text(value, size, ink, true);
        view.setTypeface(fontBold());
        return view;
    }

    TextView money(String value, float size, int color) {
        TextView view = text(value, size, color, true);
        view.setTypeface(fontBold());
        view.setFontFeatureSettings("tnum");
        return view;
    }

    void space(LinearLayout target, int height) {
        target.addView(new View(context), size(MATCH, height));
    }

    GradientDrawable shape(int fill, int radius, int stroke) {
        return shape(context, fill, radius, stroke, 1);
    }

    static GradientDrawable shape(Context context, int fill, int radius, int stroke, int strokeDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(context, radius));
        if (stroke != 0) drawable.setStroke(dp(context, strokeDp), stroke);
        return drawable;
    }

    RippleDrawable clickable(int fill, int radius, int stroke) {
        return new RippleDrawable(ColorStateList.valueOf(0x200E3B2E), shape(fill, radius, stroke), null);
    }

    MaterialButton button(String label, boolean filled, Runnable action) {
        MaterialButton view = new MaterialButton(context);
        view.setText(label);
        view.setAllCaps(false);
        view.setTypeface(fontSemiBold());
        view.setCornerRadius(dp(14));
        view.setMinHeight(dp(48));
        view.setInsetTop(0);
        view.setInsetBottom(0);
        view.setElevation(0f);
        view.setStateListAnimator(null);
        view.setBackgroundTintList(ColorStateList.valueOf(filled ? green : Color.TRANSPARENT));
        view.setTextColor(filled ? Color.WHITE : green);
        view.setOnClickListener(v -> action.run());
        return view;
    }

    MaterialButton softPillButton(String label, int bgColor, int textColor, Runnable action) {
        MaterialButton view = button(label, false, action);
        view.setBackgroundTintList(ColorStateList.valueOf(bgColor));
        view.setTextColor(textColor);
        return view;
    }

    void footer(View action) {
        footer(action, 22);
    }

    void footer(View action, int bottomMargin) {
        LinearLayout.LayoutParams params = size(MATCH, WRAP);
        params.setMargins(dp(16), dp(8), dp(16), dp(bottomMargin));
        root.addView(action, params);
    }

    void inlineFooter(View action, int topMarginDp, int bottomMarginDp) {
        LinearLayout.LayoutParams params = size(MATCH, WRAP);
        params.topMargin = dp(topMarginDp);
        params.bottomMargin = dp(bottomMarginDp);
        body.addView(action, params);
    }

    static BottomSheetDialog createBottomSheet(Context context, View content) {
        BottomSheetDialog dialog = new BottomSheetDialog(context, R.style.ThemeOverlay_CashLens_BottomSheetDialog);

        LinearLayout shell = new LinearLayout(context);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundResource(R.drawable.cash_bottom_sheet_bg);
        shell.setPadding(dp(context, 20), dp(context, 12), dp(context, 20), dp(context, 24));

        View handle = new View(context);
        GradientDrawable handleBg = new GradientDrawable();
        handleBg.setColor(context.getColor(R.color.emerald_handle));
        handleBg.setCornerRadius(dp(context, 99));
        handle.setBackground(handleBg);
        handle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(
                dp(context, 36), dp(context, 4));
        handleParams.gravity = Gravity.CENTER_HORIZONTAL;
        handleParams.bottomMargin = dp(context, 16);
        shell.addView(handle, handleParams);

        shell.addView(content, new LinearLayout.LayoutParams(MATCH, WRAP));
        dialog.setContentView(shell);
        dialog.setOnShowListener(d -> {
            FrameLayout bottomSheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                bottomSheet.setBackgroundColor(Color.TRANSPARENT);
                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);
                behavior.setSkipCollapsed(true);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
            }
        });
        return dialog;
    }

    void showWalletPickerSheet(String title, List<Wallet> wallets, long selectedId, OnWalletSelected onSelect) {
        LinearLayout content = column();
        TextView heading = heading(title, 19);
        ViewCompat.setAccessibilityHeading(heading, true);
        content.addView(heading, size(MATCH, WRAP));
        space(content, 14);

        final BottomSheetDialog[] holder = new BottomSheetDialog[1];
        for (int i = 0; i < wallets.size(); i++) {
            Wallet wallet = wallets.get(i);
            boolean selected = wallet.id == selectedId;

            LinearLayout item = horizontal();
            item.setMinimumHeight(dp(64));
            item.setPadding(dp(14), dp(12), dp(14), dp(12));
            item.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(0x200E3B2E),
                    shape(context, selected ? 0xFFF0FAF5 : surface, 16, selected ? green : outline, selected ? 2 : 1),
                    null));
            item.setFocusable(true);
            item.setClickable(true);
            item.setOnClickListener(v -> {
                if (holder[0] != null) holder[0].dismiss();
                onSelect.onSelect(wallet);
            });

            ImageView badge = icon(walletIcon(wallet));
            badge.setBackgroundResource(R.drawable.cash_circle_mint);
            badge.setPadding(dp(9), dp(9), dp(9), dp(9));
            item.addView(badge, size(40, 40));

            LinearLayout labels = column();
            labels.setPadding(dp(12), 0, dp(8), 0);
            labels.addView(text(wallet.name, 15, ink, true));
            String subtitle = "Saldo · " + Transaction.rupiah(wallet.balance);
            if (wallet.hasLinkedCategory()) {
                subtitle += " · Auto " + wallet.shortLinkedCategory();
            }
            TextView balance = text(subtitle, 13, muted, false);
            balance.setFontFeatureSettings("tnum");
            labels.addView(balance);
            item.addView(labels, new LinearLayout.LayoutParams(0, WRAP, 1f));

            if (selected) {
                ImageView check = icon(R.drawable.ic_cash_check);
                check.setColorFilter(green);
                item.addView(check, size(22, 22));
            }

            LinearLayout.LayoutParams lp = size(MATCH, WRAP);
            if (i > 0) lp.topMargin = dp(10);
            content.addView(item, lp);
        }

        space(content, 16);
        MaterialButton cancel = softPillButton(context.getString(R.string.cash_cancel), pillNeutral, ink, () -> {
            if (holder[0] != null) holder[0].dismiss();
        });
        content.addView(cancel, size(MATCH, WRAP));

        holder[0] = createBottomSheet(context, content);
        holder[0].show();
    }

    void showCategoryFilterSheet(String selectedCategory, OnCategorySelected onSelect) {
        showCategoryFilterSheet(Transaction.allCategories(), selectedCategory, onSelect);
    }

    void showCategoryFilterSheet(String[] categories, String selectedCategory, OnCategorySelected onSelect) {
        String current = selectedCategory == null ? "" : selectedCategory;
        ScrollView scroller = new ScrollView(context);
        scroller.setVerticalScrollBarEnabled(false);

        LinearLayout content = column();
        TextView heading = heading("Pilih Kategori", 19);
        ViewCompat.setAccessibilityHeading(heading, true);
        content.addView(heading, size(MATCH, WRAP));
        space(content, 14);

        final BottomSheetDialog[] holder = new BottomSheetDialog[1];

        String[] source = categories == null ? Transaction.allCategories() : categories;
        String[] options = new String[source.length + 1];
        options[0] = "";
        System.arraycopy(source, 0, options, 1, source.length);

        for (int i = 0; i < options.length; i++) {
            final String value = options[i];
            final String label = value.isEmpty()
                    ? context.getString(R.string.cash_filter_all_categories)
                    : value;
            boolean selected = value.equals(current);

            LinearLayout item = horizontal();
            item.setMinimumHeight(dp(56));
            item.setPadding(dp(14), dp(10), dp(14), dp(10));
            item.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(0x200E3B2E),
                    shape(context, selected ? 0xFFF0FAF5 : surface, 16, selected ? green : outline, selected ? 2 : 1),
                    null));
            item.setFocusable(true);
            item.setClickable(true);
            item.setSelected(selected);
            item.setContentDescription(selected ? label + ", terpilih" : label);
            item.setOnClickListener(v -> {
                if (holder[0] != null) holder[0].dismiss();
                onSelect.onSelect(value);
            });

            ImageView badge = icon(categoryIcon(value));
            badge.setBackgroundResource(R.drawable.cash_circle_mint);
            badge.setPadding(dp(8), dp(8), dp(8), dp(8));
            item.addView(badge, size(36, 36));

            TextView nameView = text(label, 14, selected ? green : ink, true);
            nameView.setTypeface(selected ? fontSemiBold() : fontMedium());
            nameView.setPadding(dp(12), 0, dp(8), 0);
            item.addView(nameView, new LinearLayout.LayoutParams(0, WRAP, 1f));

            if (selected) {
                ImageView check = icon(R.drawable.ic_cash_check);
                check.setColorFilter(green);
                item.addView(check, size(22, 22));
            }

            LinearLayout.LayoutParams lp = size(MATCH, WRAP);
            if (i > 0) lp.topMargin = dp(8);
            content.addView(item, lp);
        }

        space(content, 16);
        MaterialButton cancel = softPillButton(context.getString(R.string.cash_cancel), pillNeutral, ink, () -> {
            if (holder[0] != null) holder[0].dismiss();
        });
        content.addView(cancel, size(MATCH, WRAP));

        scroller.addView(content, new ScrollView.LayoutParams(MATCH, WRAP));
        holder[0] = createBottomSheet(context, scroller);
        holder[0].show();
    }

    void showWalletFilterSheet(List<Wallet> wallets, long selectedWalletId, OnWalletFilterSelected onSelect) {
        ScrollView scroller = new ScrollView(context);
        scroller.setVerticalScrollBarEnabled(false);

        LinearLayout content = column();
        TextView heading = heading("Pilih Kantong", 19);
        ViewCompat.setAccessibilityHeading(heading, true);
        content.addView(heading, size(MATCH, WRAP));
        space(content, 14);

        final BottomSheetDialog[] holder = new BottomSheetDialog[1];

        boolean allSelected = selectedWalletId <= 0;
        LinearLayout allItem = horizontal();
        allItem.setMinimumHeight(dp(60));
        allItem.setPadding(dp(14), dp(10), dp(14), dp(10));
        allItem.setBackground(new RippleDrawable(
                ColorStateList.valueOf(0x200E3B2E),
                shape(context, allSelected ? 0xFFF0FAF5 : surface, 16, allSelected ? green : outline, allSelected ? 2 : 1),
                null));
        allItem.setFocusable(true);
        allItem.setClickable(true);
        allItem.setSelected(allSelected);
        allItem.setContentDescription(allSelected ? "Semua Kantong, terpilih" : "Semua Kantong");
        allItem.setOnClickListener(v -> {
            if (holder[0] != null) holder[0].dismiss();
            onSelect.onSelect(-1L);
        });

        ImageView allBadge = icon(R.drawable.ic_cash_wallet);
        allBadge.setBackgroundResource(R.drawable.cash_circle_mint);
        allBadge.setPadding(dp(9), dp(9), dp(9), dp(9));
        allItem.addView(allBadge, size(40, 40));

        LinearLayout allLabels = column();
        allLabels.setPadding(dp(12), 0, dp(8), 0);
        TextView allName = text("Semua Kantong", 15, allSelected ? green : ink, true);
        allName.setTypeface(allSelected ? fontSemiBold() : fontMedium());
        allLabels.addView(allName);
        allLabels.addView(text("Tampilkan transaksi dari semua kantong", 12, muted, false));
        allItem.addView(allLabels, new LinearLayout.LayoutParams(0, WRAP, 1f));

        if (allSelected) {
            ImageView check = icon(R.drawable.ic_cash_check);
            check.setColorFilter(green);
            allItem.addView(check, size(22, 22));
        }
        content.addView(allItem, size(MATCH, WRAP));

        for (int i = 0; i < wallets.size(); i++) {
            Wallet wallet = wallets.get(i);
            boolean selected = wallet.id == selectedWalletId;

            LinearLayout item = horizontal();
            item.setMinimumHeight(dp(60));
            item.setPadding(dp(14), dp(10), dp(14), dp(10));
            item.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(0x200E3B2E),
                    shape(context, selected ? 0xFFF0FAF5 : surface, 16, selected ? green : outline, selected ? 2 : 1),
                    null));
            item.setFocusable(true);
            item.setClickable(true);
            item.setSelected(selected);
            item.setContentDescription(selected ? wallet.name + ", terpilih" : wallet.name);
            item.setOnClickListener(v -> {
                if (holder[0] != null) holder[0].dismiss();
                onSelect.onSelect(wallet.id);
            });

            ImageView badge = icon(walletIcon(wallet));
            badge.setBackgroundResource(R.drawable.cash_circle_mint);
            badge.setPadding(dp(9), dp(9), dp(9), dp(9));
            item.addView(badge, size(40, 40));

            LinearLayout labels = column();
            labels.setPadding(dp(12), 0, dp(8), 0);
            TextView walletNameView = text(wallet.name, 15, selected ? green : ink, true);
            walletNameView.setTypeface(selected ? fontSemiBold() : fontMedium());
            labels.addView(walletNameView);
            String subtitle = "Saldo · " + Transaction.rupiah(wallet.balance);
            if (wallet.hasLinkedCategory()) {
                subtitle += " · Auto " + wallet.shortLinkedCategory();
            }
            TextView balance = text(subtitle, 12, muted, false);
            balance.setFontFeatureSettings("tnum");
            labels.addView(balance);
            item.addView(labels, new LinearLayout.LayoutParams(0, WRAP, 1f));

            if (selected) {
                ImageView check = icon(R.drawable.ic_cash_check);
                check.setColorFilter(green);
                item.addView(check, size(22, 22));
            }

            LinearLayout.LayoutParams lp = size(MATCH, WRAP);
            lp.topMargin = dp(8);
            content.addView(item, lp);
        }

        space(content, 16);
        MaterialButton cancel = softPillButton(context.getString(R.string.cash_cancel), pillNeutral, ink, () -> {
            if (holder[0] != null) holder[0].dismiss();
        });
        content.addView(cancel, size(MATCH, WRAP));

        scroller.addView(content, new ScrollView.LayoutParams(MATCH, WRAP));
        holder[0] = createBottomSheet(context, scroller);
        holder[0].show();
    }

    void showConfirmSheet(String title, String message, String confirmLabel, boolean destructive, Runnable onConfirm) {
        LinearLayout content = column();
        TextView heading = heading(title, 19);
        ViewCompat.setAccessibilityHeading(heading, true);
        content.addView(heading, size(MATCH, WRAP));
        if (message != null && !message.isEmpty()) {
            space(content, 8);
            content.addView(text(message, 14, muted, false), size(MATCH, WRAP));
        }
        space(content, 20);

        final BottomSheetDialog[] holder = new BottomSheetDialog[1];
        LinearLayout actions = horizontal();
        MaterialButton cancel = softPillButton(context.getString(R.string.cash_cancel), pillNeutral, ink, () -> {
            if (holder[0] != null) holder[0].dismiss();
        });
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(0, WRAP, 1f);
        cancelLp.setMarginEnd(dp(10));
        actions.addView(cancel, cancelLp);

        MaterialButton confirm = destructive
                ? softPillButton(confirmLabel, dangerBg, dangerText, () -> {
                    if (holder[0] != null) holder[0].dismiss();
                    onConfirm.run();
                })
                : button(confirmLabel, true, () -> {
                    if (holder[0] != null) holder[0].dismiss();
                    onConfirm.run();
                });
        actions.addView(confirm, new LinearLayout.LayoutParams(0, WRAP, 1f));
        content.addView(actions, size(MATCH, WRAP));

        holder[0] = createBottomSheet(context, content);
        holder[0].show();
    }

    void showChoiceSheet(String title, String subtitle, String[] labels, String[] details, int[] icons,
                         OnChoiceSelected onSelect) {
        LinearLayout content = column();
        TextView heading = heading(title, 19);
        ViewCompat.setAccessibilityHeading(heading, true);
        content.addView(heading, size(MATCH, WRAP));
        if (subtitle != null && !subtitle.isEmpty()) {
            space(content, 4);
            content.addView(text(subtitle, 13, muted, false), size(MATCH, WRAP));
        }
        space(content, 14);

        final BottomSheetDialog[] holder = new BottomSheetDialog[1];
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            LinearLayout item = row(labels[i],
                    details != null && i < details.length ? details[i] : "",
                    icons != null && i < icons.length ? icons[i] : R.drawable.ic_cash_export,
                    () -> {
                        if (holder[0] != null) holder[0].dismiss();
                        onSelect.onSelect(index);
                    });
            LinearLayout.LayoutParams lp = size(MATCH, WRAP);
            if (i > 0) lp.topMargin = dp(10);
            content.addView(item, lp);
        }

        space(content, 16);
        MaterialButton cancel = softPillButton(context.getString(R.string.cash_cancel), pillNeutral, ink, () -> {
            if (holder[0] != null) holder[0].dismiss();
        });
        content.addView(cancel, size(MATCH, WRAP));

        holder[0] = createBottomSheet(context, content);
        holder[0].show();
    }

    void showMonthYearPickerSheet(int initialYear, int initialMonthZeroBased, OnMonthYearSelected onSelect) {
        final String[] months = {
                "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
                "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
        };
        final int[] draftYear = {initialYear};
        final int[] draftMonth = {Math.max(0, Math.min(11, initialMonthZeroBased))};
        final TextView[] monthCells = new TextView[12];
        final int bgCanvas = context.getColor(R.color.cash_background);

        LinearLayout content = column();
        TextView titleView = heading("Pilih Bulan & Tahun", 19);
        ViewCompat.setAccessibilityHeading(titleView, true);
        content.addView(titleView, size(MATCH, WRAP));
        space(content, 14);

        // Year stepper row
        LinearLayout yearRow = horizontal();
        yearRow.setPadding(dp(6), dp(4), dp(6), dp(4));
        yearRow.setBackground(shape(bgCanvas, 16, outline));

        TextView yearLabel = heading(String.valueOf(draftYear[0]), 18);
        yearLabel.setGravity(Gravity.CENTER);
        yearLabel.setFontFeatureSettings("tnum");
        yearLabel.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);

        TextView prevYear = text("‹", 24, green, true);
        prevYear.setGravity(Gravity.CENTER);
        prevYear.setBackground(clickable(Color.TRANSPARENT, 24, 0));
        prevYear.setContentDescription("Tahun sebelumnya");
        prevYear.setClickable(true);
        prevYear.setFocusable(true);
        prevYear.setOnClickListener(v -> {
            draftYear[0]--;
            yearLabel.setText(String.valueOf(draftYear[0]));
        });
        yearRow.addView(prevYear, size(48, 48));

        yearRow.addView(yearLabel, new LinearLayout.LayoutParams(0, WRAP, 1f));

        TextView nextYear = text("›", 24, green, true);
        nextYear.setGravity(Gravity.CENTER);
        nextYear.setBackground(clickable(Color.TRANSPARENT, 24, 0));
        nextYear.setContentDescription("Tahun berikutnya");
        nextYear.setClickable(true);
        nextYear.setFocusable(true);
        nextYear.setOnClickListener(v -> {
            draftYear[0]++;
            yearLabel.setText(String.valueOf(draftYear[0]));
        });
        yearRow.addView(nextYear, size(48, 48));
        content.addView(yearRow, size(MATCH, WRAP));

        space(content, 14);

        Runnable refreshMonths = () -> {
            for (int i = 0; i < 12; i++) {
                TextView cell = monthCells[i];
                if (cell == null) continue;
                boolean active = i == draftMonth[0];
                cell.setSelected(active);
                cell.setTextColor(active ? Color.WHITE : ink);
                cell.setTypeface(active ? fontBold() : fontMedium());
                cell.setBackground(active
                        ? shape(green, 12, 0)
                        : clickable(bgCanvas, 12, outline));
            }
        };

        // 3 columns x 4 rows month grid
        for (int r = 0; r < 4; r++) {
            LinearLayout gridRow = horizontal();
            if (r > 0) {
                LinearLayout.LayoutParams rowLp = size(MATCH, WRAP);
                rowLp.topMargin = dp(8);
                content.addView(gridRow, rowLp);
            } else {
                content.addView(gridRow, size(MATCH, WRAP));
            }
            for (int c = 0; c < 3; c++) {
                final int idx = r * 3 + c;
                TextView cell = text(months[idx], 14, ink, true);
                cell.setGravity(Gravity.CENTER);
                cell.setMinHeight(dp(48));
                cell.setClickable(true);
                cell.setFocusable(true);
                cell.setOnClickListener(v -> {
                    draftMonth[0] = idx;
                    refreshMonths.run();
                });
                LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(0, dp(48), 1f);
                if (c > 0) cellLp.setMarginStart(dp(8));
                gridRow.addView(cell, cellLp);
                monthCells[idx] = cell;
            }
        }
        refreshMonths.run();

        space(content, 18);

        final BottomSheetDialog[] holder = new BottomSheetDialog[1];
        LinearLayout actions = horizontal();

        MaterialButton thisMonthBtn = softPillButton("Bulan Ini", mint, green, () -> {
            java.util.Calendar now = java.util.Calendar.getInstance();
            if (holder[0] != null) holder[0].dismiss();
            onSelect.onSelect(now.get(java.util.Calendar.YEAR), now.get(java.util.Calendar.MONTH));
        });
        LinearLayout.LayoutParams thisLp = new LinearLayout.LayoutParams(0, WRAP, 1f);
        thisLp.setMarginEnd(dp(10));
        actions.addView(thisMonthBtn, thisLp);

        MaterialButton applyBtn = button("Terapkan", true, () -> {
            if (holder[0] != null) holder[0].dismiss();
            onSelect.onSelect(draftYear[0], draftMonth[0]);
        });
        actions.addView(applyBtn, new LinearLayout.LayoutParams(0, WRAP, 1.25f));
        content.addView(actions, size(MATCH, WRAP));

        holder[0] = createBottomSheet(context, content);
        holder[0].show();
    }

    void showYearPickerSheet(int initialYear, OnYearSelected onSelect) {
        final int[] pageStartYear = {initialYear - 4};
        final int[] draftYear = {initialYear};
        final TextView[] cells = new TextView[9];
        final int bgCanvas = context.getColor(R.color.cash_background);

        LinearLayout content = column();
        TextView titleView = heading("Pilih Tahun", 19);
        ViewCompat.setAccessibilityHeading(titleView, true);
        content.addView(titleView, size(MATCH, WRAP));
        space(content, 14);

        LinearLayout navRow = horizontal();
        navRow.setPadding(dp(6), dp(4), dp(6), dp(4));
        navRow.setBackground(shape(bgCanvas, 16, outline));

        TextView rangeLabel = heading("", 16);
        rangeLabel.setGravity(Gravity.CENTER);
        rangeLabel.setFontFeatureSettings("tnum");
        rangeLabel.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);

        Runnable refreshGrid = () -> {
            int start = pageStartYear[0];
            rangeLabel.setText(start + " – " + (start + 8));
            for (int i = 0; i < 9; i++) {
                int y = start + i;
                TextView cell = cells[i];
                if (cell == null) continue;
                boolean active = y == draftYear[0];
                cell.setText(String.valueOf(y));
                cell.setSelected(active);
                cell.setTextColor(active ? Color.WHITE : ink);
                cell.setTypeface(active ? fontBold() : fontMedium());
                cell.setBackground(active
                        ? shape(green, 12, 0)
                        : clickable(bgCanvas, 12, outline));
            }
        };

        TextView prevBtn = text("‹", 24, green, true);
        prevBtn.setGravity(Gravity.CENTER);
        prevBtn.setBackground(clickable(Color.TRANSPARENT, 24, 0));
        prevBtn.setContentDescription("Rentang tahun sebelumnya");
        prevBtn.setClickable(true);
        prevBtn.setFocusable(true);
        prevBtn.setOnClickListener(v -> {
            pageStartYear[0] -= 9;
            refreshGrid.run();
        });
        navRow.addView(prevBtn, size(48, 48));
        navRow.addView(rangeLabel, new LinearLayout.LayoutParams(0, WRAP, 1f));

        TextView nextBtn = text("›", 24, green, true);
        nextBtn.setGravity(Gravity.CENTER);
        nextBtn.setBackground(clickable(Color.TRANSPARENT, 24, 0));
        nextBtn.setContentDescription("Rentang tahun berikutnya");
        nextBtn.setClickable(true);
        nextBtn.setFocusable(true);
        nextBtn.setOnClickListener(v -> {
            pageStartYear[0] += 9;
            refreshGrid.run();
        });
        navRow.addView(nextBtn, size(48, 48));
        content.addView(navRow, size(MATCH, WRAP));

        space(content, 14);

        for (int r = 0; r < 3; r++) {
            LinearLayout gridRow = horizontal();
            if (r > 0) {
                LinearLayout.LayoutParams rowLp = size(MATCH, WRAP);
                rowLp.topMargin = dp(8);
                content.addView(gridRow, rowLp);
            } else {
                content.addView(gridRow, size(MATCH, WRAP));
            }
            for (int c = 0; c < 3; c++) {
                final int idx = r * 3 + c;
                TextView cell = text("", 15, ink, true);
                cell.setFontFeatureSettings("tnum");
                cell.setGravity(Gravity.CENTER);
                cell.setMinHeight(dp(48));
                cell.setClickable(true);
                cell.setFocusable(true);
                cell.setOnClickListener(v -> {
                    draftYear[0] = pageStartYear[0] + idx;
                    refreshGrid.run();
                });
                LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(0, dp(48), 1f);
                if (c > 0) cellLp.setMarginStart(dp(8));
                gridRow.addView(cell, cellLp);
                cells[idx] = cell;
            }
        }
        refreshGrid.run();

        space(content, 18);

        final BottomSheetDialog[] holder = new BottomSheetDialog[1];
        LinearLayout actions = horizontal();

        MaterialButton thisYearBtn = softPillButton("Tahun Ini", mint, green, () -> {
            int currentYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR);
            if (holder[0] != null) holder[0].dismiss();
            onSelect.onSelect(currentYear);
        });
        LinearLayout.LayoutParams thisLp = new LinearLayout.LayoutParams(0, WRAP, 1f);
        thisLp.setMarginEnd(dp(10));
        actions.addView(thisYearBtn, thisLp);

        MaterialButton applyBtn = button("Terapkan", true, () -> {
            if (holder[0] != null) holder[0].dismiss();
            onSelect.onSelect(draftYear[0]);
        });
        actions.addView(applyBtn, new LinearLayout.LayoutParams(0, WRAP, 1.25f));
        content.addView(actions, size(MATCH, WRAP));

        holder[0] = createBottomSheet(context, content);
        holder[0].show();
    }

    @SuppressWarnings("deprecation")
    static void switchTab(AppCompatActivity activity, Intent intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        Bundle options = ActivityOptions.makeCustomAnimation(activity, 0, 0).toBundle();
        activity.startActivity(intent, options);
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activity.overridePendingTransition(0, 0);
        }
    }

    static void disableTabTransitions(AppCompatActivity activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0);
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0);
        }
    }

    @SuppressWarnings("deprecation")
    static void disableCloseTransition(AppCompatActivity activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activity.overridePendingTransition(0, 0);
        }
    }

    static boolean animationsEnabled(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return ValueAnimator.areAnimatorsEnabled();
        }
        return Settings.Global.getFloat(context.getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
    }

    void navigation(int selectedId, OnTabSelected onTab, Runnable onFab) {
        root.setClipChildren(false);
        root.setClipToPadding(false);
        ViewCashBottomNavBinding nav = ViewCashBottomNavBinding.inflate(
                LayoutInflater.from(context), root, false);
        nav.getRoot().setTranslationZ(dp(4));
        bindBottomNav(nav, selectedId, onTab, onFab);
        root.addView(nav.getRoot(), size(MATCH, WRAP));
    }

    static void bindBottomNav(ViewCashBottomNavBinding nav, int selectedId,
                              OnTabSelected onTab, Runnable onFab) {
        updateBottomNavSelection(nav, selectedId);
        nav.navHome.setOnClickListener(v -> onTab.onSelect(R.id.navHome));
        nav.navHistory.setOnClickListener(v -> onTab.onSelect(R.id.navHistory));
        nav.navMap.setOnClickListener(v -> onTab.onSelect(R.id.navMap));
        nav.navInsight.setOnClickListener(v -> onTab.onSelect(R.id.navInsight));
        nav.fabAdd.setOnClickListener(v -> {
            if (onFab != null) onFab.run();
        });
    }

    static void updateBottomNavSelection(ViewCashBottomNavBinding nav, int selectedId) {
        Context ctx = nav.getRoot().getContext();
        int activeColor = ctx.getColor(R.color.cash_green);
        int inactiveColor = ctx.getColor(R.color.cash_secondary);
        applyTabState(nav.navHome, nav.iconNavHome, nav.labelNavHome,
                selectedId == R.id.navHome, activeColor, inactiveColor);
        applyTabState(nav.navHistory, nav.iconNavHistory, nav.labelNavHistory,
                selectedId == R.id.navHistory, activeColor, inactiveColor);
        applyTabState(nav.navMap, nav.iconNavMap, nav.labelNavMap,
                selectedId == R.id.navMap, activeColor, inactiveColor);
        applyTabState(nav.navInsight, nav.iconNavInsight, nav.labelNavInsight,
                selectedId == R.id.navInsight, activeColor, inactiveColor);
    }

    private static void applyTabState(View tab, ImageView icon, TextView label,
                                      boolean selected, int activeColor, int inactiveColor) {
        tab.setSelected(selected);
        int tint = selected ? activeColor : inactiveColor;
        icon.setBackgroundResource(selected ? R.drawable.cash_nav_pill : 0);
        ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(tint));
        label.setTextColor(tint);
    }

    LinearLayout row(String title, String detail, int icon, Runnable action) {
        LinearLayout row = horizontal();
        row.setMinimumHeight(dp(64));
        row.setPadding(dp(14), dp(10), dp(14), dp(10));
        row.setBackground(clickable(surface, 16, outline));
        row.setFocusable(true);
        row.setOnClickListener(v -> action.run());

        ImageView badge = icon(icon);
        badge.setBackgroundResource(R.drawable.cash_icon_background);
        badge.setPadding(dp(9), dp(9), dp(9), dp(9));
        row.addView(badge, size(38, 38));

        LinearLayout labels = column();
        labels.setPadding(dp(12), 0, dp(8), 0);
        labels.addView(text(title, 14, ink, true));
        TextView detailView = text(detail, 12, muted, false);
        detailView.setFontFeatureSettings("tnum");
        if (detail == null || detail.isEmpty()) detailView.setVisibility(View.GONE);
        labels.addView(detailView);
        row.addView(labels, new LinearLayout.LayoutParams(0, WRAP, 1f));

        ImageView chevron = icon(R.drawable.ic_cash_chevron);
        chevron.setColorFilter(muted);
        row.addView(chevron, size(20, 20));
        return row;
    }

    ImageView icon(int res) {
        ImageView image = new ImageView(context);
        image.setImageResource(res);
        image.setColorFilter(green);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return image;
    }

    Field field(String label, String hint, String help, int inputType, int size) {
        LinearLayout group = column();
        TextView caption = text(label, 12, muted, true);
        caption.setPadding(0, 0, 0, dp(4));
        group.addView(caption);
        EditText input = new EditText(context);
        input.setId(View.generateViewId());
        caption.setLabelFor(input.getId());
        input.setTextSize(size);
        input.setTextColor(ink);
        input.setHintTextColor(muted);
        input.setContentDescription(label);
        input.setSingleLine(true);
        input.setInputType(inputType);
        input.setTypeface(fontRegular());
        input.setHint(hint);
        input.setPadding(dp(14), dp(8), dp(14), dp(8));
        input.setMinimumHeight(dp(size > 20 ? 56 : 48));
        group.addView(input, size(MATCH, WRAP));
        TextView helper = text(help, 12, muted, true);
        helper.setPadding(0, dp(4), 0, 0);
        helper.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        group.addView(helper);
        Field field = new Field(group, caption, input, helper, help);
        field.error(null);
        return field;
    }

    Field currency(String label, String help) {
        Field field = field(label, "Rp", help, InputType.TYPE_CLASS_NUMBER, 24);
        EditText input = field.input;
        input.setTypeface(fontBold());
        input.setFontFeatureSettings("tnum");
        input.setKeyListener(DigitsKeyListener.getInstance("0123456789.Rp"));
        input.setRawInputType(InputType.TYPE_CLASS_NUMBER);
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable value) {
                String digits = digits(value.toString());
                String formatted = digits.isEmpty() ? "" : "Rp" + NumberFormat.getIntegerInstance(MainActivity.INDONESIAN)
                        .format(new BigInteger(digits));
                if (formatted.contentEquals(value)) return;
                int cursor = Math.min(value.length(), Math.max(0, input.getSelectionStart()));
                int after = digits(value.subSequence(cursor, value.length()).toString()).length();
                value.replace(0, value.length(), formatted);
                int position = value.length();
                while (after > 0 && position > 0) {
                    if (Character.isDigit(value.charAt(--position))) after--;
                }
                input.setSelection(position);
            }
        });
        return field;
    }

    static String digits(String value) {
        return value.replaceAll("[^0-9]", "");
    }

    final class Field {
        final LinearLayout group;
        final TextView label;
        final EditText input;
        final TextView hint;
        final String help;

        Field(LinearLayout group, TextView label, EditText input, TextView hint, String help) {
            this.group = group;
            this.label = label;
            this.input = input;
            this.hint = hint;
            this.help = help;
        }

        void error(String message) {
            if (phaseFlow && message == null) {
                StateListDrawable background = new StateListDrawable();
                int focus = context.getColor(R.color.cash_flow_focus);
                background.addState(new int[]{android.R.attr.state_focused}, shape(surface, 12, focus));
                background.addState(new int[0], shape(surface, 12, context.getColor(R.color.cash_flow_line)));
                input.setBackground(background);
            } else {
                input.setBackground(shape(surface, 12, message == null ? FIELD_OUTLINE : ERROR));
            }
            label.setTextColor(message == null ? muted : ERROR);
            hint.setTextColor(message == null ? muted : ERROR);
            hint.setText(message == null ? help : message);
            hint.setVisibility(message == null && help.isEmpty() ? View.GONE : View.VISIBLE);
        }

        String value() {
            return input.getText().toString().trim();
        }

        void amount(long value) {
            input.setText(value == 0 ? "" : Long.toString(value));
            input.setSelection(input.length());
        }
    }
}
