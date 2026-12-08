package com.example.moneymanager;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.math.BigInteger;

import static com.example.moneymanager.CashScreen.MATCH;
import static com.example.moneymanager.CashScreen.WRAP;

final class PocketSheets {

    interface DetailListener {
        void onAddMoney(Wallet wallet);
        void onTransfer(Wallet wallet);
        void onPocketChanged(String message);
    }

    interface EditorListener {
        void onSaved(String message);
    }

    private static final class Template {
        final String label;
        final String name;
        final String kind;
        final String iconKey;
        final String linkedCategory;

        Template(String label, String name, String kind, String iconKey, String linkedCategory) {
            this.label = label;
            this.name = name;
            this.kind = kind;
            this.iconKey = iconKey;
            this.linkedCategory = linkedCategory;
        }
    }

    private static final Template[] TEMPLATES = {
            new Template("Tunai", "Tunai", Wallet.KIND_SPENDING, Wallet.ICON_CASH, ""),
            new Template("Rekening Bank", "Rekening Bank", Wallet.KIND_SPENDING, Wallet.ICON_BANK, ""),
            new Template("E-Wallet", "E-Wallet", Wallet.KIND_SPENDING, Wallet.ICON_EWALLET, ""),
            new Template("Tabungan Nikah", "Tabungan Nikah", Wallet.KIND_SAVING, Wallet.ICON_WEDDING, ""),
            new Template("Dana Darurat", "Dana Darurat", Wallet.KIND_SAVING, Wallet.ICON_SAVING, ""),
            new Template("Uang Makan", "Uang Makan", Wallet.KIND_SPENDING, Wallet.ICON_FOOD, "Makanan dan minuman")
    };

    private PocketSheets() {}

