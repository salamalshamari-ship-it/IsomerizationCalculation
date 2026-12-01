package com.example.isomerizationcalculation;

import android.content.Context;
import android.graphics.Typeface;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import java.util.Locale;

/**
 * Builds the monospace "heading + label/value rows" block used inside the result cards
 * (Production and Summary), so both screens look the same.
 */
final class ResultText {

    private final SpannableStringBuilder b = new SpannableStringBuilder();
    private final int colorInk;
    private final int colorMuted;
    private final int colorAccent;
    private final String labelFormat;
    private final String valueFormat;

    ResultText(Context ctx, int labelWidth, int valueWidth) {
        colorInk = ctx.getColor(R.color.ink);
        colorMuted = ctx.getColor(R.color.ink_muted);
        colorAccent = ctx.getColor(R.color.accent);
        labelFormat = "%-" + labelWidth + "s";
        valueFormat = "%" + valueWidth + "s";
    }

    ResultText heading(String text) {
        int start = b.length();
        b.append(text).append('\n');
        b.setSpan(new StyleSpan(Typeface.BOLD), start, b.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setSpan(new ForegroundColorSpan(colorMuted), start, b.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        return this;
    }

    ResultText row(String label, String value) {
        int start = b.length();
        b.append(String.format(Locale.US, labelFormat, label));
        b.setSpan(new ForegroundColorSpan(colorInk), start, b.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        start = b.length();
        b.append(String.format(Locale.US, valueFormat, value));
        b.setSpan(new ForegroundColorSpan(colorAccent), start, b.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setSpan(new StyleSpan(Typeface.BOLD), start, b.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.append('\n');
        return this;
    }

    /** A row with the unit after the value, in the muted colour: "label   value unit". */
    ResultText row(String label, String value, String unit) {
        row(label, value);
        // row() ended with a line break; put the unit before it.
        int end = b.length() - 1;
        int start = end;
        b.insert(end, " " + unit);
        b.setSpan(new ForegroundColorSpan(colorMuted), start, end + 1 + unit.length(),
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        return this;
    }

    /** An empty line between two blocks. */
    ResultText gap() {
        b.append('\n');
        return this;
    }

    CharSequence build() {
        SpannableStringBuilder out = new SpannableStringBuilder(b);
        int n = out.length();
        if (n > 0 && out.charAt(n - 1) == '\n') out.delete(n - 1, n);
        return out;
    }
}
