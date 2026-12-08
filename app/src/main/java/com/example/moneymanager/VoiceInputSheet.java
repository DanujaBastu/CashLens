package com.example.moneymanager;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;

import static com.example.moneymanager.CashScreen.MATCH;
import static com.example.moneymanager.CashScreen.WRAP;

final class VoiceInputSheet {

    interface Listener {
        void onResult(String transcript);
    }

    private final AppCompatActivity activity;
    private final Listener listener;
    private BottomSheetDialog dialog;
    private SpeechRecognizer recognizer;
    private AnimatorSet pulseAnimator;
    private TextView statusView;
    private TextView transcriptView;
    private MaterialButton retryButton;
    private View pulseHalo;
    private boolean finished;
    private boolean destroyed;

    private VoiceInputSheet(AppCompatActivity activity, Listener listener) {
        this.activity = activity;
        this.listener = listener;
    }

    static VoiceInputSheet show(AppCompatActivity activity, Listener listener) {
        VoiceInputSheet sheet = new VoiceInputSheet(activity, listener);
        sheet.open();
        return sheet;
    }

    private void open() {
        CashScreen screen = new CashScreen(activity, null, null, true);
        LinearLayout content = screen.column();
        content.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView title = screen.heading("Catat dengan suara", 19);
        ViewCompat.setAccessibilityHeading(title, true);
        title.setGravity(Gravity.CENTER);
        content.addView(title, screen.size(MATCH, WRAP));

        screen.space(content, 20);

        // Pulsing Midnight Emerald Mic Indicator
        FrameLayout micContainer = new FrameLayout(activity);
        int containerSize = screen.dp(104);
        LinearLayout.LayoutParams micLp = new LinearLayout.LayoutParams(containerSize, containerSize);
        micLp.gravity = Gravity.CENTER_HORIZONTAL;

        pulseHalo = new View(activity);
        GradientDrawable haloBg = new GradientDrawable();
        haloBg.setShape(GradientDrawable.OVAL);
        haloBg.setColor(screen.mint);
        pulseHalo.setBackground(haloBg);
        pulseHalo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int haloSize = screen.dp(88);
        micContainer.addView(pulseHalo, new FrameLayout.LayoutParams(haloSize, haloSize, Gravity.CENTER));

        FrameLayout micCircle = new FrameLayout(activity);
        GradientDrawable circleBg = new GradientDrawable();
        circleBg.setShape(GradientDrawable.OVAL);
        circleBg.setColor(screen.green);
        micCircle.setBackground(circleBg);
        int circleSize = screen.dp(66);
        ImageView micIcon = new ImageView(activity);
        micIcon.setImageResource(R.drawable.ic_cash_mic);
        micIcon.setImageTintList(ColorStateList.valueOf(Color.WHITE));
        micIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        micCircle.addView(micIcon, new FrameLayout.LayoutParams(screen.dp(30), screen.dp(30), Gravity.CENTER));
        micContainer.addView(micCircle, new FrameLayout.LayoutParams(circleSize, circleSize, Gravity.CENTER));

        content.addView(micContainer, micLp);

        screen.space(content, 16);

        statusView = screen.text("Mendengarkan…", 14, screen.vibrant, true);
        statusView.setGravity(Gravity.CENTER);
        statusView.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        content.addView(statusView, screen.size(MATCH, WRAP));

        screen.space(content, 10);

        transcriptView = screen.heading("Ucapkan transaksi Anda sekarang", 17);
        transcriptView.setTextColor(screen.muted);
        transcriptView.setGravity(Gravity.CENTER);
        transcriptView.setMinHeight(screen.dp(52));
        transcriptView.setPadding(screen.dp(8), screen.dp(4), screen.dp(8), screen.dp(4));
        transcriptView.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        content.addView(transcriptView, screen.size(MATCH, WRAP));

        screen.space(content, 8);

        TextView example = screen.text(
                "Contoh: Beli kopi 25 ribu / Terima gaji 5 juta",
                12, screen.muted, false);
        example.setGravity(Gravity.CENTER);
        content.addView(example, screen.size(MATCH, WRAP));

        screen.space(content, 20);

        LinearLayout actions = screen.horizontal();
        MaterialButton cancelButton = screen.softPillButton(
                activity.getString(R.string.cash_cancel),
                screen.pillNeutral,
                screen.ink,
                this::dismiss);
        actions.addView(cancelButton, new LinearLayout.LayoutParams(0, WRAP, 1f));

        retryButton = screen.button("Coba lagi", true, this::startListening);
        retryButton.setVisibility(View.GONE);
        LinearLayout.LayoutParams retryLp = new LinearLayout.LayoutParams(0, WRAP, 1f);
        retryLp.setMarginStart(screen.dp(10));
        actions.addView(retryButton, retryLp);

        content.addView(actions, screen.size(MATCH, WRAP));

        dialog = CashScreen.createBottomSheet(activity, content);
        dialog.setOnDismissListener(d -> cleanup());
        dialog.show();

        startListening();
    }