    static void showDetail(AppCompatActivity activity, String userId, Wallet wallet,
                           int activeCount, boolean hideBalance, DetailListener listener) {
        CashScreen screen = new CashScreen(activity, null, null, true);
        LinearLayout content = screen.column();

        // Header: icon + name + badges
        LinearLayout header = screen.horizontal();
        ImageView badgeIcon = screen.icon(CashScreen.walletIcon(wallet));
        badgeIcon.setBackgroundResource(R.drawable.cash_circle_mint);
        badgeIcon.setPadding(screen.dp(12), screen.dp(12), screen.dp(12), screen.dp(12));
        header.addView(badgeIcon, screen.size(52, 52));

        LinearLayout titleCol = screen.column();
        titleCol.setPadding(screen.dp(14), 0, 0, 0);
        TextView nameView = screen.heading(wallet.name, 19);
        ViewCompat.setAccessibilityHeading(nameView, true);
        titleCol.addView(nameView);

        LinearLayout badges = screen.horizontal();
        badges.setPadding(0, screen.dp(4), 0, 0);
        badges.addView(pillBadge(screen,
                wallet.isSaving() ? "Kantong Nabung" : "Kantong Bayar",
                screen.mint, screen.green));
        if (wallet.hasLinkedCategory()) {
            TextView catBadge = pillBadge(screen,
                    "Auto · " + wallet.shortLinkedCategory(),
                    screen.pillNeutral, screen.vibrant);
            LinearLayout.LayoutParams catLp = screen.size(WRAP, WRAP);
            catLp.setMarginStart(screen.dp(6));
            badges.addView(catBadge, catLp);
        }
        titleCol.addView(badges);
        header.addView(titleCol, new LinearLayout.LayoutParams(0, WRAP, 1f));
        content.addView(header, screen.size(MATCH, WRAP));

        screen.space(content, 16);

        // Balance & Target Summary Card
        LinearLayout summaryCard = screen.card();
        summaryCard.addView(screen.text("Saldo saat ini", 12, screen.muted, true));
        screen.space(summaryCard, 4);
        String balanceText = hideBalance
                ? activity.getString(R.string.cash_balance_masked)
                : Transaction.rupiah(wallet.balance);
        TextView balanceView = screen.money(balanceText, 24, screen.ink);
        balanceView.setLetterSpacing(-0.02f);
        summaryCard.addView(balanceView);

        if (wallet.hasTarget()) {
            int pct = wallet.getProgressPercent();
            screen.space(summaryCard, 12);
            LinearProgressIndicator bar = new LinearProgressIndicator(activity);
            bar.setMax(100);
            bar.setProgress(pct);
            bar.setTrackThickness(screen.dp(7));
            bar.setTrackCornerRadius(screen.dp(4));
            bar.setIndicatorColor(screen.vibrant);
            bar.setTrackColor(screen.mint);
            bar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            summaryCard.addView(bar, screen.size(MATCH, WRAP));

            screen.space(summaryCard, 8);
            LinearLayout targetRow = screen.horizontal();
            TextView pctView = screen.text(pct + "% tercapai", 12, screen.vibrant, true);
            pctView.setFontFeatureSettings("tnum");
            targetRow.addView(pctView, new LinearLayout.LayoutParams(0, WRAP, 1f));

            String targetText = hideBalance
                    ? activity.getString(R.string.cash_balance_masked)
                    : Transaction.rupiah(wallet.targetAmount);
            TextView targetView = screen.text("Target · " + targetText, 12, screen.muted, true);
            targetView.setFontFeatureSettings("tnum");
            targetRow.addView(targetView, screen.size(WRAP, WRAP));
            summaryCard.addView(targetRow, screen.size(MATCH, WRAP));

            BigInteger remaining = wallet.targetAmount.subtract(wallet.balance);
            if (remaining.signum() > 0 && !hideBalance) {
                TextView remView = screen.text("Kurang " + Transaction.rupiah(remaining) + " lagi menuju target",
                        12, screen.muted, false);
                remView.setPadding(0, screen.dp(4), 0, 0);
                remView.setFontFeatureSettings("tnum");
                summaryCard.addView(remView);
            } else if (remaining.signum() <= 0) {
                TextView doneView = screen.text("Target tabungan sudah tercapai!", 12, screen.vibrant, true);
                doneView.setPadding(0, screen.dp(4), 0, 0);
                summaryCard.addView(doneView);
            }
        }
        content.addView(summaryCard, screen.size(MATCH, WRAP));
        screen.space(content, 16);

        final BottomSheetDialog[] sheetHolder = new BottomSheetDialog[1];

        // Quick Action Row 1: Tambah Uang & Pindah Saldo
        LinearLayout primaryRow = screen.horizontal();
        MaterialButton btnAddMoney = screen.button("Tambah Uang", true, () -> {
            if (sheetHolder[0] != null) sheetHolder[0].dismiss();
            listener.onAddMoney(wallet);
        });
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(0, WRAP, 1f);
        addLp.setMarginEnd(screen.dp(8));
        primaryRow.addView(btnAddMoney, addLp);

        MaterialButton btnTransfer = screen.softPillButton("Pindah Saldo", screen.mint, screen.green, () -> {
            if (sheetHolder[0] != null) sheetHolder[0].dismiss();
            listener.onTransfer(wallet);
        });
        primaryRow.addView(btnTransfer, new LinearLayout.LayoutParams(0, WRAP, 1f));
        content.addView(primaryRow, screen.size(MATCH, WRAP));

        screen.space(content, 10);

        // Quick Action Row 2: Edit Kantong & Hapus Kantong
        LinearLayout secondaryRow = screen.horizontal();
        MaterialButton btnEdit = screen.softPillButton("Edit Kantong", screen.pillNeutral, screen.ink, () -> {
            if (sheetHolder[0] != null) sheetHolder[0].dismiss();
            showEditor(activity, userId, wallet, listener::onPocketChanged);
        });
        LinearLayout.LayoutParams editLp = new LinearLayout.LayoutParams(0, WRAP, 1f);
        editLp.setMarginEnd(screen.dp(8));
        secondaryRow.addView(btnEdit, editLp);

        MaterialButton btnDelete = screen.softPillButton("Hapus Kantong", screen.dangerBg, screen.dangerText, () -> {
            if (sheetHolder[0] != null) sheetHolder[0].dismiss();
            confirmDeletePocket(activity, userId, wallet, activeCount, listener);
        });
        secondaryRow.addView(btnDelete, new LinearLayout.LayoutParams(0, WRAP, 1f));
        content.addView(secondaryRow, screen.size(MATCH, WRAP));

        sheetHolder[0] = CashScreen.createBottomSheet(activity, content);
        sheetHolder[0].show();
    }

