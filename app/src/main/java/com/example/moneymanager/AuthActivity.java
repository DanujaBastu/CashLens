package com.example.moneymanager;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.util.Patterns;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;

import static com.example.moneymanager.CashScreen.MATCH;
import static com.example.moneymanager.CashScreen.WRAP;

public class AuthActivity extends AppCompatActivity {
    static final String EXTRA_FROM_PROFILE = "from_profile";
    static final String EXTRA_POST_AUTH_BUDGET = "post_auth_budget";

    private final ActivityResultLauncher<Intent> budgetSetup = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> openHome());

    private FirebaseAuth auth;
    private CashScreen screen;
    private boolean fromProfile;
    private boolean postAuthBudget;
    private boolean registerMode;
    private boolean busy;

    private TextView headingView;
    private TextView subtitleView;
    private TextView errorView;
    private CashScreen.Field nameField;
    private CashScreen.Field emailField;
    private PasswordField passwordField;
    private PasswordField confirmField;
    private TextView forgotPasswordLink;
    private MaterialButton submitButton;
    private MaterialButton guestButton;
    private TextView loginTab;
    private TextView registerTab;

    static Intent intent(Context context, boolean fromProfile, boolean postAuthBudget) {
        return new Intent(context, AuthActivity.class)
                .putExtra(EXTRA_FROM_PROFILE, fromProfile)
                .putExtra(EXTRA_POST_AUTH_BUDGET, postAuthBudget);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        auth = FirebaseAuth.getInstance();
        fromProfile = getIntent().getBooleanExtra(EXTRA_FROM_PROFILE, false);
        postAuthBudget = getIntent().getBooleanExtra(EXTRA_POST_AUTH_BUDGET, false);
        if (state != null) {
            registerMode = state.getBoolean("registerMode", false);
        }

        screen = new CashScreen(this, fromProfile ? "Akun CashLens" : null, this::finish, true);
        buildUi();

        if (state != null) {
            nameField.input.setText(state.getString("name", ""));
            emailField.input.setText(state.getString("email", ""));
            passwordField.input.setText(state.getString("password", ""));
            confirmField.input.setText(state.getString("confirm", ""));
        }
        applyMode();
        setContentView(screen.root);
        screen.root.requestFocus();
    }

    private void buildUi() {
        if (!fromProfile) {
            screen.space(screen.body, 10);
            LinearLayout brand = screen.horizontal();
            FrameLayout badge = new FrameLayout(this);
            badge.setBackground(CashScreen.shape(this, screen.green, 14, screen.vibrant, 1));
            ImageView logo = new ImageView(this);
            logo.setImageResource(R.drawable.ic_cashlens_logo);
            logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            badge.addView(logo, new FrameLayout.LayoutParams(screen.dp(36), screen.dp(36), Gravity.CENTER));
            brand.addView(badge, screen.size(44, 44));

            TextView brandName = screen.heading(getString(R.string.cash_brand), 20);
            LinearLayout.LayoutParams nameParams = screen.size(WRAP, WRAP);
            nameParams.setMarginStart(screen.dp(10));
            brand.addView(brandName, nameParams);
            screen.body.addView(brand);
            screen.space(screen.body, 20);
        } else {
            screen.space(screen.body, 8);
        }

        headingView = screen.heading("", 26);
        ViewCompat.setAccessibilityHeading(headingView, true);
        screen.body.addView(headingView, screen.size(MATCH, WRAP));
        screen.space(screen.body, 6);
        subtitleView = screen.text("", 14, screen.muted, false);
        screen.body.addView(subtitleView, screen.size(MATCH, WRAP));
        screen.space(screen.body, 18);

        // Modern Pill Segmented Control (Masuk | Daftar)
        LinearLayout segmentedTrack = screen.horizontal();
        segmentedTrack.setPadding(screen.dp(4), screen.dp(4), screen.dp(4), screen.dp(4));
        segmentedTrack.setBackground(screen.shape(screen.pillTrack, 16, 0));

        loginTab = createSegmentTab("Masuk", false);
        registerTab = createSegmentTab("Daftar", true);
        segmentedTrack.addView(loginTab, new LinearLayout.LayoutParams(0, screen.dp(44), 1f));
        LinearLayout.LayoutParams regLp = new LinearLayout.LayoutParams(0, screen.dp(44), 1f);
        regLp.setMarginStart(screen.dp(4));
        segmentedTrack.addView(registerTab, regLp);
        screen.body.addView(segmentedTrack, screen.size(MATCH, WRAP));
        screen.space(screen.body, 18);

        nameField = screen.field("Nama lengkap", "Contoh: Budi Santoso", "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 16);
        screen.body.addView(nameField.group, screen.size(MATCH, WRAP));

        emailField = screen.field("Email", "nama@email.com", "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, 16);
        screen.body.addView(emailField.group, screen.size(MATCH, WRAP));
        screen.space(screen.body, 12);

        passwordField = createPasswordField("Kata sandi", "Minimal 6 karakter");
        screen.body.addView(passwordField.group, screen.size(MATCH, WRAP));

        forgotPasswordLink = screen.text("Lupa kata sandi?", 13, screen.green, true);
        forgotPasswordLink.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        forgotPasswordLink.setMinimumHeight(screen.dp(48));
        forgotPasswordLink.setPadding(screen.dp(8), 0, screen.dp(4), 0);
        forgotPasswordLink.setBackground(screen.clickable(Color.TRANSPARENT, 10, 0));
        forgotPasswordLink.setClickable(true);
        forgotPasswordLink.setFocusable(true);
        forgotPasswordLink.setOnClickListener(v -> showForgotPasswordSheet());
        LinearLayout.LayoutParams forgotLp = screen.size(WRAP, WRAP);
        forgotLp.gravity = Gravity.END;
        screen.body.addView(forgotPasswordLink, forgotLp);

        screen.space(screen.body, 8);

        confirmField = createPasswordField("Konfirmasi kata sandi", "Ulangi kata sandi");
        screen.body.addView(confirmField.group, screen.size(MATCH, WRAP));
        screen.space(screen.body, 10);

        errorView = screen.text("", 13, CashScreen.ERROR, true);
        errorView.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        errorView.setVisibility(View.GONE);
        screen.body.addView(errorView, screen.size(MATCH, WRAP));

        LinearLayout actions = screen.column();
        submitButton = screen.button("Masuk", true, this::submit);
        actions.addView(submitButton, screen.size(MATCH, WRAP));
        if (!fromProfile) {
            screen.space(actions, 8);
            guestButton = screen.softPillButton("Lanjut sebagai Tamu", screen.pillNeutral, screen.green,
                    this::continueAsGuest);
            actions.addView(guestButton, screen.size(MATCH, WRAP));
        }
        screen.inlineFooter(actions, 20, 24);
    }

    private TextView createSegmentTab(String label, boolean isRegisterTab) {
        TextView tab = screen.text(label, 14, screen.muted, true);
        tab.setGravity(Gravity.CENTER);
        tab.setMinHeight(screen.dp(44));
        tab.setClickable(true);
        tab.setFocusable(true);
        tab.setOnClickListener(v -> {
            if (busy || registerMode == isRegisterTab) return;
            registerMode = isRegisterTab;
            clearErrors();
            applyMode();
        });
        return tab;
    }

    private void updateSegmentedControl() {
        applySegmentStyle(loginTab, !registerMode);
        applySegmentStyle(registerTab, registerMode);
    }

    private void applySegmentStyle(TextView tab, boolean active) {
        tab.setSelected(active);
        tab.setTextColor(active ? screen.green : screen.muted);
        tab.setTypeface(active ? screen.fontBold() : screen.fontMedium());
        tab.setBackground(active
                ? screen.shape(screen.surface, 12, 0)
                : screen.clickable(Color.TRANSPARENT, 12, 0));
    }

    private PasswordField createPasswordField(String label, String hint) {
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
        input.setTextSize(16);
        input.setTextColor(screen.ink);
        input.setHintTextColor(screen.muted);
        input.setContentDescription(label);
        input.setSingleLine(true);
        input.setHint(hint);
        input.setMinimumHeight(screen.dp(48));
        input.setPadding(screen.dp(14), screen.dp(12), screen.dp(14), screen.dp(12));
        // Set password InputType first, then immediately re-apply Plus Jakarta Sans so Android does NOT revert to monospace!
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setTypeface(screen.fontRegular());

        til.addView(input, new LinearLayout.LayoutParams(MATCH, WRAP));
        til.addOnEndIconChangedListener((layout, prevIcon) -> input.setTypeface(screen.fontRegular()));
        group.addView(til, screen.size(MATCH, WRAP));

        TextView helper = screen.text("", 12, CashScreen.ERROR, true);
        helper.setPadding(0, screen.dp(4), 0, 0);
        helper.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        helper.setVisibility(View.GONE);
        group.addView(helper, screen.size(MATCH, WRAP));

        return new PasswordField(group, caption, til, input, helper);
    }

    private ColorStateList defaultStrokeColors() {
        return new ColorStateList(
                new int[][]{{android.R.attr.state_focused}, {}},
                new int[]{screen.green, getColor(R.color.cash_flow_line)});
    }

    private final class PasswordField {
        final LinearLayout group;
        final TextView label;
        final TextInputLayout layout;
        final TextInputEditText input;
        final TextView errorView;

        PasswordField(LinearLayout group, TextView label, TextInputLayout layout,
                      TextInputEditText input, TextView errorView) {
            this.group = group;
            this.label = label;
            this.layout = layout;
            this.input = input;
            this.errorView = errorView;
        }

        void error(String message) {
            boolean hasError = message != null && !message.isEmpty();
            label.setTextColor(hasError ? CashScreen.ERROR : screen.muted);
            layout.setBoxStrokeColorStateList(hasError
                    ? ColorStateList.valueOf(CashScreen.ERROR)
                    : defaultStrokeColors());
            errorView.setText(hasError ? message : "");
            errorView.setVisibility(hasError ? View.VISIBLE : View.GONE);
        }

        String text() {
            return input.getText() == null ? "" : input.getText().toString();
        }
    }

    private void applyMode() {
        updateSegmentedControl();
        headingView.setText(registerMode ? "Buat akun CashLens" : "Masuk ke CashLens");
        subtitleView.setText(registerMode
                ? "Daftar dengan email untuk memisahkan dan menjaga data transaksi Anda."
                : "Masuk dengan akun Anda atau lanjutkan secara offline sebagai tamu.");
        nameField.group.setVisibility(registerMode ? View.VISIBLE : View.GONE);
        LinearLayout.LayoutParams nameParams = (LinearLayout.LayoutParams) nameField.group.getLayoutParams();
        nameParams.bottomMargin = registerMode ? screen.dp(12) : 0;
        nameField.group.setLayoutParams(nameParams);
        confirmField.group.setVisibility(registerMode ? View.VISIBLE : View.GONE);
        if (forgotPasswordLink != null) {
            forgotPasswordLink.setVisibility(registerMode ? View.GONE : View.VISIBLE);
        }
        submitButton.setText(busy ? "Memproses…" : (registerMode ? "Daftar" : "Masuk"));
    }

    private void showForgotPasswordSheet() {
        if (busy) return;
        hideKeyboard();

        LinearLayout content = screen.column();
        TextView heading = screen.heading("Atur ulang kata sandi", 19);
        ViewCompat.setAccessibilityHeading(heading, true);
        content.addView(heading, screen.size(MATCH, WRAP));
        screen.space(content, 6);
        content.addView(screen.text(
                "Masukkan email yang terdaftar untuk menerima tautan reset kata sandi.",
                13, screen.muted, false), screen.size(MATCH, WRAP));
        screen.space(content, 16);

        CashScreen.Field resetEmailField = screen.field("Email", "nama@email.com", "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, 15);
        String typedEmail = emailField != null ? emailField.value() : "";
        if (!typedEmail.isEmpty()) {
            resetEmailField.input.setText(typedEmail);
            resetEmailField.input.setSelection(typedEmail.length());
        }
        content.addView(resetEmailField.group, screen.size(MATCH, WRAP));
        screen.space(content, 10);

        TextView feedback = screen.text("", 13, screen.vibrant, true);
        feedback.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        feedback.setVisibility(View.GONE);
        content.addView(feedback, screen.size(MATCH, WRAP));
        screen.space(content, 16);

        final BottomSheetDialog[] holder = new BottomSheetDialog[1];
        final boolean[] sending = {false};
        final boolean[] sent = {false};

        LinearLayout actions = screen.horizontal();
        MaterialButton cancelBtn = screen.softPillButton(
                getString(R.string.cash_cancel), screen.pillNeutral, screen.ink, () -> {
                    if (!sending[0] && holder[0] != null) holder[0].dismiss();
                });
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(0, WRAP, 1f);
        cancelLp.setMarginEnd(screen.dp(10));
        actions.addView(cancelBtn, cancelLp);

        final MaterialButton[] sendHolder = new MaterialButton[1];
        MaterialButton sendBtn = screen.button("Kirim Tautan Reset", true, () -> {
            if (sending[0]) return;
            if (sent[0]) {
                if (holder[0] != null) holder[0].dismiss();
                return;
            }
            String email = resetEmailField.value();
            if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                resetEmailField.error("Masukkan alamat email yang valid");
                return;
            }
            resetEmailField.error(null);
            feedback.setVisibility(View.GONE);

            sending[0] = true;
            sendHolder[0].setEnabled(false);
            sendHolder[0].setText("Mengirim…");
            cancelBtn.setEnabled(false);

            auth.sendPasswordResetEmail(email).addOnCompleteListener(this, task -> {
                if (isFinishing() || isDestroyed()) return;
                sending[0] = false;
                cancelBtn.setEnabled(true);
                sendHolder[0].setEnabled(true);
                if (task.isSuccessful()) {
                    sent[0] = true;
                    feedback.setTextColor(screen.vibrant);
                    feedback.setPadding(screen.dp(12), screen.dp(10), screen.dp(12), screen.dp(10));
                    feedback.setBackground(screen.shape(screen.mint, 12, 0));
                    feedback.setText("Tautan reset kata sandi telah dikirim ke " + email
                            + ". Silakan periksa kotak masuk atau folder Spam Anda.");
                    feedback.setVisibility(View.VISIBLE);
                    cancelBtn.setVisibility(View.GONE);
                    sendHolder[0].setText("Mengerti");
                } else {
                    feedback.setTextColor(CashScreen.ERROR);
                    feedback.setBackground(null);
                    feedback.setPadding(0, 0, 0, 0);
                    feedback.setText(friendlyError(task.getException()));
                    feedback.setVisibility(View.VISIBLE);
                    sendHolder[0].setText("Kirim Tautan Reset");
                }
            });
        });
        sendHolder[0] = sendBtn;
        actions.addView(sendBtn, new LinearLayout.LayoutParams(0, WRAP, 1.5f));
        content.addView(actions, screen.size(MATCH, WRAP));

        holder[0] = CashScreen.createBottomSheet(this, content);
        holder[0].show();
    }

    private void clearErrors() {
        nameField.error(null);
        emailField.error(null);
        passwordField.error(null);
        confirmField.error(null);
        showAuthError(null);
    }

    private void showAuthError(String message) {
        if (message == null || message.isEmpty()) {
            errorView.setText("");
            errorView.setVisibility(View.GONE);
        } else {
            errorView.setText(message);
            errorView.setVisibility(View.VISIBLE);
        }
    }

    private void setBusy(boolean loading) {
        busy = loading;
        submitButton.setEnabled(!loading);
        submitButton.setText(loading ? "Memproses…" : (registerMode ? "Daftar" : "Masuk"));
        loginTab.setEnabled(!loading);
        registerTab.setEnabled(!loading);
        if (guestButton != null) guestButton.setEnabled(!loading);
    }

    private void submit() {
        if (busy) return;
        hideKeyboard();
        clearErrors();

        String name = nameField.value();
        String email = emailField.value();
        String password = passwordField.text();
        String confirm = confirmField.text();

        boolean valid = true;
        if (registerMode && name.isEmpty()) {
            nameField.error("Masukkan nama lengkap Anda");
            valid = false;
        }
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailField.error("Masukkan alamat email yang valid");
            valid = false;
        }
        if (password.length() < 6) {
            passwordField.error("Kata sandi minimal 6 karakter");
            valid = false;
        }
        if (registerMode && !password.equals(confirm)) {
            confirmField.error("Konfirmasi kata sandi tidak cocok");
            valid = false;
        }
        if (!valid) return;

        setBusy(true);
        if (registerMode) {
            auth.createUserWithEmailAndPassword(email, password)
                    .addOnCompleteListener(this, task -> {
                        if (isFinishing() || isDestroyed()) return;
                        if (!task.isSuccessful()) {
                            setBusy(false);
                            showAuthError(friendlyError(task.getException()));
                            return;
                        }
                        FirebaseUser user = auth.getCurrentUser();
                        if (user == null) {
                            setBusy(false);
                            showAuthError("Gagal membuat akun. Silakan coba lagi.");
                            return;
                        }
                        SessionManager.setGuestMode(this, false);
                        UserProfileChangeRequest profile = new UserProfileChangeRequest.Builder()
                                .setDisplayName(name)
                                .build();
                        user.updateProfile(profile).addOnCompleteListener(this, updateTask -> {
                            if (isFinishing() || isDestroyed()) return;
                            completeAuth(user.getUid());
                        });
                    });
        } else {
            auth.signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener(this, task -> {
                        if (isFinishing() || isDestroyed()) return;
                        if (!task.isSuccessful()) {
                            setBusy(false);
                            showAuthError(friendlyError(task.getException()));
                            return;
                        }
                        FirebaseUser user = auth.getCurrentUser();
                        if (user == null) {
                            setBusy(false);
                            showAuthError("Gagal masuk. Silakan coba lagi.");
                            return;
                        }
                        SessionManager.setGuestMode(this, false);
                        completeAuth(user.getUid());
                    });
        }
    }

    private void continueAsGuest() {
        if (busy) return;
        hideKeyboard();
        setBusy(true);
        SessionManager.setGuestMode(this, true);
        completeAuth(SessionManager.GUEST_USER_ID);
    }

    private void completeAuth(String userId) {
        DBHelper db = DBHelper.getInstance(this);
        AppExecutors.diskIO(() -> {
            db.ensureDefaultWallets(userId);
            AppExecutors.mainThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (postAuthBudget) {
                    budgetSetup.launch(BudgetActivity.intent(this, MainActivity.currentMonthKey(), true));
                } else {
                    openHome();
                }
            });
        });
    }

    private void openHome() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra(MainActivity.EXTRA_INSIGHT_DESTINATION, R.id.navHome));
        finish();
    }

    private String friendlyError(Exception exception) {
        if (exception instanceof FirebaseNetworkException) {
            return "Tidak ada koneksi internet. Periksa jaringan Anda atau lanjut sebagai tamu.";
        }
        if (exception instanceof FirebaseTooManyRequestsException) {
            return "Terlalu banyak percobaan. Silakan tunggu beberapa saat lalu coba lagi.";
        }
        if (exception instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) exception).getErrorCode();
            switch (code) {
                case "ERROR_INVALID_EMAIL":
                    return "Format email tidak valid.";
                case "ERROR_WRONG_PASSWORD":
                case "ERROR_INVALID_CREDENTIAL":
                    return "Email atau kata sandi salah.";
                case "ERROR_USER_NOT_FOUND":
                    return "Akun dengan email tersebut belum terdaftar.";
                case "ERROR_EMAIL_ALREADY_IN_USE":
                    return "Email ini sudah terdaftar. Silakan gunakan tab Masuk.";
                case "ERROR_WEAK_PASSWORD":
                    return "Kata sandi terlalu lemah. Gunakan minimal 6 karakter.";
                case "ERROR_USER_DISABLED":
                    return "Akun ini sedang dinonaktifkan.";
                default:
                    return "Autentikasi gagal (" + code + "). Silakan coba lagi.";
            }
        }
        return "Gagal memproses autentikasi. Periksa koneksi internet dan coba lagi.";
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
        state.putBoolean("registerMode", registerMode);
        if (nameField != null) {
            state.putString("name", nameField.value());
            state.putString("email", emailField.value());
            state.putString("password", passwordField.text());
            state.putString("confirm", confirmField.text());
        }
    }
}
