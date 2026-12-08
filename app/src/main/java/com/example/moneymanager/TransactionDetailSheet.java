package com.example.moneymanager;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.exifinterface.media.ExifInterface;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.io.File;
import java.io.IOException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.Map;

import static com.example.moneymanager.CashScreen.MATCH;
import static com.example.moneymanager.CashScreen.WRAP;

final class TransactionDetailSheet {

    interface Listener {
        void onEdit(Transaction transaction);
        void onDelete(Transaction transaction);
    }

    private TransactionDetailSheet() {}

    static void show(AppCompatActivity activity, Transaction transaction,
                     Map<Long, String> walletNames, Listener listener) {
        if (transaction == null) return;
        CashScreen screen = new CashScreen(activity, null, null, true);

        ScrollView scroller = new ScrollView(activity);
        scroller.setVerticalScrollBarEnabled(false);
        LinearLayout content = screen.column();

        // Type badge
        String typeLabel;
        int badgeBg;
        int badgeText;
        if (transaction.isTransfer) {
            typeLabel = "Transfer";
            badgeBg = screen.pillNeutral;
            badgeText = screen.muted;
        } else if (transaction.income) {
            typeLabel = "Pemasukan";
            badgeBg = screen.mint;
            badgeText = screen.vibrant;
        } else {
            typeLabel = "Pengeluaran";
            badgeBg = screen.pillNeutral;
            badgeText = screen.green;
        }
        TextView badge = screen.text(typeLabel, 12, badgeText, true);
        badge.setPadding(screen.dp(12), screen.dp(5), screen.dp(12), screen.dp(5));
        badge.setBackground(screen.shape(badgeBg, 99, 0));
        content.addView(badge, screen.size(WRAP, WRAP));

        screen.space(content, 10);

        // Large tnum amount
        String formatted = Transaction.rupiah(transaction.amount);
        String signedAmount;
        int amountColor;
        if (transaction.isTransfer) {
            signedAmount = (transaction.income ? "+ " : "- ") + formatted;
            amountColor = screen.muted;
        } else if (transaction.income) {
            signedAmount = "+ " + formatted;
            amountColor = screen.incomeText;
        } else {
            signedAmount = "- " + formatted;
            amountColor = screen.ink;
        }
        TextView amountView = screen.money(signedAmount, 28, amountColor);
        amountView.setLetterSpacing(-0.02f);
        content.addView(amountView, screen.size(MATCH, WRAP));

        screen.space(content, 4);

        // Title
        String category = Transaction.displayCategory(transaction.category);
        String displayTitle = transaction.title != null && !transaction.title.trim().isEmpty()
                ? transaction.title.trim()
                : (transaction.notes != null && !transaction.notes.trim().isEmpty() ? transaction.notes.trim() : category);
        TextView titleView = screen.heading(displayTitle, 18);
        ViewCompat.setAccessibilityHeading(titleView, true);
        content.addView(titleView, screen.size(MATCH, WRAP));

        screen.space(content, 16);

        // Structured details card
        LinearLayout detailCard = screen.card();
        detailCard.setPadding(screen.dp(16), screen.dp(12), screen.dp(16), screen.dp(12));

        boolean hasRow = false;
        hasRow = addDetailRow(screen, detailCard, "Tanggal", formatDate(transaction.date), hasRow);
        hasRow = addDetailRow(screen, detailCard, "Kategori",
                transaction.isTransfer ? "Transfer" : category, hasRow);
        hasRow = addDetailRow(screen, detailCard, "Kantong",
                resolveWalletName(activity, transaction, walletNames), hasRow);

        if (transaction.store != null && !transaction.store.trim().isEmpty()) {
            String sourceLabel = transaction.income ? "Sumber / Pengirim" : "Toko";
            hasRow = addDetailRow(screen, detailCard, sourceLabel, transaction.store.trim(), hasRow);
        }
        if (transaction.notes != null && !transaction.notes.trim().isEmpty()) {
            hasRow = addDetailRow(screen, detailCard, "Catatan", transaction.notes.trim(), hasRow);
        }
        String locationText = resolveLocation(transaction);
        if (!locationText.isEmpty()) {
            addDetailRow(screen, detailCard, "Lokasi", locationText, hasRow);
        }
        content.addView(detailCard, screen.size(MATCH, WRAP));

        // Optional receipt / transfer proof thumbnail
        if (transaction.photoPath != null && !transaction.photoPath.trim().isEmpty()) {
            File photoFile = new File(transaction.photoPath);
            if (photoFile.exists()) {
                screen.space(content, 14);
                String attachmentTitle = transaction.income ? "Bukti transfer" : "Foto struk";
                content.addView(screen.text(attachmentTitle, 12, screen.muted, true), screen.size(MATCH, WRAP));
                screen.space(content, 6);

                MaterialCardView photoCard = new MaterialCardView(activity);
                photoCard.setRadius(screen.dp(16));
                photoCard.setCardElevation(0f);
                photoCard.setStrokeColor(screen.outline);
                photoCard.setStrokeWidth(screen.dp(1));
                photoCard.setCardBackgroundColor(screen.surface);

                ImageView receiptImage = new ImageView(activity);
                receiptImage.setAdjustViewBounds(true);
                receiptImage.setMaxHeight(screen.dp(200));
                receiptImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
                receiptImage.setContentDescription(transaction.income
                        ? "Bukti transfer transaksi" : "Foto struk transaksi");
                photoCard.addView(receiptImage, new MaterialCardView.LayoutParams(MATCH, WRAP));
                content.addView(photoCard, screen.size(MATCH, WRAP));

                final String path = photoFile.getAbsolutePath();
                AppExecutors.diskIO(() -> {
                    Bitmap bmp = decodeReceiptThumbnail(path);
                    AppExecutors.mainThread(() -> {
                        if (activity.isFinishing() || activity.isDestroyed()) return;
                        if (bmp != null) {
                            receiptImage.setImageBitmap(bmp);
                        } else {
                            photoCard.setVisibility(View.GONE);
                        }
                    });
                });
            }
        }

        screen.space(content, 20);

        // Action Buttons: Edit Transaksi (primary) + Hapus (soft-danger)
        final BottomSheetDialog[] sheetHolder = new BottomSheetDialog[1];
        LinearLayout actions = screen.horizontal();

        MaterialButton editBtn = screen.button("Edit Transaksi", true, () -> {
            if (sheetHolder[0] != null) sheetHolder[0].dismiss();
            listener.onEdit(transaction);
        });
        LinearLayout.LayoutParams editLp = new LinearLayout.LayoutParams(0, WRAP, 1.35f);
        editLp.setMarginEnd(screen.dp(10));
        actions.addView(editBtn, editLp);

        MaterialButton deleteBtn = screen.softPillButton(
                "Hapus",
                screen.dangerBg,
                screen.dangerText,
                () -> {
                    if (sheetHolder[0] != null) sheetHolder[0].dismiss();
                    screen.showConfirmSheet(
                            transaction.income ? "Hapus pemasukan?" : "Hapus transaksi?",
                            transaction.income
                                    ? "Data pemasukan dan bukti transfer akan dihapus permanen."
                                    : "Data transaksi dan foto struk akan dihapus permanen.",
                            "Hapus",
                            true,
                            () -> listener.onDelete(transaction));
                });
        actions.addView(deleteBtn, new LinearLayout.LayoutParams(0, WRAP, 1f));
        content.addView(actions, screen.size(MATCH, WRAP));

        scroller.addView(content, new ScrollView.LayoutParams(MATCH, WRAP));
        sheetHolder[0] = CashScreen.createBottomSheet(activity, scroller);
        sheetHolder[0].show();
    }

