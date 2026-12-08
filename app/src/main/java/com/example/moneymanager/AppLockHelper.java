package com.example.moneymanager;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

final class AppLockHelper {
    private static final String PREFS = "cash_lens";
    private static final String KEY_PREFIX = "app_lock_";

    private static volatile boolean sessionUnlocked;
    private static volatile boolean promptShowing;

    private AppLockHelper() {}

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static int allowedAuthenticators() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return BiometricManager.Authenticators.BIOMETRIC_STRONG
                    | BiometricManager.Authenticators.DEVICE_CREDENTIAL;
        }
        return BiometricManager.Authenticators.BIOMETRIC_WEAK
                | BiometricManager.Authenticators.DEVICE_CREDENTIAL;
    }

    static boolean canAuthenticate(Context context) {
        int result = BiometricManager.from(context).canAuthenticate(allowedAuthenticators());
        return result == BiometricManager.BIOMETRIC_SUCCESS;
    }

    static boolean isLockEnabled(Context context, String userId) {
        if (userId == null || userId.isEmpty()) return false;
        return prefs(context).getBoolean(KEY_PREFIX + userId, false);
    }

    static void setLockEnabled(Context context, String userId, boolean enabled) {
        if (userId == null || userId.isEmpty()) return;
        prefs(context).edit().putBoolean(KEY_PREFIX + userId, enabled).apply();
        if (enabled) {
            sessionUnlocked = true;
        }
    }

    static void lockSession() {
        sessionUnlocked = false;
    }

    static boolean needsUnlock(Context context, String userId) {
        return userId != null
                && !userId.isEmpty()
                && isLockEnabled(context, userId)
                && !sessionUnlocked
                && canAuthenticate(context);
    }

    static void enforceLock(FragmentActivity activity, String userId, View contentRoot) {
        if (!needsUnlock(activity, userId)) {
            if (contentRoot != null && contentRoot.getVisibility() != View.VISIBLE) {
                contentRoot.setVisibility(View.VISIBLE);
            }
            return;
        }
        if (contentRoot != null) {
            contentRoot.setVisibility(View.INVISIBLE);
        }
        if (promptShowing) return;
        showPrompt(activity, contentRoot);
    }

    private static void showPrompt(FragmentActivity activity, View contentRoot) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        promptShowing = true;

        BiometricPrompt prompt = new BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(activity),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                        promptShowing = false;
                        sessionUnlocked = true;
                        if (!activity.isFinishing() && !activity.isDestroyed() && contentRoot != null) {
                            contentRoot.setVisibility(View.VISIBLE);
                        }
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                        promptShowing = false;
                        if (activity.isFinishing() || activity.isDestroyed()) return;
                        showLockedDialog(activity, contentRoot);
                    }
                });

        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle(activity.getString(R.string.cash_lock_prompt_title))
                .setSubtitle(activity.getString(R.string.cash_lock_prompt_subtitle))
                .setAllowedAuthenticators(allowedAuthenticators())
                .build();

        prompt.authenticate(info);
    }

    private static void showLockedDialog(FragmentActivity activity, View contentRoot) {
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.cash_lock_locked_title)
                .setMessage(R.string.cash_lock_locked_body)
                .setCancelable(false)
                .setPositiveButton(R.string.cash_lock_retry, (d, which) -> showPrompt(activity, contentRoot))
                .setNegativeButton(R.string.cash_lock_exit, (d, which) -> activity.finishAffinity())
                .show();
    }
}
