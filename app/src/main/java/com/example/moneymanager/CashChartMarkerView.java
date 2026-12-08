package com.example.moneymanager;

import android.annotation.SuppressLint;
import android.content.Context;
import android.widget.TextView;

import com.github.mikephil.charting.components.MarkerView;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.highlight.Highlight;
import com.github.mikephil.charting.utils.MPPointF;

import java.math.BigInteger;

@SuppressLint("ViewConstructor")
public class CashChartMarkerView extends MarkerView {

    private final TextView tvMonth;
    private final TextView tvAmount;
    private final String[] monthLabels;
    private final BigInteger[] amounts;
    private final float verticalGapPx;

    public CashChartMarkerView(Context context, String[] monthLabels, BigInteger[] amounts) {
        super(context, R.layout.view_chart_marker);
        this.monthLabels = monthLabels;
        this.amounts = amounts;
        this.verticalGapPx = 8f * context.getResources().getDisplayMetrics().density;
        tvMonth = findViewById(R.id.markerMonth);
        tvAmount = findViewById(R.id.markerAmount);
    }

    @Override
    public void refreshContent(Entry e, Highlight highlight) {
        int index = Math.round(e.getX());
        if (index >= 0 && index < monthLabels.length && index < amounts.length) {
            tvMonth.setText(monthLabels[index]);
            tvAmount.setText(Transaction.rupiah(amounts[index]));
        }
        super.refreshContent(e, highlight);
    }

    @Override
    public MPPointF getOffset() {
        return new MPPointF(-(getWidth() / 2f), -getHeight() - verticalGapPx);
    }
}
