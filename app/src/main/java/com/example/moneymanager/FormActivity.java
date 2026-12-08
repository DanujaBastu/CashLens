package com.example.moneymanager;

import android.animation.ValueAnimator;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.exifinterface.media.ExifInterface;

import com.example.moneymanager.databinding.DialogReceiptSourceBinding;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static com.example.moneymanager.CashScreen.MATCH;
import static com.example.moneymanager.CashScreen.WRAP;

public class FormActivity extends AppCompatActivity {
    static final String EXTRA_INCOME = "income";
    static final String EXTRA_NOTES = "notes";
    static final String EXTRA_OPEN_RECEIPT = "open_receipt";
    static final String EXTRA_AMOUNT = "amount";
    static final String EXTRA_TITLE = "title";
    static final String EXTRA_CATEGORY = "category";
    static final String EXTRA_PRESELECT_INCOME = "preselect_income";
    static final String EXTRA_PRESELECT_WALLET_ID = "preselect_wallet_id";

    private final Calendar date = Calendar.getInstance();
    private final Calendar dateDraft = Calendar.getInstance();
    private final SimpleDateFormat storedDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final SimpleDateFormat visibleDate = new SimpleDateFormat("d MMM yyyy", MainActivity.INDONESIAN);
    private DBHelper db;
    private String userId;
    private long id;
    private String expenseCategory = "";
    private String incomeCategory = "";
    private String originalCategory = "";
    private TransactionLocation location = new TransactionLocation("", null, null);
    private String photoPath;
    private String originalPhoto;
    private File pendingFile;
    private final ExecutorService receiptExecutor = Executors.newSingleThreadExecutor();
    private Future<?> receiptTask;
    private String ocrPhotoPath;
    private long receiptTotal;
    private boolean receiptScanFailed;
    private boolean income;
    private boolean isTransfer;
    private List<Wallet> wallets = new ArrayList<>();
    private long selectedWalletId = -1;
    private boolean manualWalletSelected;
    private boolean autoRoutedWallet;
    private boolean saving;
    private CashScreen form;
    private MaterialButtonToggleGroup typeGroup;
    private MaterialButton expenseButton;
    private MaterialButton incomeButton;
    private MaterialButton example;

    // Expense form views
    private LinearLayout expenseContainer;
    private CashScreen.Field amount;
    private CashScreen.Field title;
    private CashScreen.Field store;
    private CashScreen.Field notes;
    private TextView categoryLabel;
    private TextView categoryHelp;
    private TextView formAutoRouteHint;
    private TextView detailsAutoRouteHint;
    private TextView dateLabel;
    private TextView locationLabel;
    private TextView detailsLocationLabel;
    private LinearLayout categoryButton;
    private ImageView receiptView;
    private TextView formReceiptStatus;
    private TextView detailsReceiptStatus;

    // Income form views (dedicated 1-page form)
    private LinearLayout incomeContainer;
    private CashScreen.Field incomeAmount;
    private CashScreen.Field incomeTitle;
    private CashScreen.Field incomeSource;
    private CashScreen.Field incomeNotes;
    private TextView incomeCategoryLabel;
    private TextView incomeCategoryHelp;
    private LinearLayout incomeCategoryButton;
    private ImageView incomeWalletIcon;
    private TextView incomeWalletTitle;
    private TextView incomeWalletDetail;
    private TextView incomeDateLabel;
    private ImageView incomeProofView;
    private MaterialButton incomeRemoveProofButton;

    private String page = "form";

