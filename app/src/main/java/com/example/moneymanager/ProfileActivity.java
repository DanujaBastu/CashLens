package com.example.moneymanager;

import android.Manifest;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;

import static com.example.moneymanager.CashScreen.MATCH;
import static com.example.moneymanager.CashScreen.WRAP;

public class ProfileActivity extends AppCompatActivity {

    private final SimpleDateFormat birthFormat = new SimpleDateFormat("d MMMM yyyy", MainActivity.INDONESIAN);
    private CashScreen screen;
    private String userId;
    private boolean saving;

    private ImageView avatarImage;
    private TextView avatarInitials;
    private CashScreen.Field nameField;
    private TextView birthDateValue;
    private String selectedBirthDate = "";
    private CashScreen.Field phoneField;
    private MaterialButton saveButton;

    private TextView appLockHint;
    private SwitchMaterial switchDailyReminder;
    private TextView reminderHint;

    private final ActivityResultLauncher<PickVisualMediaRequest> pickAvatar =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), this::onAvatarPicked);

    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (isFinishing() || isDestroyed()) return;
                if (granted) {
                    DailyReminderWorker.schedule(this, userId);
                    if (switchDailyReminder != null) switchDailyReminder.setChecked(true);
                    if (reminderHint != null) reminderHint.setText(R.string.cash_reminder_enabled);
                    showSnack(getString(R.string.cash_reminder_enabled));
                } else {
                    DailyReminderWorker.cancel(this, userId);
                    if (switchDailyReminder != null) switchDailyReminder.setChecked(false);
                    if (reminderHint != null) reminderHint.setText(R.string.cash_reminder_permission_denied);
                    showSnack(getString(R.string.cash_reminder_permission_denied));
                }
            });

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        userId = SessionManager.getActiveUserId(this);
        if (userId == null) {
            openAuth();
            return;
        }
        screen = new CashScreen(this, "Profil & Pengaturan", this::finish, true);
        buildUi();
        setContentView(screen.root);
        screen.root.requestFocus();
        loadAvatar();
    }

    @Override
    protected void onResume() {
        super.onResume();
        userId = SessionManager.getActiveUserId(this);
        if (userId == null) {
            openAuth();
            return;
        }
        AppLockHelper.enforceLock(this, userId, screen.root);
    }

    private void buildUi() {
        boolean signedIn = SessionManager.isSignedIn();
        String existingName = SessionManager.getProfileName(this, userId);
        if (existingName.isEmpty() && !signedIn) {
            existingName = getString(R.string.cash_account_guest);
        }
        selectedBirthDate = SessionManager.getBirthDate(this, userId);
        String existingPhone = SessionManager.getPhone(this, userId);
        String email = SessionManager.getEmail();

        // Avatar Header Section
        LinearLayout avatarSection = screen.column();
        avatarSection.setGravity(Gravity.CENTER_HORIZONTAL);
        avatarSection.setPadding(0, screen.dp(6), 0, screen.dp(18));

        FrameLayout avatarWrapper = new FrameLayout(this);
        int wrapperSize = screen.dp(102);

        MaterialCardView avatarCard = new MaterialCardView(this);
        avatarCard.setRadius(screen.dp(44));
        avatarCard.setCardElevation(0f);
        avatarCard.setStrokeColor(screen.outline);
        avatarCard.setStrokeWidth(screen.dp(2));
        avatarCard.setCardBackgroundColor(screen.mint);
        avatarCard.setClickable(true);
        avatarCard.setFocusable(true);
        avatarCard.setContentDescription("Ubah foto profil");
        avatarCard.setOnClickListener(v -> openGalleryPicker());

        avatarInitials = screen.heading(initialsOf(existingName), 28);
        avatarInitials.setTextColor(screen.green);
        avatarInitials.setGravity(Gravity.CENTER);
        avatarCard.addView(avatarInitials, new FrameLayout.LayoutParams(MATCH, MATCH));

        avatarImage = new ImageView(this);
        avatarImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        avatarImage.setVisibility(View.GONE);
        avatarImage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        avatarCard.addView(avatarImage, new FrameLayout.LayoutParams(MATCH, MATCH));

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(screen.dp(88), screen.dp(88), Gravity.CENTER);
        avatarWrapper.addView(avatarCard, cardLp);

        ImageButton editAvatarBtn = new ImageButton(this);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setShape(GradientDrawable.OVAL);
        badgeBg.setColor(screen.green);
        badgeBg.setStroke(screen.dp(2), Color.WHITE);
        editAvatarBtn.setBackground(badgeBg);
        editAvatarBtn.setImageResource(R.drawable.ic_cash_edit);
        editAvatarBtn.setImageTintList(ColorStateList.valueOf(Color.WHITE));
        editAvatarBtn.setPadding(screen.dp(7), screen.dp(7), screen.dp(7), screen.dp(7));
        editAvatarBtn.setContentDescription("Pilih foto profil dari galeri");
        editAvatarBtn.setOnClickListener(v -> openGalleryPicker());

        FrameLayout editTouchTarget = new FrameLayout(this);
        editTouchTarget.setClickable(true);
        editTouchTarget.setFocusable(true);
        editTouchTarget.setContentDescription("Pilih foto profil dari galeri");
        editTouchTarget.setOnClickListener(v -> openGalleryPicker());
        editTouchTarget.addView(editAvatarBtn, new FrameLayout.LayoutParams(screen.dp(32), screen.dp(32), Gravity.CENTER));
        FrameLayout.LayoutParams badgeLp = new FrameLayout.LayoutParams(
                screen.dp(48), screen.dp(48), Gravity.BOTTOM | Gravity.END);
        avatarWrapper.addView(editTouchTarget, badgeLp);

        avatarSection.addView(avatarWrapper, new LinearLayout.LayoutParams(wrapperSize, wrapperSize));
        screen.space(avatarSection, 10);

        TextView statusPill = screen.text(
                signedIn ? "Akun Firebase Aktif" : "Mode Tamu (Offline)",
                12, signedIn ? screen.vibrant : screen.muted, true);
        statusPill.setPadding(screen.dp(12), screen.dp(5), screen.dp(12), screen.dp(5));
        statusPill.setBackground(screen.shape(signedIn ? screen.mint : screen.pillNeutral, 99, 0));
        avatarSection.addView(statusPill, screen.size(WRAP, WRAP));

        if (!signedIn) {
            screen.space(avatarSection, 10);
            MaterialButton signInBtn = screen.softPillButton(
                    getString(R.string.cash_account_sign_in),
                    screen.mint,
                    screen.green,
                    () -> startActivity(AuthActivity.intent(this, true, false)));
            avatarSection.addView(signInBtn, screen.size(WRAP, WRAP));
        }
        screen.body.addView(avatarSection, screen.size(MATCH, WRAP));

        // Card 1: Data Diri
        TextView dataHeading = screen.heading("Data Diri", 16);
        ViewCompat.setAccessibilityHeading(dataHeading, true);
        screen.body.addView(dataHeading, screen.size(MATCH, WRAP));
        screen.space(screen.body, 8);

        LinearLayout profileCard = screen.card();

        nameField = screen.field("Nama Lengkap", "Masukkan nama lengkap", "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 15);
        nameField.input.setText(existingName);
        profileCard.addView(nameField.group, screen.size(MATCH, WRAP));
        screen.space(profileCard, 12);

        CashScreen.Field emailField = screen.field("Email", "", "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, 15);
        emailField.input.setText(signedIn && !email.isEmpty() ? email : "Mode Tamu (tanpa email)");
        emailField.input.setEnabled(false);
        emailField.input.setFocusable(false);
        emailField.input.setTextColor(screen.muted);
        emailField.input.setBackground(screen.shape(screen.pillNeutral, 12, screen.outline));
        profileCard.addView(emailField.group, screen.size(MATCH, WRAP));
        screen.space(profileCard, 12);

        // Tanggal Lahir picker
        TextView birthLabel = screen.text("Tanggal Lahir", 12, screen.muted, true);
        birthLabel.setPadding(0, 0, 0, screen.dp(4));
        profileCard.addView(birthLabel, screen.size(MATCH, WRAP));

        LinearLayout birthRow = screen.horizontal();
        birthRow.setMinimumHeight(screen.dp(48));
        birthRow.setPadding(screen.dp(14), screen.dp(8), screen.dp(12), screen.dp(8));
        birthRow.setBackground(screen.clickable(screen.surface, 12, getColor(R.color.cash_flow_line)));
        birthRow.setClickable(true);
        birthRow.setFocusable(true);
        birthRow.setOnClickListener(v -> showBirthDatePicker());

        birthDateValue = screen.text(
                selectedBirthDate.isEmpty() ? "Pilih tanggal lahir" : selectedBirthDate,
                15, selectedBirthDate.isEmpty() ? screen.muted : screen.ink, false);
        birthRow.addView(birthDateValue, new LinearLayout.LayoutParams(0, WRAP, 1f));
        ImageView calIcon = screen.icon(R.drawable.ic_cash_calendar);
        calIcon.setColorFilter(screen.muted);
        birthRow.addView(calIcon, screen.size(20, 20));
        profileCard.addView(birthRow, screen.size(MATCH, WRAP));
        screen.space(profileCard, 12);

        phoneField = screen.field("Nomor HP (opsional)", "Contoh: 081234567890", "",
                InputType.TYPE_CLASS_PHONE, 15);
        phoneField.input.setText(existingPhone);
        profileCard.addView(phoneField.group, screen.size(MATCH, WRAP));
        screen.space(profileCard, 16);

        saveButton = screen.button("Simpan Perubahan", true, this::saveProfile);
        profileCard.addView(saveButton, screen.size(MATCH, WRAP));
        screen.body.addView(profileCard, screen.size(MATCH, WRAP));

        screen.space(screen.body, 22);

        // Card 2: Keamanan & Pengaturan
        TextView securityHeading = screen.heading(getString(R.string.cash_security_reminder_section), 16);
        ViewCompat.setAccessibilityHeading(securityHeading, true);
        screen.body.addView(securityHeading, screen.size(MATCH, WRAP));
        screen.space(screen.body, 8);

        LinearLayout securityCard = screen.card();

        if (signedIn && !email.isEmpty()) {
            LinearLayout changePassRow = screen.row(
                    "Ganti Kata Sandi",
                    "Perbarui kata sandi akun Firebase Anda",
                    R.drawable.ic_cash_account,
                    this::showChangePasswordSheet);
            securityCard.addView(changePassRow, screen.size(MATCH, WRAP));
            addDivider(securityCard);
        }

        // Biometric / PIN App Lock switch (reusing existing AppLockHelper logic)
        boolean biometricSupported = AppLockHelper.canAuthenticate(this);
        LinearLayout lockRow = screen.horizontal();
        lockRow.setMinimumHeight(screen.dp(56));
        LinearLayout lockLabels = screen.column();
        lockLabels.addView(screen.text(getString(R.string.cash_app_lock_title), 14, screen.ink, true));
        appLockHint = screen.text(
                getString(biometricSupported ? R.string.cash_app_lock_desc : R.string.cash_app_lock_unsupported),
                12, screen.muted, false);
        appLockHint.setPadding(0, screen.dp(2), screen.dp(10), 0);
        lockLabels.addView(appLockHint);
        lockRow.addView(lockLabels, new LinearLayout.LayoutParams(0, WRAP, 1f));

        SwitchMaterial switchAppLock = createStyledSwitch();
        switchAppLock.setContentDescription(getString(R.string.cash_app_lock_title));
        switchAppLock.setEnabled(biometricSupported);
        switchAppLock.setChecked(biometricSupported && AppLockHelper.isLockEnabled(this, userId));
        switchAppLock.setOnCheckedChangeListener((btn, checked) -> {
            AppLockHelper.setLockEnabled(this, userId, checked);
            appLockHint.setText(checked
                    ? "Kunci aplikasi aktif untuk sesi berikutnya."
                    : getString(R.string.cash_app_lock_desc));
        });
        lockRow.addView(switchAppLock, screen.size(WRAP, 48));
        securityCard.addView(lockRow, screen.size(MATCH, WRAP));

        addDivider(securityCard);

        // Daily Reminder (20:00) switch (reusing existing DailyReminderWorker logic)
        boolean reminderEnabled = DailyReminderWorker.isEnabled(this, userId);
        LinearLayout reminderRow = screen.horizontal();
        reminderRow.setMinimumHeight(screen.dp(56));
        LinearLayout reminderLabels = screen.column();
        reminderLabels.addView(screen.text(getString(R.string.cash_reminder_title), 14, screen.ink, true));
        reminderHint = screen.text(
                getString(reminderEnabled ? R.string.cash_reminder_enabled : R.string.cash_reminder_desc),
                12, screen.muted, false);
        reminderHint.setPadding(0, screen.dp(2), screen.dp(10), 0);
        reminderLabels.addView(reminderHint);
        reminderRow.addView(reminderLabels, new LinearLayout.LayoutParams(0, WRAP, 1f));

        switchDailyReminder = createStyledSwitch();
        switchDailyReminder.setContentDescription(getString(R.string.cash_reminder_title));
        switchDailyReminder.setChecked(reminderEnabled);
        switchDailyReminder.setOnCheckedChangeListener((btn, checked) -> {
            if (!btn.isPressed()) return;
            if (checked) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                        && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
                    btn.setChecked(false);
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
                } else {
                    DailyReminderWorker.schedule(this, userId);
                    reminderHint.setText(R.string.cash_reminder_enabled);
                }
            } else {
                DailyReminderWorker.cancel(this, userId);
                reminderHint.setText(R.string.cash_reminder_disabled);
            }
        });
        reminderRow.addView(switchDailyReminder, screen.size(WRAP, 48));
        securityCard.addView(reminderRow, screen.size(MATCH, WRAP));

        screen.body.addView(securityCard, screen.size(MATCH, WRAP));

        // Bottom Logout Button (Soft-Danger)
        MaterialButton logoutBtn = screen.softPillButton(
                getString(R.string.cash_account_logout),
                screen.dangerBg,
                screen.dangerText,
                () -> screen.showConfirmSheet(
                        "Keluar dari CashLens?",
                        signedIn
                                ? "Anda dapat masuk kembali kapan saja dengan akun email Anda."
                                : "Anda akan keluar dari sesi Mode Tamu ke halaman Masuk.",
                        getString(R.string.cash_account_logout),
                        true,
                        () -> {
                            SessionManager.logout(this);
                            openAuth();
                        }));
        screen.inlineFooter(logoutBtn, 24, 24);
    }

    private SwitchMaterial createStyledSwitch() {
        SwitchMaterial sw = new SwitchMaterial(this);
        sw.setMinHeight(screen.dp(48));
        sw.setMinWidth(screen.dp(48));
        sw.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        sw.setTrackTintList(getColorStateList(R.color.cash_switch_track));
        return sw;
    }

    private void addDivider(LinearLayout parent) {
        View div = new View(this);
        div.setBackgroundColor(screen.outline);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, screen.dp(1));
        lp.topMargin = screen.dp(12);
        lp.bottomMargin = screen.dp(12);
        parent.addView(div, lp);
    }

    private void openGalleryPicker() {
        pickAvatar.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build());
    }

    private void onAvatarPicked(Uri uri) {
        if (uri == null || userId == null) return;
        final String activeUser = userId;
        AppExecutors.diskIO(() -> {
            boolean saved = SessionManager.saveProfilePhotoFromUri(this, activeUser, uri);
            Bitmap bmp = saved ? SessionManager.loadProfileAvatar(this, activeUser, screen.dp(88)) : null;
            AppExecutors.mainThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (saved && bmp != null) {
                    applyAvatarBitmap(bmp);
                    showSnack("Foto profil berhasil diperbarui");
                } else {
                    showSnack("Gagal memuat foto profil. Coba pilih foto lain.");
                }
            });
        });
    }

    private void loadAvatar() {
        if (userId == null) return;
        final String activeUser = userId;
        final int targetPx = screen.dp(88);
        AppExecutors.diskIO(() -> {
            Bitmap bmp = SessionManager.loadProfileAvatar(this, activeUser, targetPx);
            AppExecutors.mainThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (bmp != null) applyAvatarBitmap(bmp);
            });
        });
    }

    private void applyAvatarBitmap(Bitmap bmp) {
        avatarImage.setImageBitmap(bmp);
        avatarImage.setVisibility(View.VISIBLE);
        avatarInitials.setVisibility(View.GONE);
    }

    private void showBirthDatePicker() {
        hideKeyboard();
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.YEAR, Math.max(1990, cal.get(Calendar.YEAR) - 20));
        if (!selectedBirthDate.isEmpty()) {
            try {
                java.util.Date parsed = birthFormat.parse(selectedBirthDate);
                if (parsed != null) cal.setTime(parsed);
            } catch (ParseException ignored) {
            }
        }
        DatePickerDialog picker = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    Calendar picked = Calendar.getInstance();
                    picked.set(year, month, dayOfMonth);
                    selectedBirthDate = birthFormat.format(picked.getTime());
                    birthDateValue.setText(selectedBirthDate);
                    birthDateValue.setTextColor(screen.ink);
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH));
        picker.getDatePicker().setMaxDate(System.currentTimeMillis());
        picker.show();
    }

    private void saveProfile() {
        if (saving) return;
        hideKeyboard();
        String fullName = nameField.value();
        String phone = phoneField.value();
        if (fullName.isEmpty()) {
            nameField.error("Nama lengkap wajib diisi");
            return;
        }
        nameField.error(null);

        saving = true;
        saveButton.setEnabled(false);
        saveButton.setText("Menyimpan…");

        SessionManager.saveProfileData(this, userId, fullName, selectedBirthDate, phone);
        if (avatarImage.getVisibility() != View.VISIBLE) {
            avatarInitials.setText(initialsOf(fullName));
        }

        FirebaseUser user = SessionManager.currentUser();
        if (user != null) {
            UserProfileChangeRequest req = new UserProfileChangeRequest.Builder()
                    .setDisplayName(fullName)
                    .build();
            user.updateProfile(req).addOnCompleteListener(this, task -> {
                if (isFinishing() || isDestroyed()) return;
                saving = false;
                saveButton.setEnabled(true);
                saveButton.setText("Simpan Perubahan");
                showSnack(task.isSuccessful()
                        ? "Perubahan profil berhasil disimpan"
                        : "Profil disimpan secara lokal (sinkronisasi cloud tertunda)");
            });
        } else {
            saving = false;
            saveButton.setEnabled(true);
            saveButton.setText("Simpan Perubahan");
            showSnack("Perubahan profil berhasil disimpan");
        }
    }

    private void showChangePasswordSheet() {
        FirebaseUser user = SessionManager.currentUser();
        if (user == null || user.getEmail() == null || user.getEmail().trim().isEmpty()) {
            showSnack("Fitur ganti kata sandi hanya tersedia untuk akun email.");
            return;
        }
        final String userEmail = user.getEmail();

        LinearLayout content = screen.column();
        TextView title = screen.heading("Ganti Kata Sandi", 19);
        ViewCompat.setAccessibilityHeading(title, true);
        content.addView(title, screen.size(MATCH, WRAP));
        screen.space(content, 4);
        content.addView(screen.text(
                "Masukkan kata sandi lama untuk verifikasi keamanan akun Anda.",
                13, screen.muted, false), screen.size(MATCH, WRAP));
        screen.space(content, 16);

        PasswordInput oldPass = createPasswordInput("Kata Sandi Lama", "Masukkan kata sandi saat ini");
        content.addView(oldPass.group, screen.size(MATCH, WRAP));
        screen.space(content, 10);

        PasswordInput newPass = createPasswordInput("Kata Sandi Baru", "Minimal 6 karakter");
        content.addView(newPass.group, screen.size(MATCH, WRAP));
        screen.space(content, 10);

        PasswordInput confirmPass = createPasswordInput("Konfirmasi Kata Sandi Baru", "Ulangi kata sandi baru");
        content.addView(confirmPass.group, screen.size(MATCH, WRAP));
        screen.space(content, 10);

        TextView statusError = screen.text("", 13, CashScreen.ERROR, true);
        statusError.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        statusError.setVisibility(View.GONE);
        content.addView(statusError, screen.size(MATCH, WRAP));
        screen.space(content, 14);

        final BottomSheetDialog[] holder = new BottomSheetDialog[1];
        final boolean[] busy = {false};

        LinearLayout actions = screen.horizontal();
        MaterialButton cancelBtn = screen.softPillButton(
                getString(R.string.cash_cancel), screen.pillNeutral, screen.ink, () -> {
                    if (!busy[0] && holder[0] != null) holder[0].dismiss();
                });
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(0, WRAP, 1f);
        cancelLp.setMarginEnd(screen.dp(10));
        actions.addView(cancelBtn, cancelLp);

        final MaterialButton[] submitHolder = new MaterialButton[1];
        MaterialButton submitBtn = screen.button("Simpan", true, () -> {
            if (busy[0]) return;
            statusError.setVisibility(View.GONE);
            oldPass.error(null);
            newPass.error(null);
            confirmPass.error(null);

            String current = oldPass.text();
            String next = newPass.text();
            String confirm = confirmPass.text();

            boolean valid = true;
            if (current.isEmpty()) {
                oldPass.error("Masukkan kata sandi lama");
                valid = false;
            }
            if (next.length() < 6) {
                newPass.error("Kata sandi baru minimal 6 karakter");
                valid = false;
            }
            if (!next.equals(confirm)) {
                confirmPass.error("Konfirmasi kata sandi tidak cocok");
                valid = false;
            }
            if (!valid) return;

            busy[0] = true;
            submitHolder[0].setEnabled(false);
            submitHolder[0].setText("Memproses…");
            cancelBtn.setEnabled(false);

            AuthCredential credential = EmailAuthProvider.getCredential(userEmail, current);
            user.reauthenticate(credential).addOnCompleteListener(this, reauthTask -> {
                if (isFinishing() || isDestroyed()) return;
                if (!reauthTask.isSuccessful()) {
                    busy[0] = false;
                    submitHolder[0].setEnabled(true);
                    submitHolder[0].setText("Simpan");
                    cancelBtn.setEnabled(true);
                    statusError.setText(friendlyPasswordError(reauthTask.getException(), true));
                    statusError.setVisibility(View.VISIBLE);
                    return;
                }
                user.updatePassword(next).addOnCompleteListener(this, updateTask -> {
                    if (isFinishing() || isDestroyed()) return;
                    busy[0] = false;
                    if (updateTask.isSuccessful()) {
                        if (holder[0] != null) holder[0].dismiss();
                        showSnack("Kata sandi berhasil diperbarui");
                    } else {
                        submitHolder[0].setEnabled(true);
                        submitHolder[0].setText("Simpan");
                        cancelBtn.setEnabled(true);
                        statusError.setText(friendlyPasswordError(updateTask.getException(), false));
                        statusError.setVisibility(View.VISIBLE);
                    }
                });
            });
        });
        submitHolder[0] = submitBtn;
        actions.addView(submitBtn, new LinearLayout.LayoutParams(0, WRAP, 1.3f));
        content.addView(actions, screen.size(MATCH, WRAP));

        holder[0] = CashScreen.createBottomSheet(this, content);
        holder[0].show();
    }

    private PasswordInput createPasswordInput(String label, String hint) {
        LinearLayout group = screen.column();
        TextView caption = screen.text(label, 12, screen.muted, true);
        caption.setPadding(0, 0, 0, screen.dp(4));
        group.addView(caption);

        TextInputLayout til = new TextInputLayout(this);
        til.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        til.setBoxBackgroundColor(screen.surface);
        float radius = screen.dp(12);
        til.setBoxCornerRadii(radius, radius, radius, radius);
        til.setBoxStrokeColorStateList(defaultStrokeColors());
        til.setBoxStrokeWidth(screen.dp(1));
        til.setBoxStrokeWidthFocused(screen.dp(2));
        til.setHintEnabled(false);
        til.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        til.setEndIconTintList(ColorStateList.valueOf(screen.muted));

        TextInputEditText input = new TextInputEditText(til.getContext());
        input.setId(View.generateViewId());
        caption.setLabelFor(input.getId());
        input.setTextSize(15);
        input.setTextColor(screen.ink);
        input.setHintTextColor(screen.muted);
        input.setContentDescription(label);
        input.setSingleLine(true);
        input.setHint(hint);
        input.setMinimumHeight(screen.dp(48));
        input.setPadding(screen.dp(14), screen.dp(10), screen.dp(14), screen.dp(10));
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setTypeface(screen.fontRegular());

        til.addView(input, new LinearLayout.LayoutParams(MATCH, WRAP));
        til.addOnEndIconChangedListener((layout, prev) -> input.setTypeface(screen.fontRegular()));
        group.addView(til, screen.size(MATCH, WRAP));

        TextView helper = screen.text("", 12, CashScreen.ERROR, true);
        helper.setPadding(0, screen.dp(3), 0, 0);
        helper.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        helper.setVisibility(View.GONE);
        group.addView(helper, screen.size(MATCH, WRAP));

        return new PasswordInput(group, caption, til, input, helper);
    }

    private ColorStateList defaultStrokeColors() {
        return new ColorStateList(
                new int[][]{{android.R.attr.state_focused}, {}},
                new int[]{screen.green, getColor(R.color.cash_flow_line)});
    }

    private final class PasswordInput {
        final LinearLayout group;
        final TextView label;
        final TextInputLayout layout;
        final TextInputEditText input;
        final TextView errorView;

        PasswordInput(LinearLayout group, TextView label, TextInputLayout layout,
                      TextInputEditText input, TextView errorView) {
            this.group = group;
            this.label = label;
            this.layout = layout;
            this.input = input;
            this.errorView = errorView;
        }

        void error(String msg) {
            boolean has = msg != null && !msg.isEmpty();
            label.setTextColor(has ? CashScreen.ERROR : screen.muted);
            layout.setBoxStrokeColorStateList(has
                    ? ColorStateList.valueOf(CashScreen.ERROR)
                    : defaultStrokeColors());
            errorView.setText(has ? msg : "");
            errorView.setVisibility(has ? View.VISIBLE : View.GONE);
        }

        String text() {
            return input.getText() == null ? "" : input.getText().toString();
        }
    }

    private String friendlyPasswordError(Exception exception, boolean reauth) {
        if (exception instanceof FirebaseNetworkException) {
            return "Tidak ada koneksi internet. Periksa jaringan Anda lalu coba lagi.";
        }
        if (exception instanceof FirebaseTooManyRequestsException) {
            return "Terlalu banyak percobaan. Silakan tunggu beberapa saat.";
        }
        if (exception instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) exception).getErrorCode();
            switch (code) {
                case "ERROR_WRONG_PASSWORD":
                case "ERROR_INVALID_CREDENTIAL":
                    return "Kata sandi lama tidak sesuai.";
                case "ERROR_WEAK_PASSWORD":
                    return "Kata sandi baru terlalu lemah. Gunakan minimal 6 karakter.";
                case "ERROR_REQUIRES_RECENT_LOGIN":
                    return "Sesi Anda sudah kedaluwarsa. Silakan keluar dan masuk kembali.";
                default:
                    return (reauth ? "Verifikasi kata sandi lama gagal (" : "Gagal mengubah kata sandi (")
                            + code + ").";
            }
        }
        return reauth
                ? "Kata sandi lama salah atau verifikasi gagal."
                : "Gagal memperbarui kata sandi. Silakan coba lagi.";
    }

    private String initialsOf(String name) {
        if (name == null || name.trim().isEmpty()) return "CL";
        String clean = name.trim();
        int at = clean.indexOf('@');
        if (at > 0) clean = clean.substring(0, at);
        String[] parts = clean.split("\\s+");
        if (parts.length >= 2 && !parts[0].isEmpty() && !parts[1].isEmpty()) {
            return "" + Character.toUpperCase(parts[0].charAt(0))
                    + Character.toUpperCase(parts[1].charAt(0));
        }
        return clean.length() >= 2
                ? clean.substring(0, 2).toUpperCase(MainActivity.INDONESIAN)
                : clean.substring(0, 1).toUpperCase(MainActivity.INDONESIAN);
    }

    private void showSnack(String msg) {
        Snackbar.make(screen.root, msg, Snackbar.LENGTH_SHORT).show();
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus != null) {
            getSystemService(InputMethodManager.class)
                    .hideSoftInputFromWindow(focus.getWindowToken(), 0);
        }
    }

    private void openAuth() {
        startActivity(AuthActivity.intent(this, false, false)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }
}
