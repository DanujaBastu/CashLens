package com.example.moneymanager;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.ImageDecoder;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.os.Build;
import android.util.AtomicFile;
import android.util.Size;

import androidx.exifinterface.media.ExifInterface;

import com.googlecode.tesseract.android.TessBaseAPI;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ReceiptOcr {
    private static final String LANGUAGE_ASSET = "tessdata/eng.traineddata";
    private static final int MAX_IMAGE_SIDE = 3200;
    private static final float OCR_CONTRAST = 1.5f;
    private static final String[] TOTAL_LABELS = {
            "grand total", "total bayar", "jumlah bayar", "total", "jumlah"
    };
    private static final Pattern TOTAL_LINE = Pattern.compile(
            "\\s*(grand\\s+total|total\\s+bayar|jumlah\\s+bayar|total|jumlah)\\b\\s*:?\\s*"
                    + "(?:(?:rp|idr|r|p)\\.?\\s*)?"
                    + "([0-9]{1,3}(?:(?:[ \\t]*[.,][ \\t]*|[ \\t]+)[0-9]{3})+|[0-9]+)"
                    + "(?:[.,][0-9]{2})?\\s*",
            Pattern.CASE_INSENSITIVE);

    private ReceiptOcr() {}

    static Long readTotal(Context context, String photoPath) throws IOException {
        File dataDir = prepareLanguageData(context);
        Bitmap rawImage = decodePhoto(photoPath);
        Bitmap processed = null;
        try {
            processed = preprocessForOcr(rawImage);
            rawImage.recycle();
            rawImage = null;

            TessBaseAPI engine = new TessBaseAPI();
            try {
                if (!engine.init(dataDir.getAbsolutePath(), "eng")) {
                    throw new IOException("Could not initialize the receipt OCR language.");
                }
                engine.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO);
                engine.setImage(processed);
                Long total = findTotal(engine.getUTF8Text());
                if (total != null || Thread.currentThread().isInterrupted()) return total;

                engine.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_COLUMN);
                engine.setImage(processed);
                return findTotal(engine.getUTF8Text());
            } finally {
                engine.recycle();
            }
        } finally {
            if (rawImage != null && !rawImage.isRecycled()) rawImage.recycle();
            if (processed != null && !processed.isRecycled()) processed.recycle();
        }
    }

    /**
     * Converts a receipt bitmap into a high-contrast grayscale copy for OCR without mutating the
     * original receipt file on disk. Caller is responsible for recycling the returned bitmap.
     */
    static Bitmap preprocessForOcr(Bitmap source) {
        Bitmap output = Bitmap.createBitmap(
                source.getWidth(), source.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        ColorMatrix grayscale = new ColorMatrix();
        grayscale.setSaturation(0f);

        float translate = (-0.5f * OCR_CONTRAST + 0.5f) * 255f;
        ColorMatrix contrast = new ColorMatrix(new float[]{
                OCR_CONTRAST, 0f, 0f, 0f, translate,
                0f, OCR_CONTRAST, 0f, 0f, translate,
                0f, 0f, OCR_CONTRAST, 0f, translate,
                0f, 0f, 0f, 1f, 0f
        });
        grayscale.postConcat(contrast);

        paint.setColorFilter(new ColorMatrixColorFilter(grayscale));
        canvas.drawBitmap(source, 0f, 0f, paint);
        return output;
    }

    static Long findTotal(String text) {
        if (text == null) return null;
        Map<String, Long> totals = new HashMap<>();
        for (String line : text.split("\\r\\n|[\\r\\n\\f]")) {
            Matcher match = TOTAL_LINE.matcher(line);
            if (!match.matches()) continue;
            String label = match.group(1).toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
            String digits = match.group(2).replaceAll("[.,\\s]", "");
            try {
                long amount = Long.parseLong(digits);
                if (amount > 0) totals.put(label, amount);
            } catch (NumberFormatException ignored) {
                // OCR can produce numbers outside the range accepted by the form.
            }
        }
        for (String label : TOTAL_LABELS) {
            Long amount = totals.get(label);
            if (amount != null) return amount;
        }
        return null;
    }

    private static synchronized File prepareLanguageData(Context context) throws IOException {
        File dataDir = new File(context.getFilesDir(), "receipt-ocr");
        File target = new File(dataDir, LANGUAGE_ASSET);
        if (target.length() > 0) return dataDir;

        AtomicFile dataFile = new AtomicFile(target);
        try (InputStream in = context.getAssets().open(LANGUAGE_ASSET)) {
            FileOutputStream out = dataFile.startWrite();
            try {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                dataFile.finishWrite(out);
            } catch (IOException | RuntimeException error) {
                dataFile.failWrite(out);
                throw error;
            }
        }
        return dataDir;
    }

    private static Bitmap decodePhoto(String path) throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(new File(path)),
                    (decoder, info, source) -> {
                        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                        Size size = info.getSize();
                        int longest = Math.max(size.getWidth(), size.getHeight());
                        if (longest > MAX_IMAGE_SIDE) {
                            float scale = (float) MAX_IMAGE_SIDE / longest;
                            decoder.setTargetSize(Math.max(1, Math.round(size.getWidth() * scale)),
                                    Math.max(1, Math.round(size.getHeight() * scale)));
                        }
                    });
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, options);
        int longestSide = Math.max(options.outWidth, options.outHeight);
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        while (longestSide / options.inSampleSize > MAX_IMAGE_SIDE) options.inSampleSize *= 2;

        ExifInterface exif = new ExifInterface(path);
        int rotation = exif.getRotationDegrees();
        boolean flipped = exif.isFlipped();
        Bitmap image = BitmapFactory.decodeFile(path, options);
        if (image == null) throw new IOException("Could not decode the captured receipt.");
        if (!flipped && rotation == 0) return image;

        try {
            Matrix transform = new Matrix();
            if (flipped) transform.setScale(-1, 1);
            transform.postRotate(rotation);
            Bitmap corrected = Bitmap.createBitmap(image, 0, 0, image.getWidth(), image.getHeight(),
                    transform, true);
            if (corrected != image) image.recycle();
            return corrected;
        } catch (RuntimeException error) {
            image.recycle();
            throw error;
        }
    }
}
