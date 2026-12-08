package com.example.moneymanager;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;

import androidx.exifinterface.media.ExifInterface;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

final class SessionManager {
    static final String GUEST_USER_ID = "guest";
    private static final String PREFS = "cash_lens";
    private static final String PROFILE_PREFS = "cash_lens_profiles";
    private static final String KEY_GUEST_MODE = "guest_mode";

    private SessionManager() {}

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static SharedPreferences profilePrefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PROFILE_PREFS, Context.MODE_PRIVATE);
    }

    static FirebaseUser currentUser() {
        try {
            return FirebaseAuth.getInstance().getCurrentUser();
        } catch (IllegalStateException ignored) {
            return null;
        }
    }

    static String getActiveUserId(Context context) {
        FirebaseUser user = currentUser();
        if (user != null) return user.getUid();
        if (prefs(context).getBoolean(KEY_GUEST_MODE, false)) return GUEST_USER_ID;
        return null;
    }

    static boolean hasActiveSession(Context context) {
        return getActiveUserId(context) != null;
    }

    static boolean isSignedIn() {
        return currentUser() != null;
    }

    static boolean isGuestMode(Context context) {
        return currentUser() == null && prefs(context).getBoolean(KEY_GUEST_MODE, false);
    }

    static void setGuestMode(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_GUEST_MODE, enabled).apply();
    }

    static String getDisplayName(Context context) {
        String activeId = getActiveUserId(context);
        if (activeId != null) {
            String localName = profilePrefs(context).getString(profileKey(activeId, "name"), "").trim();
            if (!localName.isEmpty()) return localName;
        }
        FirebaseUser user = currentUser();
        if (user != null) {
            String name = user.getDisplayName();
            if (name != null && !name.trim().isEmpty()) return name.trim();
            String email = user.getEmail();
            if (email != null && !email.trim().isEmpty()) return email.trim();
            return "Pengguna CashLens";
        }
        return context.getString(R.string.cash_account_guest);
    }

    static String getEmail() {
        FirebaseUser user = currentUser();
        if (user == null || user.getEmail() == null) return "";
        return user.getEmail().trim();
    }

    static String getProfileName(Context context, String userId) {
        String local = profilePrefs(context).getString(profileKey(userId, "name"), "").trim();
        if (!local.isEmpty()) return local;
        FirebaseUser user = currentUser();
        if (user != null && user.getUid().equals(userId)) {
            String fbName = user.getDisplayName();
            if (fbName != null && !fbName.trim().isEmpty()) return fbName.trim();
        }
        return "";
    }

    static String getBirthDate(Context context, String userId) {
        return profilePrefs(context).getString(profileKey(userId, "birth_date"), "").trim();
    }

    static String getPhone(Context context, String userId) {
        return profilePrefs(context).getString(profileKey(userId, "phone"), "").trim();
    }

    static void saveProfileData(Context context, String userId, String fullName, String birthDate, String phone) {
        if (userId == null || userId.trim().isEmpty()) return;
        profilePrefs(context).edit()
                .putString(profileKey(userId, "name"), fullName == null ? "" : fullName.trim())
                .putString(profileKey(userId, "birth_date"), birthDate == null ? "" : birthDate.trim())
                .putString(profileKey(userId, "phone"), phone == null ? "" : phone.trim())
                .apply();
    }

    static File getProfilePhotoFile(Context context, String userId) {
        String safeUid = (userId == null || userId.trim().isEmpty() ? GUEST_USER_ID : userId.trim())
                .replaceAll("[^a-zA-Z0-9._-]", "_");
        return new File(context.getApplicationContext().getFilesDir(), "profile_" + safeUid + ".jpg");
    }

    static boolean saveProfilePhotoFromUri(Context context, String userId, Uri uri) {
        if (uri == null || userId == null) return false;
        Context app = context.getApplicationContext();
        File temp = null;
        try {
            temp = File.createTempFile("avatar_raw_", ".tmp", app.getCacheDir());
            try (InputStream in = app.getContentResolver().openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(temp)) {
                if (in == null) return false;
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }

            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(temp.getAbsolutePath(), bounds);
            int maxDim = Math.max(bounds.outWidth, bounds.outHeight);
            int sample = 1;
            while (maxDim / sample > 1024) sample *= 2;

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            Bitmap decoded = BitmapFactory.decodeFile(temp.getAbsolutePath(), opts);
            if (decoded == null) return false;

            try {
                ExifInterface exif = new ExifInterface(temp.getAbsolutePath());
                int ori = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                int deg = ori == ExifInterface.ORIENTATION_ROTATE_90 ? 90
                        : ori == ExifInterface.ORIENTATION_ROTATE_180 ? 180
                        : ori == ExifInterface.ORIENTATION_ROTATE_270 ? 270 : 0;
                if (deg != 0) {
                    Matrix m = new Matrix();
                    m.postRotate(deg);
                    Bitmap rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.getWidth(), decoded.getHeight(), m, true);
                    if (rotated != decoded) decoded.recycle();
                    decoded = rotated;
                }
            } catch (IOException ignored) {
            }

            int side = Math.min(decoded.getWidth(), decoded.getHeight());
            int x = (decoded.getWidth() - side) / 2;
            int y = (decoded.getHeight() - side) / 2;
            Bitmap square = Bitmap.createBitmap(decoded, x, y, side, side);
            if (square != decoded) decoded.recycle();

            Bitmap finalBmp = square;
            if (side > 512) {
                finalBmp = Bitmap.createScaledBitmap(square, 512, 512, true);
                if (finalBmp != square) square.recycle();
            }

            File target = getProfilePhotoFile(app, userId);
            try (FileOutputStream fos = new FileOutputStream(target)) {
                finalBmp.compress(Bitmap.CompressFormat.JPEG, 88, fos);
            }
            finalBmp.recycle();
            return true;
        } catch (IOException | SecurityException | OutOfMemoryError ignored) {
            return false;
        } finally {
            if (temp != null) temp.delete();
        }
    }

    static Bitmap loadProfileAvatar(Context context, String userId, int targetPx) {
        if (userId == null) return null;
        File file = getProfilePhotoFile(context, userId);
        if (!file.exists()) return null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
            int sample = 1;
            int minTarget = Math.max(64, targetPx);
            while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= minTarget) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            return BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        } catch (OutOfMemoryError | RuntimeException ignored) {
            return null;
        }
    }

    private static String profileKey(String userId, String field) {
        String safeUid = (userId == null || userId.trim().isEmpty()) ? GUEST_USER_ID : userId.trim();
        return safeUid + "_" + field;
    }

    static void logout(Context context) {
        try {
            FirebaseAuth.getInstance().signOut();
        } catch (IllegalStateException ignored) {
            // Firebase not initialized in non-Google environments.
        }
        setGuestMode(context, false);
        AppLockHelper.lockSession();
    }
}