    private static void confirmDeletePocket(AppCompatActivity activity, String userId, Wallet wallet,
                                            int activeCount, DetailListener listener) {
        CashScreen screen = new CashScreen(activity, null, null, true);
        if (activeCount <= 1) {
            LinearLayout content = screen.column();
            TextView title = screen.heading("Tidak dapat menghapus kantong", 19);
            ViewCompat.setAccessibilityHeading(title, true);
            content.addView(title);
            screen.space(content, 8);
            content.addView(screen.text(
                    "Minimal harus tersisa 1 kantong aktif di akun Anda. Buat kantong lain terlebih dahulu sebelum menghapus kantong ini.",
                    14, screen.muted, false));
            screen.space(content, 18);
            final BottomSheetDialog[] holder = new BottomSheetDialog[1];
            content.addView(screen.button("Mengerti", true, () -> {
                if (holder[0] != null) holder[0].dismiss();
            }), screen.size(MATCH, WRAP));
            holder[0] = CashScreen.createBottomSheet(activity, content);
            holder[0].show();
            return;
        }

        if (wallet.balance != null && wallet.balance.signum() > 0) {
            LinearLayout content = screen.column();
            TextView title = screen.heading("Kantong masih memiliki saldo", 19);
            ViewCompat.setAccessibilityHeading(title, true);
            content.addView(title);
            screen.space(content, 8);
            content.addView(screen.text(
                    wallet.name + " masih memiliki saldo " + Transaction.rupiah(wallet.balance)
                            + ". Sebaiknya pindahkan saldo ke kantong lain terlebih dahulu agar total saldo tetap akurat.",
                    14, screen.muted, false));
            screen.space(content, 18);

            final BottomSheetDialog[] holder = new BottomSheetDialog[1];
            content.addView(screen.button("Transfer saldo dulu", true, () -> {
                if (holder[0] != null) holder[0].dismiss();
                listener.onTransfer(wallet);
            }), screen.size(MATCH, WRAP));
            screen.space(content, 8);

            LinearLayout bottomRow = screen.horizontal();
            MaterialButton cancel = screen.softPillButton(activity.getString(R.string.cash_cancel),
                    screen.pillNeutral, screen.ink, () -> {
                        if (holder[0] != null) holder[0].dismiss();
                    });
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, WRAP, 1f);
            cLp.setMarginEnd(screen.dp(8));
            bottomRow.addView(cancel, cLp);

            MaterialButton forceDelete = screen.softPillButton("Tetap hapus",
                    screen.dangerBg, screen.dangerText, () -> {
                        if (holder[0] != null) holder[0].dismiss();
                        executeDeletePocket(activity, userId, wallet, listener);
                    });
            bottomRow.addView(forceDelete, new LinearLayout.LayoutParams(0, WRAP, 1f));
            content.addView(bottomRow, screen.size(MATCH, WRAP));

            holder[0] = CashScreen.createBottomSheet(activity, content);
            holder[0].show();
            return;
        }

