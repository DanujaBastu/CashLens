package com.example.moneymanager;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

final class ReportExporter {

    private static final int PAGE_WIDTH = 595;
    private static final int PAGE_HEIGHT = 842;
    private static final int MARGIN = 36;
    private static final int CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2);

    private static final int COLOR_GREEN = 0xFF164938;
    private static final int COLOR_MINT = 0xFFE3F1E8;
    private static final int COLOR_OUTLINE = 0xFFE6ECE8;
    private static final int COLOR_INK = 0xFF162821;
    private static final int COLOR_MUTED = 0xFF5C6F66;
    private static final int COLOR_INCOME = 0xFF166534;
    private static final int COLOR_ROW_ALT = 0xFFF8FAF8;

    private ReportExporter() {}

    static void writeCsv(OutputStream out, List<Transaction> transactions,
                         Map<Long, String> walletNames) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(out, StandardCharsets.UTF_8))) {
            // UTF-8 BOM for clean Microsoft Excel display
            writer.write('\uFEFF');
            writer.write("Tanggal,Judul,Kategori,Dompet,Jenis,Nominal,Toko,Lokasi,Catatan\r\n");
            for (Transaction t : transactions) {
                String category = Transaction.displayCategory(t.category == null ? "" : t.category);
                String title = (t.title != null && !t.title.trim().isEmpty())
                        ? t.title.trim()
                        : ((t.notes != null && !t.notes.trim().isEmpty()) ? t.notes.trim() : category);
                String wallet = walletLabel(t, walletNames);
                String type = t.isTransfer ? "Transfer" : (t.income ? "Pemasukan" : "Pengeluaran");

                writer.write(csvEscape(t.date));
                writer.write(',');
                writer.write(csvEscape(title));
                writer.write(',');
                writer.write(csvEscape(category));
                writer.write(',');
                writer.write(csvEscape(wallet));
                writer.write(',');
                writer.write(csvEscape(type));
                writer.write(',');
                writer.write(String.valueOf(t.amount));
                writer.write(',');
                writer.write(csvEscape(t.store));
                writer.write(',');
                writer.write(csvEscape(t.location));
                writer.write(',');
                writer.write(csvEscape(t.notes));
                writer.write("\r\n");
            }
            writer.flush();
        }
    }

    static String csvEscape(String value) {
        if (value == null) return "";
        boolean needsQuotes = value.indexOf(',') >= 0
                || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0
                || value.indexOf('\r') >= 0;
        if (!needsQuotes) return value;
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    static void writePdf(OutputStream out,
                         String monthTitle,
                         String accountInfo,
                         long monthlyBudget,
                         BigInteger totalIncome,
                         BigInteger totalExpense,
                         Map<String, BigInteger> expenseByCategory,
                         List<Transaction> transactions,
                         Map<Long, String> walletNames) throws IOException {
        PdfDocument document = new PdfDocument();
        try {
            Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(1f);

            Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            titlePaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

            Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            bodyPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));

            Paint boldPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            boldPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

            int pageNumber = 1;
            PdfDocument.Page page = startPage(document, pageNumber);
            Canvas canvas = page.getCanvas();
            float y = MARGIN;

            // Header Banner
            fillPaint.setColor(COLOR_GREEN);
            RectF headerRect = new RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 66);
            canvas.drawRoundRect(headerRect, 12, 12, fillPaint);

            titlePaint.setColor(Color.WHITE);
            titlePaint.setTextSize(15f);
            canvas.drawText("CashLens - Laporan Keuangan " + monthTitle, MARGIN + 16, y + 27, titlePaint);

            bodyPaint.setColor(0xFFC8E6D6);
            bodyPaint.setTextSize(10f);
            String generated = new SimpleDateFormat("d MMM yyyy, HH:mm", MainActivity.INDONESIAN).format(new Date());
            canvas.drawText("Akun: " + accountInfo + "  •  Dicetak " + generated, MARGIN + 16, y + 48, bodyPaint);
            y += 82;

            // 3 Summary Cards
            float cardGap = 10f;
            float cardW = (CONTENT_WIDTH - (cardGap * 2)) / 3f;
            float cardH = 54f;

            drawSummaryCard(canvas, fillPaint, strokePaint, bodyPaint, boldPaint,
                    MARGIN, y, cardW, cardH,
                    "Total Pemasukan", Transaction.rupiah(totalIncome), COLOR_INCOME);
            drawSummaryCard(canvas, fillPaint, strokePaint, bodyPaint, boldPaint,
                    MARGIN + cardW + cardGap, y, cardW, cardH,
                    "Total Pengeluaran", Transaction.rupiah(totalExpense), COLOR_INK);

            String budgetLabel;
            String budgetValue;
            int budgetColor;
            if (monthlyBudget <= 0) {
                budgetLabel = "Sisa Anggaran";
                budgetValue = "Belum diatur";
                budgetColor = COLOR_MUTED;
            } else {
                BigInteger diff = BigInteger.valueOf(monthlyBudget).subtract(totalExpense);
                if (diff.signum() < 0) {
                    budgetLabel = "Melebihi Anggaran";
                    budgetValue = Transaction.rupiah(diff.abs());
                    budgetColor = 0xFF8A5300;
                } else {
                    budgetLabel = "Sisa Anggaran";
                    budgetValue = Transaction.rupiah(diff);
                    budgetColor = COLOR_GREEN;
                }
            }
            drawSummaryCard(canvas, fillPaint, strokePaint, bodyPaint, boldPaint,
                    MARGIN + (cardW + cardGap) * 2, y, cardW, cardH,
                    budgetLabel, budgetValue, budgetColor);
            y += cardH + 20;

            // Category Breakdown Section
            boldPaint.setColor(COLOR_INK);
            boldPaint.setTextSize(12f);
            canvas.drawText("Rincian Pengeluaran per Kategori", MARGIN, y, boldPaint);
            y += 14;

            if (expenseByCategory.isEmpty() || totalExpense.signum() == 0) {
                bodyPaint.setColor(COLOR_MUTED);
                bodyPaint.setTextSize(10f);
                canvas.drawText("Belum ada pengeluaran tercatat pada bulan ini.", MARGIN, y + 4, bodyPaint);
                y += 20;
            } else {
                List<Map.Entry<String, BigInteger>> sorted = new ArrayList<>(expenseByCategory.entrySet());
                sorted.sort(Map.Entry.<String, BigInteger>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()));
                NumberFormat pct = NumberFormat.getPercentInstance(MainActivity.INDONESIAN);
                pct.setMaximumFractionDigits(1);

                for (Map.Entry<String, BigInteger> entry : sorted) {
                    if (y + 18 > PAGE_HEIGHT - 54) {
                        drawFooter(canvas, bodyPaint, pageNumber);
                        document.finishPage(page);
                        page = startPage(document, ++pageNumber);
                        canvas = page.getCanvas();
                        y = drawContinuationHeader(canvas, boldPaint, bodyPaint, monthTitle);
                    }
                    String share = pct.format(entry.getValue().doubleValue() / totalExpense.doubleValue());
                    bodyPaint.setColor(COLOR_INK);
                    bodyPaint.setTextSize(10f);
                    canvas.drawText(entry.getKey() + " (" + share + ")", MARGIN + 4, y + 11, bodyPaint);

                    boldPaint.setColor(COLOR_INK);
                    boldPaint.setTextSize(10f);
                    boldPaint.setTextAlign(Paint.Align.RIGHT);
                    canvas.drawText(Transaction.rupiah(entry.getValue()), PAGE_WIDTH - MARGIN - 4, y + 11, boldPaint);
                    boldPaint.setTextAlign(Paint.Align.LEFT);

                    strokePaint.setColor(COLOR_OUTLINE);
                    canvas.drawLine(MARGIN, y + 16, PAGE_WIDTH - MARGIN, y + 16, strokePaint);
                    y += 19;
                }
                y += 12;
            }

            // Transaction Table
            if (y + 50 > PAGE_HEIGHT - 54) {
                drawFooter(canvas, bodyPaint, pageNumber);
                document.finishPage(page);
                page = startPage(document, ++pageNumber);
                canvas = page.getCanvas();
                y = drawContinuationHeader(canvas, boldPaint, bodyPaint, monthTitle);
            }

            boldPaint.setColor(COLOR_INK);
            boldPaint.setTextSize(12f);
            canvas.drawText("Daftar Transaksi (" + transactions.size() + ")", MARGIN, y, boldPaint);
            y += 12;

            y = drawTableHeader(canvas, fillPaint, boldPaint, y);

            if (transactions.isEmpty()) {
                bodyPaint.setColor(COLOR_MUTED);
                bodyPaint.setTextSize(10f);
                canvas.drawText("Tidak ada transaksi pada periode ini.", MARGIN + 6, y + 14, bodyPaint);
            } else {
                float rowHeight = 20f;
                for (int i = 0; i < transactions.size(); i++) {
                    if (y + rowHeight > PAGE_HEIGHT - 48) {
                        drawFooter(canvas, bodyPaint, pageNumber);
                        document.finishPage(page);
                        page = startPage(document, ++pageNumber);
                        canvas = page.getCanvas();
                        y = drawContinuationHeader(canvas, boldPaint, bodyPaint, monthTitle);
                        y = drawTableHeader(canvas, fillPaint, boldPaint, y);
                    }
                    Transaction t = transactions.get(i);
                    if (i % 2 == 1) {
                        fillPaint.setColor(COLOR_ROW_ALT);
                        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowHeight, fillPaint);
                    }

                    String category = Transaction.displayCategory(t.category == null ? "" : t.category);
                    String title = (t.title != null && !t.title.trim().isEmpty())
                            ? t.title.trim()
                            : ((t.notes != null && !t.notes.trim().isEmpty()) ? t.notes.trim() : category);
                    String wallet = walletLabel(t, walletNames);
                    String type = t.isTransfer ? "Transfer" : (t.income ? "Masuk" : "Keluar");
                    String amount = (t.income ? "+ " : "- ") + Transaction.rupiah(t.amount);

                    float baseline = y + 13.5f;
                    bodyPaint.setTextSize(9f);
                    bodyPaint.setColor(COLOR_MUTED);
                    canvas.drawText(ellipsize(t.date == null ? "" : t.date, bodyPaint, 62), MARGIN + 6, baseline, bodyPaint);

                    bodyPaint.setColor(COLOR_INK);
                    canvas.drawText(ellipsize(title + " · " + category, bodyPaint, 194), MARGIN + 72, baseline, bodyPaint);

                    bodyPaint.setColor(COLOR_MUTED);
                    canvas.drawText(ellipsize(wallet, bodyPaint, 84), MARGIN + 272, baseline, bodyPaint);
                    canvas.drawText(type, MARGIN + 362, baseline, bodyPaint);

                    boldPaint.setTextSize(9f);
                    boldPaint.setColor(t.isTransfer ? COLOR_MUTED : (t.income ? COLOR_INCOME : COLOR_INK));
                    boldPaint.setTextAlign(Paint.Align.RIGHT);
                    canvas.drawText(amount, PAGE_WIDTH - MARGIN - 6, baseline, boldPaint);
                    boldPaint.setTextAlign(Paint.Align.LEFT);

                    strokePaint.setColor(COLOR_OUTLINE);
                    canvas.drawLine(MARGIN, y + rowHeight, PAGE_WIDTH - MARGIN, y + rowHeight, strokePaint);
                    y += rowHeight;
                }
            }

            drawFooter(canvas, bodyPaint, pageNumber);
            document.finishPage(page);
            document.writeTo(out);
            out.flush();
        } finally {
            document.close();
        }
    }

    private static PdfDocument.Page startPage(PdfDocument doc, int pageNumber) {
        PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create();
        return doc.startPage(info);
    }

    private static float drawContinuationHeader(Canvas canvas, Paint boldPaint, Paint bodyPaint, String monthTitle) {
        boldPaint.setColor(COLOR_GREEN);
        boldPaint.setTextSize(11f);
        canvas.drawText("CashLens - Laporan Keuangan " + monthTitle + " (Lanjutan)", MARGIN, MARGIN + 10, boldPaint);
        bodyPaint.setColor(COLOR_OUTLINE);
        canvas.drawLine(MARGIN, MARGIN + 18, PAGE_WIDTH - MARGIN, MARGIN + 18, bodyPaint);
        return MARGIN + 30;
    }

    private static float drawTableHeader(Canvas canvas, Paint fillPaint, Paint boldPaint, float y) {
        fillPaint.setColor(COLOR_MINT);
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22, fillPaint);

        boldPaint.setColor(COLOR_GREEN);
        boldPaint.setTextSize(9f);
        float baseline = y + 14.5f;
        canvas.drawText("Tanggal", MARGIN + 6, baseline, boldPaint);
        canvas.drawText("Judul / Kategori", MARGIN + 72, baseline, boldPaint);
        canvas.drawText("Dompet", MARGIN + 272, baseline, boldPaint);
        canvas.drawText("Jenis", MARGIN + 362, baseline, boldPaint);
        boldPaint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText("Nominal", PAGE_WIDTH - MARGIN - 6, baseline, boldPaint);
        boldPaint.setTextAlign(Paint.Align.LEFT);
        return y + 22;
    }

    private static void drawSummaryCard(Canvas canvas, Paint fillPaint, Paint strokePaint,
                                        Paint bodyPaint, Paint boldPaint,
                                        float x, float y, float w, float h,
                                        String label, String value, int valueColor) {
        RectF rect = new RectF(x, y, x + w, y + h);
        fillPaint.setColor(Color.WHITE);
        canvas.drawRoundRect(rect, 10, 10, fillPaint);
        strokePaint.setColor(COLOR_OUTLINE);
        canvas.drawRoundRect(rect, 10, 10, strokePaint);

        bodyPaint.setColor(COLOR_MUTED);
        bodyPaint.setTextSize(9.5f);
        canvas.drawText(label, x + 10, y + 20, bodyPaint);

        boldPaint.setColor(valueColor);
        boldPaint.setTextSize(12f);
        canvas.drawText(ellipsize(value, boldPaint, w - 20), x + 10, y + 40, boldPaint);
    }

    private static void drawFooter(Canvas canvas, Paint bodyPaint, int pageNumber) {
        bodyPaint.setColor(COLOR_MUTED);
        bodyPaint.setTextSize(9f);
        bodyPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("Halaman " + pageNumber + "  •  CashLens", PAGE_WIDTH / 2f, PAGE_HEIGHT - 20, bodyPaint);
        bodyPaint.setTextAlign(Paint.Align.LEFT);
    }

    private static String ellipsize(String text, Paint paint, float maxWidth) {
        if (text == null) return "";
        if (paint.measureText(text) <= maxWidth) return text;
        String ellipsis = "…";
        int len = text.length();
        while (len > 1 && paint.measureText(text, 0, len) + paint.measureText(ellipsis) > maxWidth) {
            len--;
        }
        return text.substring(0, len) + ellipsis;
    }

    private static String walletLabel(Transaction t, Map<Long, String> walletNames) {
        if (walletNames != null) {
            String name = walletNames.get(t.walletId);
            if (name != null && !name.isEmpty()) return name;
        }
        return "Card".equals(t.method) ? "Kartu" : "Tunai";
    }
}
