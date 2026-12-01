package com.example.isomerizationcalculation;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.Uri;
import android.text.InputType;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.button.MaterialButton;
import java.io.IOException;
import java.util.Locale;

/**
 * Full-screen editor shown before a lab photo is read: rotate by an exact angle (typed, nudged in
 * 0.1 degree steps, or with the slider) and crop around the table. The picture is rotated first,
 * then the crop rectangle is drawn on the straightened picture; the grid inside it helps line the
 * rows of the report up with the horizontal lines.
 */
final class ImageEditor {

    interface Callback {
        void onDone(Bitmap bitmap);
        void onError(String message);
    }

    /** Longest side of the picture while editing, and of the result. */
    private static final int MAX_SIDE = 3000;

    private final AppCompatActivity activity;
    private final Callback callback;
    private final int[] pixels;
    private final int width;
    private final int height;

    private final Dialog dialog;
    private final CropView cropView;
    private final EditText angleField;
    private final SeekBar slider;

    /** Angle = quarter * 90 + fine, with fine in [-45, 45] so the slider never jumps. */
    private int quarter = 0;
    private double fine = 0;
    private boolean updating = false;

    static void show(AppCompatActivity activity, Uri uri, Callback callback) {
        Bitmap bitmap;
        try {
            bitmap = decode(activity, uri);
        } catch (IOException | RuntimeException e) {
            callback.onError(String.valueOf(e.getMessage()));
            return;
        }
        new ImageEditor(activity, bitmap, callback).dialog.show();
    }

    /** Decodes the picture upright (EXIF orientation applied) and no larger than MAX_SIDE. */
    private static Bitmap decode(Context ctx, Uri uri) throws IOException {
        ImageDecoder.Source source = ImageDecoder.createSource(ctx.getContentResolver(), uri);
        return ImageDecoder.decodeBitmap(source, (decoder, info, src) -> {
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            int longest = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
            int sample = 1;
            while (longest / sample > MAX_SIDE) sample++;
            if (sample > 1) decoder.setTargetSampleSize(sample);
        });
    }

    private ImageEditor(AppCompatActivity activity, Bitmap bitmap, Callback callback) {
        this.activity = activity;
        this.callback = callback;
        this.width = bitmap.getWidth();
        this.height = bitmap.getHeight();
        this.pixels = new int[width * height];
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height);

