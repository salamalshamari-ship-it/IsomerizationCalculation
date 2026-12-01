package com.example.isomerizationcalculation;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * A smooth line chart (a curve, not bars) of the values saved over time. Points are spaced evenly
 * in saving order. Touching the chart selects the nearest point and shows its date and value;
 * the latest point is selected by default. Colours come from the app's colour resources, so the
 * chart follows the light and dark themes.
 */
public final class TrendChartView extends View {

    private double[] values = new double[0];
    private long[] times = new long[0];
    private String unit = "";
    private int selected = -1;
    /** True when the last point is the figure typed now and not yet saved. */
    private boolean lastIsCurrent;
    /** The geometry is rebuilt at the next draw, when the view has its real size. */
    private boolean dirty = true;

    // Geometry, rebuilt whenever the size or the data changes.
    private float left, right, top, bottom;
    private float[] px = new float[0];
    private float[] py = new float[0];
    private final Path curve = new Path();
    private double axisLow, axisHigh, axisStep;
    private int axisDecimals;

    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint guidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tipText = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final int colorAccent;
    private final int colorSurface;
    private final SimpleDateFormat tipFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
    private final SimpleDateFormat dayFormat = new SimpleDateFormat("MM-dd", Locale.US);

    private float downX, downY;

    public TrendChartView(Context context) {
        this(context, null);
    }

    public TrendChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        colorAccent = context.getColor(R.color.accent);
        colorSurface = context.getColor(R.color.surface);

        gridPaint.setColor(context.getColor(R.color.outline));
        gridPaint.setStrokeWidth(dp(1));
        gridPaint.setStyle(Paint.Style.STROKE);

        linePaint.setColor(colorAccent);
        linePaint.setStrokeWidth(dp(2.5f));
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        linePaint.setStrokeCap(Paint.Cap.ROUND);

        guidePaint.setColor(colorAccent);
        guidePaint.setAlpha(110);
        guidePaint.setStrokeWidth(dp(1));

        axisText.setColor(context.getColor(R.color.ink_muted));
        axisText.setTextSize(sp(11));