    private static boolean addDetailRow(CashScreen screen, LinearLayout parent,
                                        String label, String value, boolean addDivider) {
        if (value == null || value.trim().isEmpty()) return addDivider;
        if (addDivider) {
            View divider = new View(screen.context);
            divider.setBackgroundColor(screen.outline);
            LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(MATCH, screen.dp(1));
            divLp.topMargin = screen.dp(10);
            divLp.bottomMargin = screen.dp(10);
            parent.addView(divider, divLp);
        }
        LinearLayout row = screen.horizontal();
        row.setGravity(Gravity.TOP);
        TextView keyView = screen.text(label, 13, screen.muted, false);
        row.addView(keyView, new LinearLayout.LayoutParams(screen.dp(116), WRAP));

        TextView valView = screen.text(value, 14, screen.ink, true);
        valView.setGravity(Gravity.END);
        valView.setFontFeatureSettings("tnum");
        row.addView(valView, new LinearLayout.LayoutParams(0, WRAP, 1f));
        parent.addView(row, screen.size(MATCH, WRAP));
        return true;
    }

    private static String resolveWalletName(AppCompatActivity activity, Transaction t,
                                            Map<Long, String> walletNames) {
        if (walletNames != null) {
            String name = walletNames.get(t.walletId);
            if (name != null && !name.trim().isEmpty()) return name;
        }
        return "Card".equals(t.method)
                ? activity.getString(R.string.cash_card)
                : activity.getString(R.string.cash_cash);
    }

    private static String resolveLocation(Transaction t) {
        if (t.location != null && !t.location.trim().isEmpty()) {
            return t.location.trim();
        }
        if (t.latitude != null && t.longitude != null) {
            return String.format(Locale.US, "%.5f, %.5f", t.latitude, t.longitude);
        }
        return "";
    }

    private static String formatDate(String storedDate) {
        if (storedDate == null || storedDate.trim().isEmpty()) return "-";
        try {
            return new SimpleDateFormat("d MMMM yyyy", MainActivity.INDONESIAN)
                    .format(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(storedDate));
        } catch (ParseException | NullPointerException e) {
            return storedDate;
        }
    }

    private static Bitmap decodeReceiptThumbnail(String path) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            int sample = 1;
            while (bounds.outWidth / sample > 1000) sample *= 2;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            Bitmap bmp = BitmapFactory.decodeFile(path, opts);
            if (bmp == null) return null;
            try {
                ExifInterface exif = new ExifInterface(path);
                int ori = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                int deg = ori == ExifInterface.ORIENTATION_ROTATE_90 ? 90
                        : ori == ExifInterface.ORIENTATION_ROTATE_180 ? 180
                        : ori == ExifInterface.ORIENTATION_ROTATE_270 ? 270 : 0;
                if (deg != 0) {
                    Matrix m = new Matrix();
                    m.postRotate(deg);
                    Bitmap rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
                    if (rotated != bmp) bmp.recycle();
                    bmp = rotated;
                }
            } catch (IOException ignored) {
            }
            return bmp;
        } catch (OutOfMemoryError | RuntimeException ignored) {
            return null;
        }
    }
}