        cropView = new CropView(activity, bitmap);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF121212);

        TextView hint = new TextView(activity);
        hint.setText(activity.getString(R.string.iso_edit_hint));
        hint.setTextColor(Color.WHITE);
        hint.setTextSize(12);
        hint.setPadding(dp(12), dp(8), dp(12), dp(4));
        root.addView(hint, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        root.addView(cropView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(8), dp(4), dp(8), dp(8));
        root.addView(panel, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // Exact angle: -1, -0.1, [typed value], +0.1, +1.
        angleField = new EditText(activity);
        angleField.setTextColor(Color.WHITE);
        angleField.setTextSize(16);
        angleField.setSingleLine(true);
        angleField.setGravity(android.view.Gravity.CENTER);
        angleField.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        angleField.setImeOptions(EditorInfo.IME_ACTION_DONE);
        angleField.setOnEditorActionListener((v, actionId, event) -> {
            applyTypedAngle();
            return false;
        });
        angleField.setOnFocusChangeListener((v, focused) -> {
            if (!focused) applyTypedAngle();
        });

        LinearLayout angleRow = row(panel);
        angleRow.addView(smallButton("−1°", () -> nudge(-1)), weight(1f));
        angleRow.addView(smallButton("−0.1°", () -> nudge(-0.1)), weight(1f));
        angleRow.addView(angleField, weight(1.5f));
        angleRow.addView(smallButton("+0.1°", () -> nudge(0.1)), weight(1f));
        angleRow.addView(smallButton("+1°", () -> nudge(1)), weight(1f));

        slider = new SeekBar(activity);
        slider.setMax(900); // -45.0 .. +45.0 in tenths of a degree
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser || updating) return;
                fine = progress / 10.0 - 45.0;
                refresh();
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        panel.addView(slider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout turnRow = row(panel);
        turnRow.addView(smallButton("↺ 90°", () -> turn(-1)), weight(1f));
        turnRow.addView(smallButton("↻ 90°", () -> turn(1)), weight(1f));
        turnRow.addView(smallButton(activity.getString(R.string.iso_edit_reset), () -> {
            angleField.clearFocus();
            quarter = 0;
            fine = 0;
            refresh();
        }), weight(1f));

        LinearLayout endRow = row(panel);
        MaterialButton cancel = smallButton(activity.getString(R.string.iso_edit_cancel), this::cancel);
        MaterialButton read = new MaterialButton(activity);
        read.setText(activity.getString(R.string.iso_edit_read));
        read.setOnClickListener(v -> finish());
        endRow.addView(cancel, weight(1f));
        endRow.addView(read, weight(1f));

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        dialog = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        refresh();
    }

    // ----- angle -----

    private double angle() {
        return quarter * 90.0 + fine;
    }

    /** Moves the fine angle, carrying over into quarter turns past +-45 degrees. */
    private void nudge(double delta) {
        commitTyped();
        fine = Math.round((fine + delta) * 100.0) / 100.0;
        carry();
        refresh();
    }

    private void turn(int quarters) {
        commitTyped();
        quarter = wrapQuarter(quarter + quarters);
        refresh();
    }

    /** A value typed in the field counts even if a button is pressed before the field loses focus. */
    private void commitTyped() {
        if (angleField.hasFocus()) applyTypedAngle();
    }

    private void carry() {
        while (fine > 45.0) { fine -= 90.0; quarter = wrapQuarter(quarter + 1); }
        while (fine < -45.0) { fine += 90.0; quarter = wrapQuarter(quarter - 1); }
    }

    private static int wrapQuarter(int q) {
        return ((q + 1) % 4 + 4) % 4 - 1; // -1, 0, 1 or 2
    }

    /** Takes the typed total angle (any value) and splits it into quarter + fine. */
    private void applyTypedAngle() {
        double total;
        try {
            total = Double.parseDouble(Num.normalize(angleField.getText()));
        } catch (NumberFormatException e) {
            refresh(); // not a number: put the real angle back
            return;
        }
        total = ImageGeometry.normalize(total);
        int q = (int) Math.round(total / 90.0);
        quarter = wrapQuarter(q);
        fine = Math.round((total - q * 90.0) * 100.0) / 100.0;
        refresh();
    }

    /** Shows the current angle everywhere and redraws the picture (the crop starts again). */
    private void refresh() {
        updating = true;
        slider.setProgress((int) Math.round((fine + 45.0) * 10.0));
        double shown = ImageGeometry.normalize(angle());
        String text = String.format(Locale.US, "%.2f", shown);
        if (!text.equals(angleField.getText().toString())) angleField.setText(text);
        cropView.setAngle(angle());
        updating = false;
    }

    // ----- finishing -----

    private void cancel() {
        dialog.dismiss();
    }

    private void finish() {
        commitTyped();
        double[] crop = cropView.cropInSource(); // left, top, width, height in rotated space
        double angle = angle();
        dialog.dismiss();
        new Thread(() -> {
            try {
                double step = Math.max(1.0, Math.max(crop[2], crop[3]) / MAX_SIDE);
                int ow = (int) Math.max(1, Math.round(crop[2] / step));
                int oh = (int) Math.max(1, Math.round(crop[3] / step));
                int[] out = ImageGeometry.render(pixels, width, height, angle,
                        crop[0], crop[1], step, ow, oh);
                Bitmap result = Bitmap.createBitmap(out, ow, oh, Bitmap.Config.ARGB_8888);
                activity.runOnUiThread(() -> callback.onDone(result));
            } catch (Throwable t) {
                activity.runOnUiThread(() -> callback.onError(String.valueOf(t.getMessage())));
            }
        }).start();
    }

    // ----- small view helpers -----

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    private LinearLayout row(LinearLayout parent) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        parent.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private static LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, w);
    }

    private MaterialButton smallButton(String label, Runnable action) {
        MaterialButton b = new MaterialButton(activity, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(label);
        b.setTextSize(13);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    // ----- the picture with its crop rectangle -----

    private static final class CropView extends View {
        private static final int LEFT = 1, TOP = 2, RIGHT = 4, BOTTOM = 8, MOVE = 16;

        private final Bitmap bitmap;
        private final RectF crop = new RectF();
        private final RectF limits = new RectF();
        private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Paint dimPaint = new Paint();
        private final Paint linePaint = new Paint();
        private final Paint gridPaint = new Paint();
        private final Paint handlePaint = new Paint();
        private final float pad, slop, minSize, handle;

        private double angle = 0;
        private float scale = 1f, centreX, centreY;
        private int mode = 0;
        private float lastX, lastY;

        CropView(Context ctx, Bitmap bitmap) {
            super(ctx);
            this.bitmap = bitmap;
            float density = ctx.getResources().getDisplayMetrics().density;
            pad = 12 * density;
            slop = 28 * density;
            minSize = 48 * density;
            handle = 9 * density;
            dimPaint.setColor(0x99000000);
            linePaint.setColor(0xFFFFC107);
            linePaint.setStyle(Paint.Style.STROKE);
            linePaint.setStrokeWidth(2 * density);
            gridPaint.setColor(0x66FFFFFF);
            gridPaint.setStyle(Paint.Style.STROKE);
            gridPaint.setStrokeWidth(1);
            handlePaint.setColor(0xFFFFC107);
        }

        void setAngle(double deg) {
            angle = deg;
            layoutPicture();
            invalidate();
        }

        /** Left, top, width and height of the crop in rotated space (source pixels). */
        double[] cropInSource() {
            return new double[]{
                    (crop.left - centreX) / scale, (crop.top - centreY) / scale,
                    crop.width() / scale, crop.height() / scale};
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            layoutPicture();
        }

        /** Fits the rotated picture in the view and starts the crop around all of it. */
        private void layoutPicture() {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            limits.set(pad, pad, w - pad, h - pad);
            scale = (float) ImageGeometry.fitScale(bitmap.getWidth(), bitmap.getHeight(), angle,
                    limits.width(), limits.height());
            centreX = w / 2f;
            centreY = h / 2f;
            double[] box = ImageGeometry.rotatedSize(bitmap.getWidth(), bitmap.getHeight(), angle);
            float halfW = (float) (box[0] * scale / 2), halfH = (float) (box[1] * scale / 2);
            crop.set(centreX - halfW, centreY - halfH, centreX + halfW, centreY + halfH);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            canvas.drawColor(0xFF1E1E1E);
            canvas.save();
            canvas.translate(centreX, centreY);
            canvas.rotate((float) angle);
            canvas.scale(scale, scale);
            canvas.translate(-bitmap.getWidth() / 2f, -bitmap.getHeight() / 2f);
            canvas.drawBitmap(bitmap, 0f, 0f, bitmapPaint);
            canvas.restore();

            // Darken everything outside the crop.
            float w = getWidth(), h = getHeight();
            canvas.drawRect(0, 0, w, crop.top, dimPaint);
            canvas.drawRect(0, crop.bottom, w, h, dimPaint);
            canvas.drawRect(0, crop.top, crop.left, crop.bottom, dimPaint);
            canvas.drawRect(crop.right, crop.top, w, crop.bottom, dimPaint);

            // A fine grid to compare the rows of the report with.
            int cells = 10;
            for (int i = 1; i < cells; i++) {
                float x = crop.left + crop.width() * i / cells;
                float y = crop.top + crop.height() * i / cells;
                canvas.drawLine(x, crop.top, x, crop.bottom, gridPaint);
                canvas.drawLine(crop.left, y, crop.right, y, gridPaint);
            }
            canvas.drawRect(crop, linePaint);
            drawHandle(canvas, crop.left, crop.top);
            drawHandle(canvas, crop.right, crop.top);
            drawHandle(canvas, crop.left, crop.bottom);
            drawHandle(canvas, crop.right, crop.bottom);
        }

        private void drawHandle(Canvas canvas, float x, float y) {
            canvas.drawRect(x - handle, y - handle, x + handle, y + handle, handlePaint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    mode = hitTest(e.getX(), e.getY());
                    lastX = e.getX();
                    lastY = e.getY();
                    return mode != 0;
                case MotionEvent.ACTION_MOVE:
                    if (mode == 0) return false;
                    drag(e.getX() - lastX, e.getY() - lastY);
                    lastX = e.getX();
                    lastY = e.getY();
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    mode = 0;
                    return true;
                default:
                    return false;
            }
        }

        /** Which edges (or the whole rectangle) a touch at (x, y) grabs. */
        private int hitTest(float x, float y) {
            boolean inX = x >= crop.left - slop && x <= crop.right + slop;
            boolean inY = y >= crop.top - slop && y <= crop.bottom + slop;
            float dl = Math.abs(x - crop.left), dr = Math.abs(x - crop.right);
            float dt = Math.abs(y - crop.top), db = Math.abs(y - crop.bottom);
            int m = 0;
            if (inY && dl <= slop && dl <= dr) m |= LEFT;
            if (inY && dr <= slop && dr < dl) m |= RIGHT;
            if (inX && dt <= slop && dt <= db) m |= TOP;
            if (inX && db <= slop && db < dt) m |= BOTTOM;
            if (m == 0 && crop.contains(x, y)) m = MOVE;
            return m;
        }

        private void drag(float dx, float dy) {
            if (mode == MOVE) {
                float nx = clamp(crop.left + dx, limits.left, limits.right - crop.width());
                float ny = clamp(crop.top + dy, limits.top, limits.bottom - crop.height());
                crop.offsetTo(nx, ny);
                return;
            }
            if ((mode & LEFT) != 0) crop.left = clamp(crop.left + dx, limits.left, crop.right - minSize);
            if ((mode & RIGHT) != 0) crop.right = clamp(crop.right + dx, crop.left + minSize, limits.right);
            if ((mode & TOP) != 0) crop.top = clamp(crop.top + dy, limits.top, crop.bottom - minSize);
            if ((mode & BOTTOM) != 0) crop.bottom = clamp(crop.bottom + dy, crop.top + minSize, limits.bottom);
        }

        private static float clamp(float v, float lo, float hi) {
            return Math.max(lo, Math.min(hi, v));
        }
    }
}