    private final ActivityResultLauncher<Uri> takePicture =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), ok -> {
                if (pendingFile == null) return;
                if (ok) {
                    attachReceipt(pendingFile);
                } else {
                    pendingFile.delete();
                }
                pendingFile = null;
            });

    private final ActivityResultLauncher<String> pickImage =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) copyFromUri(uri);
            });

    private final ActivityResultLauncher<Intent> pickLocation =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    location = TransactionLocation.from(result.getData().getExtras());
                    updateLocationLabels();
                }
            });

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
        id = getIntent().getLongExtra("id", -1);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { back(); }
        });
        boolean needExisting = id != -1 && (state == null || !state.getBoolean("loaded", false));
        boolean preselectIncome = getIntent().getBooleanExtra(EXTRA_PRESELECT_INCOME, false);
        String loadingTitle = id != -1
                ? "Edit transaksi"
                : (preselectIncome ? "Tambah pemasukan" : "Tambah pengeluaran");
        CashScreen loading = new CashScreen(this, loadingTitle, this::finish);
        setContentView(loading.root);
        final long transactionId = id;
        final String activeUser = userId;
        AppExecutors.diskIO(() -> {
            List<Wallet> loadedWallets = db.getWalletsWithBalances(activeUser);
            Transaction existing = needExisting ? db.getById(activeUser, transactionId) : null;
            AppExecutors.mainThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (needExisting && existing == null) {
                    finish();
                    return;
                }
                wallets = loadedWallets;
                initializeUi(existing, state);
            });
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (userId != null) {
            AppLockHelper.enforceLock(this, userId, findViewById(android.R.id.content));
        }
    }

    private void initializeUi(Transaction existing, Bundle state) {
        if (existing != null) {
            try {
                date.setTime(storedDate.parse(existing.date));
            } catch (ParseException ignored) {
            }
            income = existing.income;
            isTransfer = existing.isTransfer;
            originalCategory = existing.category == null ? "" : existing.category;
            String displayCat = Transaction.displayCategory(originalCategory);
            if (income) {
                incomeCategory = displayCat;
            } else {
                expenseCategory = displayCat;
            }
            location = new TransactionLocation(existing.location, existing.latitude, existing.longitude);
            photoPath = existing.photoPath;
            originalPhoto = photoPath;
            selectedWalletId = existing.walletId;
            manualWalletSelected = true;
            autoRoutedWallet = false;
        } else if (state == null) {
            Intent input = getIntent();
            if (input.hasExtra(EXTRA_PRESELECT_INCOME)) {
                income = input.getBooleanExtra(EXTRA_PRESELECT_INCOME, false);
            }
            long preWalletId = input.getLongExtra(EXTRA_PRESELECT_WALLET_ID, -1);
            if (preWalletId > 0 && findWallet(preWalletId) != null) {
                selectedWalletId = preWalletId;
                manualWalletSelected = true;
                autoRoutedWallet = false;
            }
        }
        if (selectedWalletId <= 0 && !wallets.isEmpty()) {
            selectedWalletId = wallets.get(0).id;
        }
        buildForm(id != -1, existing);
        if (state != null) {
            income = state.getBoolean("income");
            isTransfer = state.getBoolean("isTransfer");
            originalCategory = state.getString("originalCategory", "");
            originalPhoto = state.getString("originalPhoto");
            amount.input.setText(state.getString("amount", ""));
            title.input.setText(state.getString("title", ""));
            store.input.setText(state.getString("store", ""));
            notes.input.setText(state.getString("notes", ""));
            expenseCategory = state.getString("expenseCategory", state.getString("category", ""));
            incomeAmount.input.setText(state.getString("incomeAmount", ""));
            incomeTitle.input.setText(state.getString("incomeTitle", ""));
            incomeSource.input.setText(state.getString("incomeSource", ""));
            incomeNotes.input.setText(state.getString("incomeNotes", ""));
            incomeCategory = state.getString("incomeCategory", "");
            location = TransactionLocation.from(state);
            selectedWalletId = state.getLong("walletId", selectedWalletId);
            manualWalletSelected = state.getBoolean("manualWalletSelected", id != -1);
            autoRoutedWallet = state.getBoolean("autoRoutedWallet", false);
            date.setTimeInMillis(state.getLong("date"));
            dateDraft.setTimeInMillis(state.getLong("dateDraft"));
            photoPath = state.getString("photo");
            receiptTotal = state.getLong("receiptTotal");
            receiptScanFailed = state.getBoolean("receiptScanFailed");
            String pending = state.getString("pending");
            if (pending != null) pendingFile = new File(pending);
            page = state.getString("page", "form");
            if (state.getBoolean("exampleUsed") && example != null) example.setVisibility(View.GONE);
            updateTypeSelection();
        } else if (existing == null) {
            if (!income) applyCategoryAutoRoute();
            updateTypeSelection();
        } else {
            updateTypeSelection();
        }
        if (findWallet(selectedWalletId) == null && !wallets.isEmpty()) {
            selectedWalletId = wallets.get(0).id;
            autoRoutedWallet = false;
        }
        updateAutoRouteHints();
        if (income && "details".equals(page)) {
            page = "form";
        }
        switch (page) {
            case "category": showCategories(); break;
            case "date": showDate(); break;
            case "details": showDetails(); break;
            default: showForm();
        }
        if (!income && state != null && photoPath != null && photoPath.equals(state.getString("ocrPhoto"))) {
            scanReceipt(photoPath);
        }
        if (state == null && existing == null && !income && getIntent().getBooleanExtra(EXTRA_OPEN_RECEIPT, false)) {
            chooseReceiptPhoto();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (form == null) return;
        state.putBoolean("loaded", true);
        state.putBoolean("income", income);
        state.putBoolean("isTransfer", isTransfer);
        state.putString("originalCategory", originalCategory);
        state.putString("originalPhoto", originalPhoto);
        state.putString("amount", amount.value());
        state.putString("title", title.value());
        state.putString("store", store.value());
        state.putString("notes", notes.value());
        state.putString("expenseCategory", expenseCategory);
        state.putString("incomeAmount", incomeAmount.value());
        state.putString("incomeTitle", incomeTitle.value());
        state.putString("incomeSource", incomeSource.value());
        state.putString("incomeNotes", incomeNotes.value());
        state.putString("incomeCategory", incomeCategory);
        state.putAll(location.toBundle());
        state.putLong("walletId", selectedWalletId);
        state.putBoolean("manualWalletSelected", manualWalletSelected);
        state.putBoolean("autoRoutedWallet", autoRoutedWallet);
        state.putLong("date", date.getTimeInMillis());
        state.putLong("dateDraft", dateDraft.getTimeInMillis());
        state.putString("photo", photoPath);
        state.putString("ocrPhoto", ocrPhotoPath);
        state.putLong("receiptTotal", receiptTotal);
        state.putBoolean("receiptScanFailed", receiptScanFailed);
        state.putString("page", page);
        state.putBoolean("exampleUsed", example == null || example.getVisibility() == View.GONE);
        if (pendingFile != null) state.putString("pending", pendingFile.getAbsolutePath());
    }

    @Override
    protected void onDestroy() {
        cancelReceiptScan();
        receiptExecutor.shutdownNow();
        if (isFinishing() && !saving) replacePhoto(originalPhoto);
        super.onDestroy();
    }

    private void buildForm(boolean isEdit, Transaction existing) {
        form = new CashScreen(this, headerTitleFor(isEdit, income), this::back);

        TextView typeLabel = form.text("Jenis transaksi", 12, form.muted, true);
        form.body.addView(typeLabel);
        form.space(form.body, 4);
        addTransactionTypeToggle(form, typeLabel);
        form.space(form.body, 14);

        expenseContainer = buildExpenseSection();
        incomeContainer = buildIncomeSection(isEdit);
        form.body.addView(expenseContainer, form.size(MATCH, WRAP));
        form.body.addView(incomeContainer, form.size(MATCH, WRAP));

        if (!isEdit) {
            example = form.addHeaderAction("Isi contoh", this::fillExample);
        }

        if (existing != null) {
            String resolvedTitle = existing.title != null && !existing.title.isEmpty()
                    ? existing.title
                    : (existing.notes != null && !existing.notes.isEmpty()
                            ? existing.notes
                            : Transaction.displayCategory(originalCategory));
            if (existing.income) {
                incomeAmount.input.setText(Long.toString(existing.amount));
                incomeTitle.input.setText(resolvedTitle);
                incomeSource.input.setText(existing.store == null ? "" : existing.store);
                incomeNotes.input.setText(existing.notes == null ? "" : existing.notes);
            } else {
                amount.input.setText(Long.toString(existing.amount));
                title.input.setText(resolvedTitle);
                store.input.setText(existing.store == null ? "" : existing.store);
                notes.input.setText(existing.notes == null ? "" : existing.notes);
            }
        } else if (!isEdit) {
            Intent input = getIntent();
            long preAmount = input.hasExtra(EXTRA_AMOUNT) ? input.getLongExtra(EXTRA_AMOUNT, 0) : 0;
            String preTitle = input.getStringExtra(EXTRA_TITLE);
            String suggestedCategory = input.getStringExtra(EXTRA_CATEGORY);
            String preNotes = input.getStringExtra(EXTRA_NOTES);
            if (income) {
                if (preAmount > 0) incomeAmount.amount(preAmount);
                if (preTitle != null) incomeTitle.input.setText(preTitle);
                if (suggestedCategory != null && !suggestedCategory.isEmpty()) {
                    incomeCategory = suggestedCategory;
                }
                if (preNotes != null) incomeNotes.input.setText(preNotes);
            } else {
                if (preAmount > 0) amount.amount(preAmount);
                if (preTitle != null) title.input.setText(preTitle);
                if (suggestedCategory != null && !suggestedCategory.isEmpty()) {
                    expenseCategory = suggestedCategory;
                }
                if (preNotes != null) notes.input.setText(preNotes);
            }
        }
    }

    private LinearLayout buildExpenseSection() {
        LinearLayout section = form.column();
        amount = form.currency("Jumlah pengeluaran", "Masukkan jumlah dalam rupiah");
        title = form.field("Judul transaksi", "Contoh: Makan siang", "", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 16);
        store = form.field("Toko (opsional)", "Nama toko", "", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 16);
        notes = form.field("Catatan (opsional)", "Tambahkan catatan", "", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 16);

        section.addView(amount.group);
        formReceiptStatus = addReceiptStatus(form, section);
        form.space(section, 8);
        section.addView(title.group);
        form.space(section, 14);

        categoryLabel = form.text("Kategori", 12, form.muted, true);
        section.addView(categoryLabel);
        categoryButton = picker(form, "Pilih kategori", R.drawable.ic_cash_categories, this::showCategories);
        section.addView(categoryButton);
        categoryHelp = form.text("Pilih kategori pengeluaran", 12, form.muted, true);
        categoryHelp.setPadding(0, form.dp(3), 0, 0);
        categoryHelp.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        section.addView(categoryHelp);
        formAutoRouteHint = form.text("", 12, form.vibrant, true);
        formAutoRouteHint.setPadding(0, form.dp(3), 0, 0);
        formAutoRouteHint.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        formAutoRouteHint.setVisibility(View.GONE);
        section.addView(formAutoRouteHint, form.size(MATCH, WRAP));

        form.space(section, 8);
        section.addView(form.text("Tanggal", 12, form.muted, true));
        LinearLayout dateButton = picker(form, "", R.drawable.ic_cash_calendar, () -> {
            dateDraft.setTimeInMillis(date.getTimeInMillis());
            showDate();
        });
        dateLabel = (TextView) dateButton.getChildAt(1);
        section.addView(dateButton);
        section.addView(form.text("Gunakan tanggal transaksi", 12, form.muted, true));
        form.space(section, 8);
        section.addView(store.group);
        form.space(section, 8);
        section.addView(notes.group);
        form.space(section, 10);

        LinearLayout locationRow = form.row("Lokasi transaksi", "Opsional · pilih atau lewati",
                R.drawable.ic_cash_map, this::editLocation);
        locationRow.setMinimumHeight(form.dp(48));
        locationLabel = (TextView) ((LinearLayout) locationRow.getChildAt(1)).getChildAt(1);
        section.addView(locationRow);

        MaterialButton next = form.button("Lanjut", true, () -> {
            if (validateExpense() > 0) showDetails();
        });
        LinearLayout.LayoutParams nextParams = form.size(MATCH, WRAP);
        nextParams.topMargin = form.dp(24);
        nextParams.bottomMargin = form.dp(24);
        section.addView(next, nextParams);
        return section;
    }

    private LinearLayout buildIncomeSection(boolean isEdit) {
        LinearLayout section = form.column();

        incomeAmount = form.currency("Jumlah pemasukan", "Masukkan nominal uang masuk");
        incomeAmount.input.setTextColor(form.incomeText);

        incomeTitle = form.field("Judul pemasukan", "Contoh: Gaji bulan Desember", "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 16);
        incomeSource = form.field("Sumber / Pengirim (opsional)", "Contoh: PT Maju Jaya, Klien, Orang tua", "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 16);
        incomeNotes = form.field("Catatan (opsional)", "Contoh: Transfer gaji bulanan atau bonus proyek", "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 16);

        section.addView(incomeAmount.group);
        form.space(section, 8);
        section.addView(incomeTitle.group);
        form.space(section, 14);

        incomeCategoryLabel = form.text("Kategori pemasukan", 12, form.muted, true);
        section.addView(incomeCategoryLabel);
        incomeCategoryButton = picker(form, "Pilih kategori pemasukan", R.drawable.ic_cash_money, this::showCategories);
        section.addView(incomeCategoryButton);
        incomeCategoryHelp = form.text("Pilih kategori sumber pemasukan", 12, form.muted, true);
        incomeCategoryHelp.setPadding(0, form.dp(3), 0, 0);
        incomeCategoryHelp.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        section.addView(incomeCategoryHelp);

        form.space(section, 14);
        TextView walletLabel = form.text("Masuk ke kantong", 12, form.muted, true);
        section.addView(walletLabel);
        form.space(section, 4);
        LinearLayout walletRow = form.row("Pilih kantong", "", R.drawable.ic_cash_wallet, () -> {
            if (wallets.isEmpty()) {
                Toast.makeText(this, "Belum ada kantong tersedia", Toast.LENGTH_SHORT).show();
                return;
            }
            form.showWalletPickerSheet("Masuk ke kantong", wallets, selectedWalletId, picked -> {
                selectedWalletId = picked.id;
                manualWalletSelected = true;
                autoRoutedWallet = false;
                updateIncomeWalletRow();
            });
        });
        walletRow.setId(View.generateViewId());
        walletLabel.setLabelFor(walletRow.getId());
        incomeWalletIcon = (ImageView) walletRow.getChildAt(0);
        LinearLayout walletLabels = (LinearLayout) walletRow.getChildAt(1);
        incomeWalletTitle = (TextView) walletLabels.getChildAt(0);
        incomeWalletDetail = (TextView) walletLabels.getChildAt(1);
        section.addView(walletRow, form.size(MATCH, WRAP));

        form.space(section, 14);
        section.addView(form.text("Tanggal diterima", 12, form.muted, true));
        LinearLayout incomeDateButton = picker(form, "", R.drawable.ic_cash_calendar, () -> {
            dateDraft.setTimeInMillis(date.getTimeInMillis());
            showDate();
        });
        incomeDateLabel = (TextView) incomeDateButton.getChildAt(1);
        section.addView(incomeDateButton);
        section.addView(form.text("Gunakan tanggal pemasukan diterima", 12, form.muted, true));

        form.space(section, 12);
        section.addView(incomeSource.group);
        form.space(section, 8);
        section.addView(incomeNotes.group);
        form.space(section, 12);

        section.addView(form.row("Bukti transfer", "Opsional · kamera atau galeri",
                R.drawable.ic_cash_receipt, this::chooseReceiptPhoto), form.size(MATCH, WRAP));
        incomeProofView = new ImageView(this);
        incomeProofView.setAdjustViewBounds(true);
        incomeProofView.setMaxHeight(form.dp(220));
        incomeProofView.setContentDescription("Bukti transfer");
        LinearLayout.LayoutParams proofParams = form.size(MATCH, WRAP);
        proofParams.topMargin = form.dp(8);
        section.addView(incomeProofView, proofParams);

        incomeRemoveProofButton = form.softPillButton(
                "Hapus lampiran",
                form.pillNeutral,
                form.ink,
                this::removeIncomeProof);
        LinearLayout.LayoutParams removeParams = form.size(MATCH, WRAP);
        removeParams.topMargin = form.dp(8);
        incomeRemoveProofButton.setVisibility(View.GONE);
        section.addView(incomeRemoveProofButton, removeParams);

        LinearLayout actions = form.column();
        actions.addView(
                form.button(isEdit ? "Simpan perubahan" : "Simpan pemasukan", true, this::save),
                form.size(MATCH, WRAP));
        if (isEdit) {
            form.space(actions, 8);
            MaterialButton delete = form.softPillButton(
                    "Hapus",
                    form.dangerBg,
                    form.dangerText,
                    () -> form.showConfirmSheet(
                            "Hapus pemasukan?",
                            "Data pemasukan dan bukti transfer akan dihapus permanen.",
                            "Hapus",
                            true,
                            this::delete));
            actions.addView(delete, form.size(MATCH, WRAP));
        }
        LinearLayout.LayoutParams actionParams = form.size(MATCH, WRAP);
        actionParams.topMargin = form.dp(24);
        actionParams.bottomMargin = form.dp(24);
        section.addView(actions, actionParams);
        return section;
    }

    private String headerTitleFor(boolean isEdit, boolean isIncome) {
        if (isEdit) {
            return isIncome ? "Edit pemasukan" : "Edit pengeluaran";
        }
        return isIncome ? "Tambah pemasukan" : "Tambah pengeluaran";
    }

    private void addTransactionTypeToggle(CashScreen screen, TextView label) {
        typeGroup = new MaterialButtonToggleGroup(this);
        typeGroup.setId(View.generateViewId());
        label.setLabelFor(typeGroup.getId());
        typeGroup.setSingleSelection(true);
        typeGroup.setSelectionRequired(true);
        ColorStateList fill = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}}, new int[]{screen.mint, screen.surface});
        expenseButton = screen.button("Pengeluaran", false, () -> {});
        incomeButton = screen.button("Pemasukan", false, () -> {});
        for (MaterialButton button : new MaterialButton[]{expenseButton, incomeButton}) {
            button.setId(View.generateViewId());
            button.setBackgroundTintList(fill);
            button.setStrokeColor(ColorStateList.valueOf(screen.outline));
            button.setStrokeWidth(screen.dp(1));
            typeGroup.addView(button, new LinearLayout.LayoutParams(0, WRAP, 1f));
        }
        typeGroup.check(income ? incomeButton.getId() : expenseButton.getId());
        typeGroup.addOnButtonCheckedListener((buttons, checkedId, checked) -> {
            if (!checked) return;
            boolean nextIncome = checkedId == incomeButton.getId();
            if (nextIncome != income) {
                carryOverAmountIfEmpty(income, nextIncome);
                income = nextIncome;
                if (!income) {
                    applyCategoryAutoRoute();
                } else {
                    autoRoutedWallet = false;
                }
                updateTypeSelection();
            }
        });
        screen.body.addView(typeGroup, screen.size(MATCH, WRAP));
    }

    private void carryOverAmountIfEmpty(boolean fromIncome, boolean toIncome) {
        if (amount == null || incomeAmount == null) return;
        CashScreen.Field source = fromIncome ? incomeAmount : amount;
        CashScreen.Field target = toIncome ? incomeAmount : amount;
        String sourceDigits = CashScreen.digits(source.value());
        String targetDigits = CashScreen.digits(target.value());
        if (!sourceDigits.isEmpty() && targetDigits.isEmpty()) {
            target.input.setText(sourceDigits);
        }
    }

    private void updateTypeSelection() {
        if (typeGroup != null) {
            int expectedId = income ? incomeButton.getId() : expenseButton.getId();
            if (typeGroup.getCheckedButtonId() != expectedId) {
                typeGroup.check(expectedId);
            }
        }
        if (form != null) {
            form.setTitle(headerTitleFor(id != -1, income));
        }
        if (expenseContainer != null) {
            expenseContainer.setVisibility(income ? View.GONE : View.VISIBLE);
        }
        if (incomeContainer != null) {
            incomeContainer.setVisibility(income ? View.VISIBLE : View.GONE);
        }
        updateIncomeWalletRow();
        updateCategoryPickerUi();
        if (income) {
            showPhoto(incomeProofView);
            updateIncomeRemoveProofVisibility();
        } else {
            showReceiptStatus(formReceiptStatus, false);
        }
    }

    private void updateCategoryPickerUi() {
        if (categoryButton != null) {
            ImageView icon = (ImageView) categoryButton.getChildAt(0);
            TextView label = (TextView) categoryButton.getChildAt(1);
            icon.setImageResource(expenseCategory.isEmpty()
                    ? R.drawable.ic_cash_categories
                    : CashScreen.categoryIcon(expenseCategory));
            label.setText(expenseCategory.isEmpty() ? "Pilih kategori" : expenseCategory);
        }
        if (incomeCategoryButton != null) {
            ImageView icon = (ImageView) incomeCategoryButton.getChildAt(0);
            TextView label = (TextView) incomeCategoryButton.getChildAt(1);
            icon.setImageResource(incomeCategory.isEmpty()
                    ? R.drawable.ic_cash_money
                    : CashScreen.categoryIcon(incomeCategory));
            label.setText(incomeCategory.isEmpty() ? "Pilih kategori pemasukan" : incomeCategory);
        }
    }

    private void updateIncomeWalletRow() {
        if (incomeWalletTitle == null) return;
        Wallet active = findWallet(selectedWalletId);
        if (active == null && !wallets.isEmpty()) {
            active = wallets.get(0);
            selectedWalletId = active.id;
        }
        if (active != null) {
            if (incomeWalletIcon != null) {
                incomeWalletIcon.setImageResource(CashScreen.walletIcon(active));
            }
            incomeWalletTitle.setText(active.name);
            if (incomeWalletDetail != null) {
                incomeWalletDetail.setText("Saldo · " + Transaction.rupiah(active.balance));
                incomeWalletDetail.setVisibility(View.VISIBLE);
            }
        } else {
            if (incomeWalletIcon != null) {
                incomeWalletIcon.setImageResource(R.drawable.ic_cash_wallet);
            }
            incomeWalletTitle.setText("Pilih kantong");
            if (incomeWalletDetail != null) {
                incomeWalletDetail.setText("Belum ada kantong aktif");
                incomeWalletDetail.setVisibility(View.VISIBLE);
            }
        }
    }

    private void updateIncomeRemoveProofVisibility() {
        if (incomeRemoveProofButton == null) return;
        boolean hasPhoto = photoPath != null && new File(photoPath).exists();
        incomeRemoveProofButton.setVisibility(hasPhoto ? View.VISIBLE : View.GONE);
    }

    private void removeIncomeProof() {
        replacePhoto(null);
        receiptTotal = 0;
        receiptScanFailed = false;
        showPhoto(incomeProofView);
        updateIncomeRemoveProofVisibility();
    }

    private LinearLayout picker(CashScreen screen, String value, int icon, Runnable action) {
        LinearLayout row = screen.horizontal();
        row.setMinimumHeight(screen.dp(48));
        row.setPadding(screen.dp(12), 0, screen.dp(12), 0);
        row.setBackground(screen.clickable(screen.surface, 8, CashScreen.FIELD_OUTLINE));
        row.setOnClickListener(v -> action.run());
        row.setFocusable(true);
        row.addView(screen.icon(icon), screen.size(22, 22));
        TextView label = screen.text(value, 16, screen.ink, false);
        label.setPadding(screen.dp(10), 0, screen.dp(8), 0);
        row.addView(label, new LinearLayout.LayoutParams(0, WRAP, 1f));
        ImageView arrow = screen.icon(R.drawable.ic_cash_chevron);
        arrow.setRotation(90);
        row.addView(arrow, screen.size(20, 20));
        return row;
    }

    private void showForm() {
        page = "form";
        updateCategoryPickerUi();
        String formattedDate = visibleDate.format(date.getTime());
        if (dateLabel != null) dateLabel.setText(formattedDate);
        if (incomeDateLabel != null) incomeDateLabel.setText(formattedDate);
        updateLocationLabels();
        updateAutoRouteHints();
        updateIncomeWalletRow();
        setContentView(form.root);
        if (income) {
            showPhoto(incomeProofView);
            updateIncomeRemoveProofVisibility();
        } else {
            showReceiptStatus(formReceiptStatus, false);
        }
        form.root.requestFocus();
    }

    private void showCategories() {
        hideKeyboard();
        page = "category";
        String screenTitle = income ? "Pilih kategori pemasukan" : "Pilih kategori pengeluaran";
        String rowSubtitle = income ? "Kategori pemasukan" : "Kategori pengeluaran";
        String[] options = Transaction.categoriesFor(income);
        CashScreen screen = new CashScreen(this, screenTitle, this::back);
        screen.space(screen.body, 10);
        for (String value : options) {
            screen.body.addView(screen.row(value, rowSubtitle, CashScreen.categoryIcon(value), () -> {
                if (income) {
                    incomeCategory = value;
                    setIncomeCategoryError(false);
                } else {
                    expenseCategory = value;
                    setExpenseCategoryError(false);
                    applyCategoryAutoRoute();
                }
                showForm();
            }), screen.size(MATCH, WRAP));
            screen.space(screen.body, 5);
        }
        setContentView(screen.root);
    }

    private void showDate() {
        hideKeyboard();
        page = "date";
        CashScreen screen = new CashScreen(this, "Pilih tanggal", this::back);
        screen.body.addView(screen.text(
                income ? "Gunakan tanggal ketika pemasukan diterima." : "Gunakan tanggal ketika transaksi terjadi.",
                14, screen.muted, false));
        screen.space(screen.body, 32);

        LinearLayout month = screen.horizontal();
        String label = new SimpleDateFormat("MMMM yyyy", MainActivity.INDONESIAN).format(dateDraft.getTime());
        month.addView(screen.text(label, 20, screen.ink, true), new LinearLayout.LayoutParams(0, WRAP, 1f));
        addMonthButton(screen, month, "‹", "Bulan sebelumnya", -1);
        addMonthButton(screen, month, "›", "Bulan berikutnya", 1);
        screen.body.addView(month);
        screen.space(screen.body, 8);

        LinearLayout weekday = screen.horizontal();
        for (String value : new String[]{"Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min"}) {
            TextView day = screen.text(value, 12, screen.muted, true);
            day.setGravity(Gravity.CENTER);
            weekday.addView(day, new LinearLayout.LayoutParams(0, screen.dp(36), 1f));
        }
        screen.body.addView(weekday);
        Calendar first = (Calendar) dateDraft.clone();
        first.set(Calendar.DAY_OF_MONTH, 1);
        int offset = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        int days = first.getActualMaximum(Calendar.DAY_OF_MONTH);
        for (int cell = 0; cell < offset + days; ) {
            LinearLayout week = screen.horizontal();
            for (int column = 0; column < 7; column++, cell++) {
                final int dayNumber = cell - offset + 1;
                TextView day = screen.text("", 14, screen.ink, true);
                day.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, screen.dp(48), 1f);
                params.setMargins(screen.dp(1), 0, screen.dp(1), screen.dp(4));
                week.addView(day, params);
                if (dayNumber < 1 || dayNumber > days) continue;
                boolean selected = dayNumber == dateDraft.get(Calendar.DAY_OF_MONTH);
                day.setText(String.valueOf(dayNumber));
                day.setBackground(screen.clickable(selected ? screen.mint : screen.surface, 8, 0));
                day.setSelected(selected);
                day.setFocusable(true);
                day.setOnClickListener(view -> {
                    dateDraft.set(Calendar.DAY_OF_MONTH, dayNumber);
                    showDate();
                });
            }
            screen.body.addView(week);
        }
        screen.inlineFooter(screen.button("Gunakan tanggal", true, () -> {
            date.setTimeInMillis(dateDraft.getTimeInMillis());
            showForm();
        }), 20, 24);
        setContentView(screen.root);
    }

    private void addMonthButton(CashScreen screen, LinearLayout month, String label, String description, int delta) {
        MaterialButton button = screen.button(label, false, () -> {
            dateDraft.add(Calendar.MONTH, delta);
            showDate();
        });
        button.setContentDescription(description);
        button.setMinWidth(0);
        button.setPadding(0, 0, 0, 0);
        button.setTextSize(22);
        month.addView(button, screen.size(48, 48));
    }

    private void editLocation() {
        pickLocation.launch(new Intent(this, LocationPickerActivity.class).putExtras(location.toBundle()));
    }

    private void updateLocationLabels() {
        String label = !location.label.isEmpty() ? location.label : getString(
                location.hasPin() ? R.string.cash_map_pin_selected : R.string.cash_map_location_optional);
        if (locationLabel != null) locationLabel.setText(label);
        if (detailsLocationLabel != null) detailsLocationLabel.setText(label);
    }

    private void fillExample() {
        if (income) {
            incomeAmount.amount(5_000_000L);
            incomeTitle.input.setText("Gaji bulanan");
            incomeCategory = Transaction.INCOME_CATEGORIES[0];
            incomeSource.input.setText("PT Nusantara Digital");
            incomeNotes.input.setText("Transfer gaji bulanan");
            incomeAmount.error(null);
            incomeTitle.error(null);
            setIncomeCategoryError(false);
            updateCategoryPickerUi();
        } else {
            amount.amount(39000);
            title.input.setText("Makan siang");
            expenseCategory = Transaction.CATEGORIES[0];
            store.input.setText("Toko Harmoni");
            notes.input.setText("Roti dan susu");
            amount.error(null);
            title.error(null);
            setExpenseCategoryError(false);
            updateCategoryPickerUi();
            applyCategoryAutoRoute();
        }
        if (example != null) example.setVisibility(View.GONE);
    }

    private void showDetails() {
        hideKeyboard();
        page = "details";
        CashScreen screen = new CashScreen(this, "Detail transaksi", this::back);
        screen.body.addView(screen.text(title.value(), 24, screen.ink, true));
        screen.body.addView(screen.text(amount.value(), 20, screen.green, true));
        screen.space(screen.body, 20);
        TextView walletLabel = screen.text("Kantong", 14, screen.muted, true);
        screen.body.addView(walletLabel);
        screen.space(screen.body, 6);
        addWalletToggle(screen, walletLabel);
        detailsAutoRouteHint = screen.text("", 12, screen.vibrant, true);
        detailsAutoRouteHint.setPadding(0, screen.dp(4), 0, 0);
        detailsAutoRouteHint.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        detailsAutoRouteHint.setVisibility(View.GONE);
        screen.body.addView(detailsAutoRouteHint, screen.size(MATCH, WRAP));
        updateAutoRouteHints();
        screen.space(screen.body, 16);
        screen.body.addView(screen.row("Foto struk", "Opsional · kamera atau galeri",
                R.drawable.ic_cash_receipt, this::chooseReceiptPhoto), screen.size(MATCH, WRAP));
        receiptView = new ImageView(this);
        receiptView.setAdjustViewBounds(true);
        receiptView.setMaxHeight(screen.dp(220));
        receiptView.setContentDescription("Foto struk");
        screen.body.addView(receiptView, screen.size(MATCH, WRAP));
        detailsReceiptStatus = addReceiptStatus(screen, screen.body);
        showPhoto(receiptView);
        screen.space(screen.body, 12);
        LinearLayout locationRow = screen.row("Lokasi transaksi", "", R.drawable.ic_cash_map, this::editLocation);
        detailsLocationLabel = (TextView) ((LinearLayout) locationRow.getChildAt(1)).getChildAt(1);
        screen.body.addView(locationRow, screen.size(MATCH, WRAP));
        updateLocationLabels();
        LinearLayout actions = screen.column();
        actions.addView(screen.button("Simpan", true, this::save), screen.size(MATCH, WRAP));
        if (id != -1) {
            screen.space(actions, 8);
            MaterialButton delete = screen.softPillButton(
                    "Hapus",
                    screen.dangerBg,
                    screen.dangerText,
                    () -> screen.showConfirmSheet(
                            "Hapus transaksi?",
                            "Data transaksi dan foto struk akan dihapus permanen.",
                            "Hapus",
                            true,
                            this::delete));
            actions.addView(delete, screen.size(MATCH, WRAP));
        }
        screen.inlineFooter(actions, 24, 24);
        setContentView(screen.root);
        showReceiptStatus(detailsReceiptStatus, false);
    }

    private Wallet findWallet(long walletId) {
        for (Wallet wallet : wallets) {
            if (wallet.id == walletId) return wallet;
        }
        return null;
    }

    private Wallet findWalletByCategory(String targetCategory) {
        if (targetCategory == null || targetCategory.trim().isEmpty()) return null;
        String canonical = Transaction.displayCategory(targetCategory);
        for (Wallet wallet : wallets) {
            if (wallet.hasLinkedCategory()
                    && Transaction.displayCategory(wallet.linkedCategory).equals(canonical)) {
                return wallet;
            }
        }
        return null;
    }

    private void applyCategoryAutoRoute() {
        if (income || id != -1 || manualWalletSelected) {
            updateAutoRouteHints();
            return;
        }
        Wallet matched = findWalletByCategory(expenseCategory);
        if (matched != null) {
            selectedWalletId = matched.id;
            autoRoutedWallet = true;
        } else {
            selectedWalletId = wallets.isEmpty() ? -1 : wallets.get(0).id;
            autoRoutedWallet = false;
        }
        updateAutoRouteHints();
    }

    private void updateAutoRouteHints() {
        Wallet active = findWallet(selectedWalletId);
        String hintText = !income && autoRoutedWallet && active != null
                ? "Otomatis terhubung ke " + active.name
                : "";
        applyAutoRouteHint(formAutoRouteHint, hintText);
        applyAutoRouteHint(detailsAutoRouteHint, hintText);
    }

    private void applyAutoRouteHint(TextView view, String text) {
        if (view == null) return;
        if (text.isEmpty()) {
            view.setText("");
            view.setVisibility(View.GONE);
        } else {
            view.setText(text);
            view.setVisibility(View.VISIBLE);
        }
    }

    private void addWalletToggle(CashScreen screen, TextView label) {
        Wallet active = findWallet(selectedWalletId);
        if (active == null && !wallets.isEmpty()) {
            active = wallets.get(0);
            selectedWalletId = active.id;
        }
        String walletTitle = active != null ? active.name : "Pilih kantong";
        String walletBalance = active != null ? "Saldo · " + Transaction.rupiah(active.balance) : "";
        int walletIconRes = active != null ? CashScreen.walletIcon(active) : R.drawable.ic_cash_wallet;

        final ImageView[] iconHolder = new ImageView[1];
        final TextView[] titleHolder = new TextView[1];
        final TextView[] detailHolder = new TextView[1];

        LinearLayout row = screen.row(walletTitle, walletBalance, walletIconRes, () -> {
            if (wallets.isEmpty()) return;
            screen.showWalletPickerSheet("Pilih kantong", wallets, selectedWalletId, picked -> {
                selectedWalletId = picked.id;
                manualWalletSelected = true;
                autoRoutedWallet = false;
                updateAutoRouteHints();
                if (iconHolder[0] != null) iconHolder[0].setImageResource(CashScreen.walletIcon(picked));
                if (titleHolder[0] != null) titleHolder[0].setText(picked.name);
                if (detailHolder[0] != null) {
                    detailHolder[0].setText("Saldo · " + Transaction.rupiah(picked.balance));
                    detailHolder[0].setVisibility(View.VISIBLE);
                }
            });
        });
        row.setId(View.generateViewId());
        label.setLabelFor(row.getId());
        iconHolder[0] = (ImageView) row.getChildAt(0);
        LinearLayout labels = (LinearLayout) row.getChildAt(1);
        titleHolder[0] = (TextView) labels.getChildAt(0);
        detailHolder[0] = (TextView) labels.getChildAt(1);
        screen.body.addView(row, screen.size(MATCH, WRAP));
    }

    private void chooseReceiptPhoto() {
        DialogReceiptSourceBinding dialogBinding = DialogReceiptSourceBinding.inflate(getLayoutInflater());
        if (income) {
            dialogBinding.tvDialogTitle.setText("Bukti Transfer");
            dialogBinding.tvDialogSubtitle.setText("Pilih foto bukti transfer atau tangkapan layar mutasi.");
            dialogBinding.tvCameraDesc.setText("Ambil foto bukti transfer sekarang");
            dialogBinding.tvGalleryDesc.setText("Pilih foto atau tangkapan layar dari galeri");
        }
        BottomSheetDialog sheet = CashScreen.createBottomSheet(this, dialogBinding.getRoot());
        dialogBinding.optionCamera.setOnClickListener(v -> {
            sheet.dismiss();
            openCamera();
        });
        dialogBinding.optionGallery.setOnClickListener(v -> {
            sheet.dismiss();
            pickImage.launch("image/*");
        });
        dialogBinding.btnCancel.setOnClickListener(v -> sheet.dismiss());
        sheet.show();
    }

    private void setExpenseCategoryError(boolean invalid) {
        categoryLabel.setTextColor(invalid ? CashScreen.ERROR : form.muted);
        categoryHelp.setTextColor(invalid ? CashScreen.ERROR : form.muted);
        categoryHelp.setText(invalid ? "Pilih satu kategori" : "Pilih kategori pengeluaran");
        categoryButton.setBackground(form.clickable(form.surface, 8,
                invalid ? CashScreen.ERROR : CashScreen.FIELD_OUTLINE));
    }

    private void setIncomeCategoryError(boolean invalid) {
        incomeCategoryLabel.setTextColor(invalid ? CashScreen.ERROR : form.muted);
        incomeCategoryHelp.setTextColor(invalid ? CashScreen.ERROR : form.muted);
        incomeCategoryHelp.setText(invalid ? "Pilih satu kategori pemasukan" : "Pilih kategori sumber pemasukan");
        incomeCategoryButton.setBackground(form.clickable(form.surface, 8,
                invalid ? CashScreen.ERROR : CashScreen.FIELD_OUTLINE));
    }

    private long validateExpense() {
        long value = parsePositiveAmount(amount);
        boolean titleMissing = title.value().isEmpty();
        title.error(titleMissing ? "Masukkan judul transaksi" : null);
        setExpenseCategoryError(expenseCategory.isEmpty());
        return value > 0 && !titleMissing && !expenseCategory.isEmpty() ? value : 0;
    }

    private long validateIncome() {
        long value = parsePositiveAmount(incomeAmount);
        boolean titleMissing = incomeTitle.value().isEmpty();
        incomeTitle.error(titleMissing ? "Masukkan judul pemasukan" : null);
        setIncomeCategoryError(incomeCategory.isEmpty());
        return value > 0 && !titleMissing && !incomeCategory.isEmpty() ? value : 0;
    }

    private long parsePositiveAmount(CashScreen.Field field) {
        long value = 0;
        String error = null;
        String digits = CashScreen.digits(field.value());
        try {
            if (!digits.isEmpty()) value = Long.parseLong(digits);
            if (value <= 0) error = getString(R.string.cash_amount_positive);
        } catch (NumberFormatException e) {
            error = "Angka tidak valid";
        }
        field.error(error);
        return error == null ? value : 0;
    }

    private void save() {
        if (saving) return;
        long value = income ? validateIncome() : validateExpense();
        if (value == 0) {
            if (!"form".equals(page)) showForm();
            return;
        }
        Wallet wallet = findWallet(selectedWalletId);
        if (wallet == null && !wallets.isEmpty()) wallet = wallets.get(0);
        String activeCategory = income ? incomeCategory : expenseCategory;
        Transaction t = new Transaction();
        t.id = id;
        t.userId = userId;
        t.walletId = wallet != null ? wallet.id : 1;
        t.isTransfer = isTransfer;
        t.date = storedDate.format(date.getTime());
        t.amount = value;
        t.income = income;
        t.category = activeCategory.equals(Transaction.displayCategory(originalCategory))
                ? originalCategory : activeCategory;
        t.method = wallet != null ? Wallet.legacyMethod(wallet.type) : "Cash";
        if (income) {
            t.title = incomeTitle.value();
            t.store = incomeSource.value();
            t.notes = incomeNotes.value();
            t.location = id != -1 ? location.label : "";
            t.latitude = id != -1 ? location.latitude : null;
            t.longitude = id != -1 ? location.longitude : null;
        } else {
            t.title = title.value();
            t.store = store.value();
            t.notes = notes.value();
            t.location = location.label;
            t.latitude = location.latitude;
            t.longitude = location.longitude;
        }
        t.photoPath = photoPath;

        saving = true;
        final boolean isNew = id == -1;
        final String prevOriginalPhoto = originalPhoto;
        final String savedPhoto = photoPath;
        final boolean savedIncome = income;
        AppExecutors.diskIO(() -> {
            boolean ok = isNew ? db.insert(t) != -1 : db.update(t) == 1;
            if (ok && prevOriginalPhoto != null && !prevOriginalPhoto.equals(savedPhoto)) {
                new File(prevOriginalPhoto).delete();
            }
            AppExecutors.mainThread(() -> {
                saving = false;
                if (isFinishing() || isDestroyed()) return;
                if (!ok) {
                    Toast.makeText(this, "Transaksi gagal disimpan", Toast.LENGTH_SHORT).show();
                    return;
                }
                originalPhoto = savedPhoto;
                if (isNew) setResult(RESULT_OK, new Intent().putExtra(EXTRA_INCOME, savedIncome));
                else Toast.makeText(this, "Perubahan tersimpan", Toast.LENGTH_SHORT).show();
                finish();
            });
        });
    }

    private void delete() {
        if (saving) return;
        saving = true;
        final long deleteId = id;
        final String activeUser = userId;
        final String photoToDelete = originalPhoto;
        AppExecutors.diskIO(() -> {
            boolean ok = db.delete(activeUser, deleteId) == 1;
            if (ok && photoToDelete != null) {
                new File(photoToDelete).delete();
            }
            AppExecutors.mainThread(() -> {
                saving = false;
                if (isFinishing() || isDestroyed()) return;
                if (!ok) {
                    Toast.makeText(this, "Transaksi gagal dihapus", Toast.LENGTH_SHORT).show();
                    return;
                }
                finish();
            });
        });
    }

    private void replacePhoto(String replacement) {
        if (!Objects.equals(photoPath, replacement)) cancelReceiptScan();
        if (photoPath != null && !photoPath.equals(originalPhoto) && !photoPath.equals(replacement)) {
            new File(photoPath).delete();
        }
        photoPath = replacement;
    }

    private void back() {
        if (form == null || page.equals("form")) finish();
        else showForm();
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus != null) getSystemService(InputMethodManager.class)
                .hideSoftInputFromWindow(focus.getWindowToken(), 0);
    }

    private File newImageFile() throws IOException {
        File dir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        return File.createTempFile(income ? "bukti_" : "struk_", ".jpg", dir);
    }

    private void openCamera() {
        try {
            pendingFile = newImageFile();
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", pendingFile);
            takePicture.launch(uri);
        } catch (IOException | ActivityNotFoundException e) {
            if (pendingFile != null) {
                pendingFile.delete();
                pendingFile = null;
            }
            Toast.makeText(this, "Gagal membuka kamera", Toast.LENGTH_SHORT).show();
        }
    }

    private void scanReceipt(String path) {
        boolean fillAmount = amount.value().isEmpty();
        cancelReceiptScan();
        ocrPhotoPath = path;
        updateReceiptStatus(false);
        receiptTask = receiptExecutor.submit(() -> {
            Long total = null;
            try {
                total = ReceiptOcr.readTotal(getApplicationContext(), path);
            } catch (IOException | RuntimeException | LinkageError error) {
                Log.w("CashLens", "Receipt OCR failed", error);
            }
            if (!Thread.currentThread().isInterrupted()) {
                Long result = total;
                runOnUiThread(() -> applyReceiptTotal(path, result, fillAmount));
            }
        });
    }

    private void applyReceiptTotal(String path, Long total, boolean fillAmount) {
        if (isFinishing() || isDestroyed() || !path.equals(ocrPhotoPath)) return;
        ocrPhotoPath = null;
        receiptTask = null;
        receiptTotal = total == null ? 0 : total;
        receiptScanFailed = total == null;
        if (total != null && fillAmount && amount.value().isEmpty()) {
            amount.input.setText(Long.toString(total));
        }
        updateReceiptStatus(total != null);
    }

    private TextView addReceiptStatus(CashScreen screen, LinearLayout target) {
        TextView status = screen.text("", 12, screen.muted, true);
        status.setPadding(0, screen.dp(4), 0, 0);
        status.setCompoundDrawablePadding(screen.dp(6));
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        status.setVisibility(View.GONE);
        target.addView(status, screen.size(MATCH, WRAP));
        return status;
    }

    private void updateReceiptStatus(boolean animateSuccess) {
        showReceiptStatus(formReceiptStatus, animateSuccess);
        showReceiptStatus(detailsReceiptStatus, animateSuccess);
    }

    private void showReceiptStatus(TextView status, boolean animateSuccess) {
        if (status == null) return;
        status.animate().cancel();
        status.setAlpha(1f);
        status.setTranslationY(0f);
        boolean success = receiptTotal > 0;
        status.setCompoundDrawablesRelativeWithIntrinsicBounds(
                success ? R.drawable.ic_cash_receipt_check : 0, 0, 0, 0);
        status.setTextColor(success ? form.green : form.muted);
        if (ocrPhotoPath != null) {
            status.setText(R.string.cash_receipt_reading);
        } else if (success) {
            status.setText(getString(R.string.cash_receipt_total_read, Transaction.rupiah(receiptTotal)));
        } else if (receiptScanFailed) {
            status.setText(R.string.cash_receipt_total_not_found);
        } else {
            status.setText("");
            status.setVisibility(View.GONE);
            return;
        }
        status.setVisibility(View.VISIBLE);
        if (success && animateSuccess && status.isShown()
                && (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled())) {
            status.setAlpha(0f);
            status.setTranslationY(form.dp(4));
            status.animate().alpha(1f).translationY(0f).setDuration(220).start();
        }
    }

    private void cancelReceiptScan() {
        if (receiptTask != null) receiptTask.cancel(true);
        receiptTask = null;
        ocrPhotoPath = null;
    }

    private void copyFromUri(Uri uri) {
        File file = null;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("Image could not be opened");
            file = newImageFile();
            try (OutputStream out = new FileOutputStream(file)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
        } catch (IOException | SecurityException e) {
            if (file != null) file.delete();
            Toast.makeText(this, "Gagal memuat gambar", Toast.LENGTH_SHORT).show();
            return;
        }
        attachReceipt(file);
    }

    private void attachReceipt(File file) {
        replacePhoto(file.getAbsolutePath());
        receiptTotal = 0;
        receiptScanFailed = false;
        if (income) {
            showPhoto(incomeProofView);
            updateIncomeRemoveProofVisibility();
        } else {
            showPhoto(receiptView);
            scanReceipt(photoPath);
        }
    }

    private void showPhoto(ImageView target) {
        if (target == null) return;
        if (photoPath == null || !new File(photoPath).exists()) {
            target.setVisibility(View.GONE);
            return;
        }
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(photoPath, o);
        int sample = 1;
        while (o.outWidth / sample > 1600) sample *= 2;

        o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        Bitmap bmp = BitmapFactory.decodeFile(photoPath, o);
        if (bmp == null) {
            target.setVisibility(View.GONE);
            return;
        }

        try {
            ExifInterface exif = new ExifInterface(photoPath);
            int ori = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            int deg = ori == ExifInterface.ORIENTATION_ROTATE_90 ? 90
                    : ori == ExifInterface.ORIENTATION_ROTATE_180 ? 180
                    : ori == ExifInterface.ORIENTATION_ROTATE_270 ? 270 : 0;
            if (deg != 0) {
                Matrix m = new Matrix();
                m.postRotate(deg);
                bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
            }
        } catch (IOException ignored) {
        }

        target.setImageBitmap(bmp);
        target.setVisibility(View.VISIBLE);
    }
}
