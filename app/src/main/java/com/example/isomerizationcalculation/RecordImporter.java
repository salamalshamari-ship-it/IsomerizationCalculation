package com.example.isomerizationcalculation;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Turns the rows of the cumulative Excel sheet back into {@link SummaryRecord}s: column 1 is the
 * date and time, then the 14 figures in the order of {@link SummaryRecord#HEADERS}. Rows whose
 * first cell is not a date (the header, titles, empty rows) are skipped. No Android dependencies.
 */
final class RecordImporter {

    private static final String[] DATE_FORMATS = {
            "yyyy-MM-dd HH:mm", "yyyy-MM-dd HH:mm:ss", "yyyy/MM/dd HH:mm", "dd/MM/yyyy HH:mm",
            "yyyy-MM-dd", "yyyy/MM/dd", "dd/MM/yyyy"
    };

    private RecordImporter() {}

    static List<SummaryRecord> fromRows(List<String[]> rows) {
        List<SummaryRecord> out = new ArrayList<>();
        for (String[] row : rows) {
            if (row.length < 2) continue;
            long time = parseDate(row[0]);
            if (time < 0) continue;
            double[] v = new double[14];
            boolean any = false;
            for (int i = 0; i < 14; i++) {
                if (i + 1 < row.length) {
                    double d = number(row[i + 1]);
                    if (!Double.isNaN(d)) {
                        v[i] = d;
                        any = true;
                    }
                }
            }
            if (!any) continue;
            out.add(new SummaryRecord(time, v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8],
                    v[9], v[10], v[11], v[12], v[13]));
        }
        Collections.sort(out, new Comparator<SummaryRecord>() {
            @Override
            public int compare(SummaryRecord a, SummaryRecord b) {
                return Long.compare(a.savedAt, b.savedAt);
            }
        });
        return out;
    }

    /** Milliseconds since 1970, or -1 when the text is not a date. */
    static long parseDate(String s) {
        if (s == null) return -1;
        String t = s.trim();
        if (t.isEmpty()) return -1;
        for (String f : DATE_FORMATS) {
            SimpleDateFormat fmt = new SimpleDateFormat(f, Locale.US);
            fmt.setLenient(false);
            try {
                return fmt.parse(t).getTime();
            } catch (ParseException ignored) {
                // try the next format
            }
        }
        // An Excel date stored as a number (days since 1899-12-30).
        double serial = number(t);
        if (!Double.isNaN(serial) && serial > 20000 && serial < 80000) {
            long utc = Math.round((serial - 25569.0) * 86400000.0);
            return utc - TimeZone.getDefault().getOffset(utc);
        }
        return -1;
    }

    private static double number(String s) {
        if (s == null) return Double.NaN;
        String t = s.trim().replace(',', '.');
        if (t.isEmpty()) return Double.NaN;
        try {
            double d = Double.parseDouble(t);
            return Double.isInfinite(d) ? Double.NaN : d;
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }
}