    private void startListening() {
        if (destroyed || activity.isFinishing() || activity.isDestroyed()) return;
        finished = false;
        retryButton.setVisibility(View.GONE);
        statusView.setTextColor(activity.getColor(R.color.emerald_vibrant));
        statusView.setText("Mendengarkan…");
        transcriptView.setTextColor(activity.getColor(R.color.cash_secondary));
        transcriptView.setText("Ucapkan transaksi Anda sekarang");

        destroyRecognizer();
        recognizer = SpeechRecognizer.createSpeechRecognizer(activity);
        recognizer.setRecognitionListener(new RecognitionListener() {
            @Override
            public void onReadyForSpeech(Bundle params) {
                if (destroyed) return;
                statusView.setText("Mendengarkan…");
                startPulse();
            }

            @Override
            public void onBeginningOfSpeech() {
                if (destroyed) return;
                statusView.setText("Mendengarkan…");
            }

            @Override public void onRmsChanged(float rmsdB) {}
            @Override public void onBufferReceived(byte[] buffer) {}

            @Override
            public void onEndOfSpeech() {
                if (destroyed) return;
                stopPulse();
                statusView.setText("Memproses…");
            }

            @Override
            public void onError(int error) {
                if (destroyed || finished) return;
                stopPulse();
                statusView.setTextColor(CashScreen.ERROR);
                statusView.setText(errorMessage(error));
                retryButton.setVisibility(View.VISIBLE);
            }

            @Override
            public void onResults(Bundle results) {
                if (destroyed || finished) return;
                stopPulse();
                String text = firstNonEmpty(results);
                if (text == null) {
                    statusView.setTextColor(CashScreen.ERROR);
                    statusView.setText("Suara tidak dikenali. Silakan coba lagi.");
                    retryButton.setVisibility(View.VISIBLE);
                    return;
                }
                finished = true;
                transcriptView.setTextColor(activity.getColor(R.color.cash_text));
                transcriptView.setText(text);
                dismiss();
                listener.onResult(text);
            }

            @Override
            public void onPartialResults(Bundle partialResults) {
                if (destroyed || finished) return;
                String partial = firstNonEmpty(partialResults);
                if (partial != null) {
                    transcriptView.setTextColor(activity.getColor(R.color.cash_text));
                    transcriptView.setText(partial);
                }
            }

            @Override public void onEvent(int eventType, Bundle params) {}
        });

        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "id-ID")
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
        startPulse();
        recognizer.startListening(intent);
    }

    private String firstNonEmpty(Bundle bundle) {
        if (bundle == null) return null;
        ArrayList<String> matches = bundle.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (matches == null) return null;
        for (String item : matches) {
            if (item != null && !item.trim().isEmpty()) return item.trim();
        }
        return null;
    }

    private String errorMessage(int error) {
        switch (error) {
            case SpeechRecognizer.ERROR_AUDIO:
                return "Gagal merekam audio. Pastikan mikrofon tidak sedang dipakai aplikasi lain.";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                return "Izin mikrofon belum diberikan.";
            case SpeechRecognizer.ERROR_NETWORK:
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                return "Koneksi jaringan bermasalah saat memproses suara.";
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                return "Tidak ada suara yang terdeteksi. Silakan coba lagi.";
            case SpeechRecognizer.ERROR_NO_MATCH:
                return "Ucapan tidak dikenali. Coba ucapkan lebih jelas.";
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
                return "Layanan pengenalan suara sedang sibuk. Coba sesaat lagi.";
            default:
                return "Gagal mengenali suara. Silakan coba lagi.";
        }
    }

    private void startPulse() {
        stopPulse();
        if (pulseHalo == null || !CashScreen.animationsEnabled(activity)) return;
        ObjectAnimator pulse = ObjectAnimator.ofPropertyValuesHolder(
                pulseHalo,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 0.94f, 1.18f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.94f, 1.18f),
                PropertyValuesHolder.ofFloat(View.ALPHA, 0.95f, 0.40f));
        pulse.setDuration(900);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.setRepeatMode(ValueAnimator.REVERSE);
        pulse.setInterpolator(new AccelerateDecelerateInterpolator());
        pulseAnimator = new AnimatorSet();
        pulseAnimator.play(pulse);
        pulseAnimator.start();
    }

    private void stopPulse() {
        if (pulseAnimator != null) {
            pulseAnimator.cancel();
            pulseAnimator = null;
        }
        if (pulseHalo != null) {
            pulseHalo.setScaleX(1f);
            pulseHalo.setScaleY(1f);
            pulseHalo.setAlpha(0.85f);
        }
    }

    private void destroyRecognizer() {
        if (recognizer != null) {
            try {
                recognizer.cancel();
                recognizer.destroy();
            } catch (RuntimeException ignored) {
            }
            recognizer = null;
        }
    }

    void dismiss() {
        if (dialog != null && dialog.isShowing()) {
            dialog.dismiss();
        } else {
            cleanup();
        }
    }

    private void cleanup() {
        destroyed = true;
        stopPulse();
        destroyRecognizer();
    }
}