        tipText.setColor(context.getColor(R.color.ink));
        tipText.setTextSize(sp(13));
        tipText.setFakeBoldText(true);
        tipText.setTextAlign(Paint.Align.CENTER);
    }

    /**
     * @param values the figures, oldest first
     * @param times  when each was saved (milliseconds), same length as values
     * @param unit   shown after the value in the selected-point label, may be empty
     * @param lastIsCurrent whether the last point is the current, unsaved figure
     */
    public void setData(double[] values, long[] times, String unit, boolean lastIsCurrent) {
        this.lastIsCurrent = lastIsCurrent;
        this.values = values == null ? new double[0] : values.clone();
        this.times = times == null ? new long[0] : times.clone();
        this.unit = unit == null ? "" : unit;
        this.selected = this.values.length - 1;
        dirty = true;
        updateDescription();
        invalidate();
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private float sp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics());
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        dirty = true;
    }

    private String axisLabel(double v) {
        return Num.fixed(v, axisDecimals);
    }

    /** Works out the axis, the point positions and the smooth path for the current size and data. */
    private void rebuild() {
        curve.reset();
        int n = Math.min(values.length, times.length);
        if (n == 0 || getWidth() == 0 || getHeight() == 0) {
            px = new float[0];
            py = new float[0];
            return;
        }

        double min = values[0], max = values[0];
        for (int i = 1; i < n; i++) {
            min = Math.min(min, values[i]);
            max = Math.max(max, values[i]);
        }
        double[] axis = Curve.niceBounds(min, max, 4);
        axisLow = axis[0];
        axisHigh = axis[1];
        axisStep = axis[2];
        axisDecimals = Curve.decimalsFor(axisStep);

        float labelWidth = 0;
        for (double v = axisLow; v <= axisHigh + axisStep / 2; v += axisStep) {
            labelWidth = Math.max(labelWidth, axisText.measureText(axisLabel(v)));
        }
        left = labelWidth + dp(12);
        right = getWidth() - dp(12);
        top = dp(30);               // room for the selected-point label
        bottom = getHeight() - dp(26); // room for the date labels

        px = new float[n];
        py = new float[n];
        double span = axisHigh - axisLow;
        for (int i = 0; i < n; i++) {
            px[i] = n == 1 ? (left + right) / 2f : left + (right - left) * i / (n - 1f);
            py[i] = (float) (bottom - (values[i] - axisLow) / span * (bottom - top));
        }

        curve.moveTo(px[0], py[0]);
        if (n >= 2) {
            double[] xs = new double[n];
            double[] ys = new double[n];
            for (int i = 0; i < n; i++) {
                xs[i] = px[i];
                ys[i] = py[i];
            }
            double[] m = Curve.tangents(xs, ys);
            for (int i = 0; i < n - 1; i++) {
                float dx = px[i + 1] - px[i];
                curve.cubicTo(px[i] + dx / 3f, (float) (py[i] + m[i] * dx / 3.0),
                        px[i + 1] - dx / 3f, (float) (py[i + 1] - m[i + 1] * dx / 3.0),
                        px[i + 1], py[i + 1]);
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (dirty && getWidth() > 0 && getHeight() > 0) {
            rebuild();
            dirty = false;
        }
        int n = px.length;
        if (n == 0) {
            axisText.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(getContext().getString(R.string.iso_trend_chart_empty),
                    getWidth() / 2f, getHeight() / 2f, axisText);
            return;
        }

        // Grid and value axis.
        axisText.setTextAlign(Paint.Align.RIGHT);
        for (double v = axisLow; v <= axisHigh + axisStep / 2; v += axisStep) {
            float y = (float) (bottom - (v - axisLow) / (axisHigh - axisLow) * (bottom - top));
            canvas.drawLine(left, y, right, y, gridPaint);
            canvas.drawText(axisLabel(v), left - dp(6), y + sp(4), axisText);
        }

        // Date axis: first and last saved record.
        axisText.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(dayFormat.format(new Date(times[0])), left, getHeight() - dp(6), axisText);
        if (n > 1) {
            axisText.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(lastIsCurrent ? getContext().getString(R.string.iso_trend_now_short)
                    : dayFormat.format(new Date(times[n - 1])), right, getHeight() - dp(6), axisText);
        }

        // The curve.
        if (n >= 2) canvas.drawPath(curve, linePaint);

        // Points: all of them while there are few, otherwise only the selected one.
        float r = dp(3.5f);
        if (n <= 40) {
            for (int i = 0; i < n; i++) {
                if (i == selected) continue;
                dotPaint.setStyle(Paint.Style.FILL);
                dotPaint.setColor(colorSurface);
                canvas.drawCircle(px[i], py[i], r, dotPaint);
                dotPaint.setStyle(Paint.Style.STROKE);
                dotPaint.setStrokeWidth(dp(2));
                dotPaint.setColor(colorAccent);
                canvas.drawCircle(px[i], py[i], r, dotPaint);
            }
        }
        if (selected >= 0 && selected < n) {
            canvas.drawLine(px[selected], top, px[selected], bottom, guidePaint);
            dotPaint.setStyle(Paint.Style.FILL);
            dotPaint.setColor(colorAccent);
            canvas.drawCircle(px[selected], py[selected], r * 1.6f, dotPaint);

            String tip = pointLabel(selected);
            canvas.drawText(tip, getWidth() / 2f, dp(18), tipText);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (px.length == 0) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                select(e.getX());
                return true;
            case MotionEvent.ACTION_MOVE:
                // A horizontal drag moves along the curve; a vertical one still scrolls the page.
                if (Math.abs(e.getX() - downX) > Math.abs(e.getY() - downY)) {
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    select(e.getX());
                }
                return true;
            case MotionEvent.ACTION_UP:
                performClick();
                return true;
            default:
                return true;
        }
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void select(float x) {
        int best = 0;
        float bestDistance = Float.MAX_VALUE;
        for (int i = 0; i < px.length; i++) {
            float d = Math.abs(px[i] - x);
            if (d < bestDistance) {
                bestDistance = d;
                best = i;
            }
        }
        if (best != selected) {
            selected = best;
            updateDescription();
            invalidate();
        }
    }

    private void updateDescription() {
        if (selected < 0 || selected >= values.length || selected >= times.length) {
            setContentDescription(null);
            return;
        }
        setContentDescription(pointLabel(selected));
    }

    /** "date   value unit" for a point; the unsaved current point says so instead of a date. */
    private String pointLabel(int i) {
        String when = lastIsCurrent && i == values.length - 1
                ? getContext().getString(R.string.iso_trend_now)
                : tipFormat.format(new Date(times[i]));
        return when + "   " + Num.fixed(values[i], 4) + (unit.isEmpty() ? "" : " " + unit);
    }
}