        screen.showConfirmSheet(
                "Hapus " + wallet.name + "?",
                "Jika kantong ini sudah memiliki riwayat transaksi, kantong akan diarsipkan agar laporan lama tetap utuh.",
                "Hapus Kantong",
                true,
                () -> executeDeletePocket(activity, userId, wallet, listener));
    }

    private static void executeDeletePocket(AppCompatActivity activity, String userId, Wallet wallet,
                                            DetailListener listener) {
        DBHelper db = DBHelper.getInstance(activity);
        AppExecutors.diskIO(() -> {
            int result = db.archiveOrDeleteWallet(userId, wallet.id);
            AppExecutors.mainThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) return;
                if (result == DBHelper.WALLET_DELETE_LAST) {
                    listener.onPocketChanged("Minimal harus tersisa 1 kantong aktif");
                } else if (result == DBHelper.WALLET_ARCHIVED) {
                    listener.onPocketChanged("Kantong " + wallet.name + " diarsipkan (riwayat tetap aman)");
                } else if (result == DBHelper.WALLET_DELETED) {
                    listener.onPocketChanged("Kantong " + wallet.name + " berhasil dihapus");
                } else {
                    listener.onPocketChanged("Gagal menghapus kantong");
                }
            });
        });
    }

    static void showEditor(AppCompatActivity activity, String userId, Wallet existing, EditorListener listener) {
        boolean isEdit = existing != null;
        CashScreen screen = new CashScreen(activity, null, null, true);

        final String[] selectedKind = {isEdit ? existing.pocketKind : Wallet.KIND_SPENDING};
        final String[] selectedIcon = {isEdit ? existing.iconKey : Wallet.ICON_WALLET};
        final String[] selectedCategory = {isEdit ? existing.linkedCategory : ""};
        final boolean[] saving = {false};

        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = screen.column();

        TextView title = screen.heading(isEdit ? "Edit Kantong" : "Buat Kantong Baru", 20);
        ViewCompat.setAccessibilityHeading(title, true);
        content.addView(title);
        screen.space(content, 4);
        content.addView(screen.text(
                isEdit ? "Perbarui informasi kantong, target tabungan, atau tautan kategori."
                        : "Pisahkan dana harian dan tabungan impian agar keuangan lebih rapi.",
                13, screen.muted, false));
        screen.space(content, 14);

        // References updated dynamically
        final TextView[] kindTabSpending = new TextView[1];
        final TextView[] kindTabSaving = new TextView[1];
        final CashScreen.Field[] nameFieldHolder = new CashScreen.Field[1];
        final CashScreen.Field[] initialFieldHolder = new CashScreen.Field[1];
        final CashScreen.Field[] targetFieldHolder = new CashScreen.Field[1];
        final ImageButton[] iconButtons = new ImageButton[Wallet.ALL_ICONS.length];
        final String[] categoryOptions = new String[Transaction.CATEGORIES.length + 1];
        categoryOptions[0] = "";
        System.arraycopy(Transaction.CATEGORIES, 0, categoryOptions, 1, Transaction.CATEGORIES.length);
        final TextView[] categoryChips = new TextView[categoryOptions.length];

        Runnable refreshKindUi = () -> {
            boolean isSaving = Wallet.KIND_SAVING.equals(selectedKind[0]);
            applySegmentTab(screen, kindTabSpending[0], !isSaving);
            applySegmentTab(screen, kindTabSaving[0], isSaving);
            if (targetFieldHolder[0] != null) {
                targetFieldHolder[0].group.setVisibility(isSaving ? View.VISIBLE : View.GONE);
            }
        };

        Runnable refreshIconUi = () -> {
            for (int i = 0; i < Wallet.ALL_ICONS.length; i++) {
                ImageButton btn = iconButtons[i];
                if (btn == null) continue;
                boolean active = Wallet.ALL_ICONS[i].equals(selectedIcon[0]);
                btn.setSelected(active);
                btn.setBackground(CashScreen.shape(
                        activity,
                        active ? screen.mint : screen.surface,
                        14,
                        active ? screen.green : screen.outline,
                        active ? 2 : 1));
            }
        };

        Runnable refreshCategoryUi = () -> {
            for (int i = 0; i < categoryOptions.length; i++) {
                TextView chip = categoryChips[i];
                if (chip == null) continue;
                boolean active = categoryOptions[i].equals(selectedCategory[0]);
                chip.setSelected(active);
                chip.setTextColor(active ? screen.green : screen.muted);
                chip.setTypeface(active ? screen.fontSemiBold() : screen.fontRegular());
                chip.setBackground(CashScreen.shape(
                        activity,
                        active ? screen.mint : screen.surface,
                        999,
                        active ? screen.green : screen.outline,
                        active ? 2 : 1));
            }
        };

        // 1. Template Cepat (only when creating a new pocket)
        if (!isEdit) {
            content.addView(screen.text("Template cepat", 12, screen.muted, true));
            screen.space(content, 6);
            HorizontalScrollView tplScroll = new HorizontalScrollView(activity);
            tplScroll.setHorizontalScrollBarEnabled(false);
            LinearLayout tplRow = screen.horizontal();
            for (int i = 0; i < TEMPLATES.length; i++) {
                Template tpl = TEMPLATES[i];
                TextView chip = screen.text(tpl.label, 12, screen.green, true);
                chip.setMinHeight(screen.dp(40));
                chip.setGravity(Gravity.CENTER);
                chip.setPadding(screen.dp(12), screen.dp(8), screen.dp(12), screen.dp(8));
                chip.setBackground(screen.clickable(screen.mint, 999, 0));
                chip.setClickable(true);
                chip.setFocusable(true);
                chip.setOnClickListener(v -> {
                    if (nameFieldHolder[0] != null) {
                        nameFieldHolder[0].input.setText(tpl.name);
                        nameFieldHolder[0].error(null);
                    }
                    selectedKind[0] = tpl.kind;
                    selectedIcon[0] = tpl.iconKey;
                    selectedCategory[0] = tpl.linkedCategory;
                    refreshKindUi.run();
                    refreshIconUi.run();
                    refreshCategoryUi.run();
                });
                LinearLayout.LayoutParams lp = screen.size(WRAP, WRAP);
                if (i > 0) lp.setMarginStart(screen.dp(8));
                tplRow.addView(chip, lp);
            }
            tplScroll.addView(tplRow, screen.size(WRAP, WRAP));
            content.addView(tplScroll, screen.size(MATCH, WRAP));
            screen.space(content, 16);
        }

        // 2. Jenis Kantong (Segmented Pill)
        content.addView(screen.text("Jenis kantong", 12, screen.muted, true));
        screen.space(content, 6);
        LinearLayout kindTrack = screen.horizontal();
        kindTrack.setPadding(screen.dp(4), screen.dp(4), screen.dp(4), screen.dp(4));
        kindTrack.setBackground(screen.shape(screen.pillTrack, 16, 0));

        kindTabSpending[0] = screen.text("Kantong Bayar", 13, screen.muted, true);
        kindTabSpending[0].setGravity(Gravity.CENTER);
        kindTabSpending[0].setMinHeight(screen.dp(44));
        kindTabSpending[0].setClickable(true);
        kindTabSpending[0].setFocusable(true);
        kindTabSpending[0].setOnClickListener(v -> {
            selectedKind[0] = Wallet.KIND_SPENDING;
            refreshKindUi.run();
        });

        kindTabSaving[0] = screen.text("Kantong Nabung", 13, screen.muted, true);
        kindTabSaving[0].setGravity(Gravity.CENTER);
        kindTabSaving[0].setMinHeight(screen.dp(44));
        kindTabSaving[0].setClickable(true);
        kindTabSaving[0].setFocusable(true);
        kindTabSaving[0].setOnClickListener(v -> {
            selectedKind[0] = Wallet.KIND_SAVING;
            refreshKindUi.run();
        });

        kindTrack.addView(kindTabSpending[0], new LinearLayout.LayoutParams(0, screen.dp(44), 1f));
        LinearLayout.LayoutParams savLp = new LinearLayout.LayoutParams(0, screen.dp(44), 1f);
        savLp.setMarginStart(screen.dp(4));
        kindTrack.addView(kindTabSaving[0], savLp);
        content.addView(kindTrack, screen.size(MATCH, WRAP));
        screen.space(content, 14);

        // 3. Nama Kantong
        CashScreen.Field nameField = screen.field("Nama kantong", "Contoh: Uang Makan / Dana Darurat", "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 15);
        if (isEdit) nameField.input.setText(existing.name);
        nameFieldHolder[0] = nameField;
        content.addView(nameField.group, screen.size(MATCH, WRAP));
        screen.space(content, 14);

        // 4. Pemilih Ikon
        content.addView(screen.text("Pilih ikon", 12, screen.muted, true));
        screen.space(content, 6);
        HorizontalScrollView iconScroll = new HorizontalScrollView(activity);
        iconScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout iconRow = screen.horizontal();
        for (int i = 0; i < Wallet.ALL_ICONS.length; i++) {
            final String key = Wallet.ALL_ICONS[i];
            ImageButton btn = new ImageButton(activity);
            btn.setImageResource(CashScreen.walletIconByKey(key));
            btn.setImageTintList(ColorStateList.valueOf(screen.green));
            btn.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            btn.setPadding(screen.dp(12), screen.dp(12), screen.dp(12), screen.dp(12));
            btn.setContentDescription("Ikon " + Wallet.iconLabel(key));
            btn.setOnClickListener(v -> {
                selectedIcon[0] = key;
                refreshIconUi.run();
            });
            LinearLayout.LayoutParams lp = screen.size(48, 48);
            if (i > 0) lp.setMarginStart(screen.dp(8));
            iconRow.addView(btn, lp);
            iconButtons[i] = btn;
        }
        iconScroll.addView(iconRow, screen.size(WRAP, WRAP));
        content.addView(iconScroll, screen.size(MATCH, WRAP));
        screen.space(content, 14);

        // 5. Saldo Awal (Rp)
        CashScreen.Field initialField = screen.currency("Saldo awal (Rp)", "Opsional · default Rp0");
        initialField.input.setTextSize(18);
        if (isEdit && existing.initialBalance > 0) {
            initialField.amount(existing.initialBalance);
        }
        initialFieldHolder[0] = initialField;
        content.addView(initialField.group, screen.size(MATCH, WRAP));
        screen.space(content, 12);

        // 6. Target Nominal (Rp) - visible only for SAVING
        CashScreen.Field targetField = screen.currency("Target tabungan (Rp)", "Contoh: Rp10.000.000");
        targetField.input.setTextSize(18);
        if (isEdit && existing.targetAmount != null && existing.targetAmount.signum() > 0) {
            targetField.input.setText(existing.targetAmount.toString());
        }
        targetFieldHolder[0] = targetField;
        content.addView(targetField.group, screen.size(MATCH, WRAP));
        screen.space(content, 14);

        // 7. Tautkan ke Kategori (Opsional)
        content.addView(screen.text("Tautkan ke kategori (opsional)", 12, screen.muted, true));
        screen.space(content, 6);
        HorizontalScrollView catScroll = new HorizontalScrollView(activity);
        catScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout catRow = screen.horizontal();
        for (int i = 0; i < categoryOptions.length; i++) {
            final String catVal = categoryOptions[i];
            String label = catVal.isEmpty() ? "Tidak ditautkan (Umum)" : catVal;
            TextView chip = screen.text(label, 12, screen.muted, false);
            chip.setMinHeight(screen.dp(42));
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(screen.dp(14), screen.dp(8), screen.dp(14), screen.dp(8));
            chip.setClickable(true);
            chip.setFocusable(true);
            chip.setOnClickListener(v -> {
                selectedCategory[0] = catVal;
                refreshCategoryUi.run();
            });
            LinearLayout.LayoutParams lp = screen.size(WRAP, WRAP);
            if (i > 0) lp.setMarginStart(screen.dp(8));
            catRow.addView(chip, lp);
            categoryChips[i] = chip;
        }
        catScroll.addView(catRow, screen.size(WRAP, WRAP));
        content.addView(catScroll, screen.size(MATCH, WRAP));
        screen.space(content, 6);
        content.addView(screen.text(
                "Transaksi pada kategori ini akan otomatis mengurangi/menambah saldo kantong ini.",
                12, screen.muted, false));
        screen.space(content, 20);

        refreshKindUi.run();
        refreshIconUi.run();
        refreshCategoryUi.run();

        final BottomSheetDialog[] sheetHolder = new BottomSheetDialog[1];

        // Action Buttons
        LinearLayout actions = screen.horizontal();
        MaterialButton cancelBtn = screen.softPillButton(activity.getString(R.string.cash_cancel),
                screen.pillNeutral, screen.ink, () -> {
                    if (sheetHolder[0] != null) sheetHolder[0].dismiss();
                });
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(0, WRAP, 1f);
        cancelLp.setMarginEnd(screen.dp(10));
        actions.addView(cancelBtn, cancelLp);

        MaterialButton saveBtn = screen.button(isEdit ? "Simpan Perubahan" : "Simpan Kantong", true, () -> {});
        saveBtn.setOnClickListener(v -> {
            if (saving[0]) return;
            String name = nameField.value();
            if (name.isEmpty()) {
                nameField.error("Masukkan nama kantong");
                return;
            }
            nameField.error(null);

            long initialBalance = 0;
            String initDigits = CashScreen.digits(initialField.value());
            if (!initDigits.isEmpty()) {
                try {
                    initialBalance = Long.parseLong(initDigits);
                } catch (NumberFormatException e) {
                    initialField.error("Nominal saldo awal terlalu besar");
                    return;
                }
            }
            initialField.error(null);

            BigInteger targetAmount = BigInteger.ZERO;
            if (Wallet.KIND_SAVING.equals(selectedKind[0])) {
                String targetDigits = CashScreen.digits(targetField.value());
                if (!targetDigits.isEmpty()) {
                    try {
                        targetAmount = new BigInteger(targetDigits);
                    } catch (NumberFormatException e) {
                        targetField.error("Nominal target tidak valid");
                        return;
                    }
                }
            }
            targetField.error(null);

            Wallet wallet = new Wallet(
                    isEdit ? existing.id : 0,
                    userId,
                    name,
                    Wallet.typeForIcon(selectedIcon[0]),
                    initialBalance,
                    selectedKind[0],
                    targetAmount,
                    selectedIcon[0],
                    selectedCategory[0],
                    false
            );

            saving[0] = true;
            saveBtn.setEnabled(false);
            DBHelper db = DBHelper.getInstance(activity);
            AppExecutors.diskIO(() -> {
                boolean ok = isEdit ? db.updateWallet(wallet) > 0 : db.insertWallet(wallet) != -1;
                AppExecutors.mainThread(() -> {
                    saving[0] = false;
                    if (activity.isFinishing() || activity.isDestroyed()) return;
                    if (!ok) {
                        saveBtn.setEnabled(true);
                        nameField.error("Gagal menyimpan kantong. Coba lagi.");
                        return;
                    }
                    if (sheetHolder[0] != null) sheetHolder[0].dismiss();
                    listener.onSaved(isEdit
                            ? "Kantong " + wallet.name + " diperbarui"
                            : "Kantong " + wallet.name + " berhasil dibuat");
                });
            });
        });
        actions.addView(saveBtn, new LinearLayout.LayoutParams(0, WRAP, 1f));
        content.addView(actions, screen.size(MATCH, WRAP));

        scroll.addView(content, new ScrollView.LayoutParams(MATCH, WRAP));
        sheetHolder[0] = CashScreen.createBottomSheet(activity, scroll);
        sheetHolder[0].show();
    }

    private static TextView pillBadge(CashScreen screen, String text, int bgColor, int textColor) {
        TextView badge = screen.text(text, 11, textColor, true);
        badge.setPadding(screen.dp(8), screen.dp(3), screen.dp(8), screen.dp(3));
        badge.setBackground(screen.shape(bgColor, 999, 0));
        return badge;
    }

    private static void applySegmentTab(CashScreen screen, TextView tab, boolean active) {
        if (tab == null) return;
        tab.setSelected(active);
        tab.setTextColor(active ? screen.green : screen.muted);
        tab.setTypeface(active ? screen.fontBold() : screen.fontMedium());
        tab.setBackground(active
                ? screen.shape(screen.surface, 12, 0)
                : screen.clickable(Color.TRANSPARENT, 12, 0));
    }
}
