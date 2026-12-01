package com.example.isomerizationcalculation;

import java.util.Locale;
import java.util.regex.Pattern;

/** Parsing and formatting of the numbers typed by the user. No Android dependencies. */
final class Num {

    private static final Pattern PLAIN_NUMBER = Pattern.compile("-?(\\d+\\.?\\d*|\\.\\d+)");

    private Num() {}

    /** True when the field is empty or contains only spaces. */
    static boolean isBlank(CharSequence s) {
        return s == null || s.toString().trim().isEmpty();
    }

    /**
     * Turns what the keyboard produced into a plain ASCII number:
     * Arabic-Indic digits (٠-٩, ۰-۹) become 0-9, and the Arabic decimal mark (٫) or a comma
     * becomes a dot. Spaces and the Arabic thousands mark (٬) are dropped.
     */
    static String normalize(CharSequence s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0660' && c <= '\u0669') {
                out.append((char) ('0' + (c - '\u0660')));
            } else if (c >= '\u06F0' && c <= '\u06F9') {
                out.append((char) ('0' + (c - '\u06F0')));
            } else if (c == '\u066B' || c == ',') {
                out.append('.');
            } else if (c == '\u066C' || Character.isWhitespace(c)) {
                // dropped
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** Value of the text, or 0 when it is empty or not a valid number. */
    static double parse(CharSequence s) {
        String t = normalize(s);
        if (t.isEmpty() || !PLAIN_NUMBER.matcher(t).matches()) return 0;
        try {
            return Double.parseDouble(t);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Fixed number of decimals with a dot separator, whatever the phone language is. */
    static String fixed(double value, int decimals) {
        return String.format(Locale.US, "%." + decimals + "f", value);
    }
}
