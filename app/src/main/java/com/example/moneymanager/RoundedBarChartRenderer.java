package com.example.moneymanager;

import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.RectF;

import com.github.mikephil.charting.animation.ChartAnimator;
import com.github.mikephil.charting.buffer.BarBuffer;
import com.github.mikephil.charting.interfaces.dataprovider.BarDataProvider;
import com.github.mikephil.charting.interfaces.datasets.IBarDataSet;
import com.github.mikephil.charting.renderer.BarChartRenderer;
import com.github.mikephil.charting.utils.Transformer;
import com.github.mikephil.charting.utils.ViewPortHandler;

public class RoundedBarChartRenderer extends BarChartRenderer {

    private final float cornerRadius;
    private final Path barPath = new Path();
    private final RectF barRect = new RectF();
    private final float[] radii = new float[8];

    public RoundedBarChartRenderer(BarDataProvider chart, ChartAnimator animator,
                                   ViewPortHandler viewPortHandler, float cornerRadius) {
        super(chart, animator, viewPortHandler);
        this.cornerRadius = cornerRadius;
    }

    @Override
    protected void drawDataSet(Canvas c, IBarDataSet dataSet, int index) {
        Transformer trans = mChart.getTransformer(dataSet.getAxisDependency());
        float phaseX = mAnimator.getPhaseX();
        float phaseY = mAnimator.getPhaseY();

        BarBuffer buffer = mBarBuffers[index];
        buffer.setPhases(phaseX, phaseY);
        buffer.setDataSet(index);
        buffer.setInverted(mChart.isInverted(dataSet.getAxisDependency()));
        buffer.setBarWidth(mChart.getBarData().getBarWidth());
        buffer.feed(dataSet);
        trans.pointValuesToPixel(buffer.buffer);

        boolean singleColor = dataSet.getColors().size() == 1;
        if (singleColor) {
            mRenderPaint.setColor(dataSet.getColor());
        }

        for (int j = 0; j < buffer.size(); j += 4) {
            float left = buffer.buffer[j];
            float top = buffer.buffer[j + 1];
            float right = buffer.buffer[j + 2];
            float bottom = buffer.buffer[j + 3];

            if (!mViewPortHandler.isInBoundsLeft(right)) continue;
            if (!mViewPortHandler.isInBoundsRight(left)) break;
            if (bottom - top <= 0.5f) continue;

            if (!singleColor) {
                mRenderPaint.setColor(dataSet.getColor(j / 4));
            }

            float maxRadius = Math.min((right - left) / 2f, bottom - top);
            float r = Math.min(cornerRadius, maxRadius);
            barRect.set(left, top, right, bottom);
            radii[0] = r;
            radii[1] = r;
            radii[2] = r;
            radii[3] = r;
            radii[4] = 0f;
            radii[5] = 0f;
            radii[6] = 0f;
            radii[7] = 0f;

            barPath.reset();
            barPath.addRoundRect(barRect, radii, Path.Direction.CW);
            c.drawPath(barPath, mRenderPaint);
        }
    }
}
