package com.example.isomerizationcalculation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Reads the GC lab report (Peak#, Cmpd Name, Ret. Time, Area%) from text rows. Each row is one
 * line of the report, e.g. "3 IC5 2.194 20.8261". No Android dependencies.
 *
 * Rules:
 * - a leading whole number is the peak number and is ignored;
 * - the name is the text before the first number with 3 or 4 decimals (retention time / area);
 * - the value is the last such number in the row (the Area%);
 * - P7+ is the N-HEP-C7 row, and N7+ is the "C7" group value.
 */
final class GcParser {

    /** Number of fields the app fills from the report (before the extra C7+ copy). */
    static final int TOTAL = 15;

    /** Keys shared with the app's input fields. */
    static final String[] KEYS = {
            "ic4", "nc4", "ic5", "nc5", "cp", "22dmb", "23dmb", "2mp", "3mp", "nc6",
            "mcp", "benzene", "chx", "p7plus", "n7plus"
    };

    /** Names shown to the user, in the same order as KEYS. */
    static final String[] LABELS = {
            "iC4", "nC4", "iC5", "nC5", "CP", "22DMB", "23DMB", "2MP", "3MP", "nC6",
            "MCP", "Benzene", "CHX", "P7+", "N7+"
    };

    private static final Pattern PEAK = Pattern.compile("^\\d{1,2}$");
    private static final Pattern MEASURE = Pattern.compile("^\\d+\\.\\d{3,4}$");

    /** Normalised report name -> app key, for the single-compound rows. */
    private static final Map<String, String> SINGLE = new LinkedHashMap<>();
    static {
        SINGLE.put("IC4", "ic4");
        SINGLE.put("NC4", "nc4");
        SINGLE.put("IC5", "ic5");
        SINGLE.put("NC5", "nc5");
        SINGLE.put("CP", "cp");
        SINGLE.put("22DMB", "22dmb");
        SINGLE.put("23DMB", "23dmb");
        SINGLE.put("2MP", "2mp");
        SINGLE.put("3MP", "3mp");
        SINGLE.put("NHEX", "nc6");
        SINGLE.put("MCP", "mcp");
        SINGLE.put("BEN", "benzene");
        SINGLE.put("CHEX", "chx");
        SINGLE.put("NHEPC7", "p7plus");
        // Feed-only components (they have a field on the H2/HC page but not on the RON page).
        SINGLE.put("22DMPC7", "22dmpc7");
        SINGLE.put("24DMPC7", "24dmpc7");
        SINGLE.put("2MHEXC7", "2mhexc7");
        SINGLE.put("23DMPC7", "23dmpc7");
        SINGLE.put("3MHEXC7", "3mhexc7");
        SINGLE.put("CIS13DMCPC7", "cis13dmcpc7");
        SINGLE.put("TRANS13DMCPC7", "trans13dmcpc7");
        SINGLE.put("MCHC7", "mchc7");
    }

    /** Display names of the feed-only components. */
    private static final Map<String, String> EXTRA_LABELS = new LinkedHashMap<>();
    static {
        EXTRA_LABELS.put("22dmpc7", "2.2DMP-C7");
        EXTRA_LABELS.put("24dmpc7", "2.4DMP-C7");
        EXTRA_LABELS.put("2mhexc7", "2M-HEX-C7");
        EXTRA_LABELS.put("23dmpc7", "2.3DMP-C7");
        EXTRA_LABELS.put("3mhexc7", "3M-HEX-C7");
        EXTRA_LABELS.put("cis13dmcpc7", "CIS-1.3-DMCP-C7");
        EXTRA_LABELS.put("trans13dmcpc7", "TRANS-1.3-DMCP-C7");
        EXTRA_LABELS.put("mchc7", "MCH-C7");
    }

    private GcParser() {}

    static final class Result {
        /** Values found, keyed by the app keys (plus "c7plus", which equals N7+). */
        final Map<String, Double> values = new LinkedHashMap<>();
        /** Keys of KEYS that were not found in the report. */
        final List<String> missing = new ArrayList<>();
    }

    /** Label shown to the user for a key ("c7plus" is the group value C7+). */
    static String labelOf(String key) {
        if (key.equals("c7plus")) return "C7+";
        String extra = EXTRA_LABELS.get(key);
        if (extra != null) return extra;
        for (int i = 0; i < KEYS.length; i++) {
            if (KEYS[i].equals(key)) return LABELS[i];
        }
        return key;
    }

    /** Labels of the given keys that the report did not contain, in the order given. */
    static List<String> missingLabels(Result r, String... keys) {
        List<String> out = new ArrayList<>();
        for (String k : keys) {
            if (!r.values.containsKey(k)) out.add(labelOf(k));
        }
        return out;
    }

    static Result parse(List<String> rows) {
        Map<String, Double> found = new LinkedHashMap<>();

        for (String row : rows) {
            // Split first, then convert each token (Num.normalize would also drop the spaces).
            String[] raw = row.trim().split("\\s+");
            String[] tok = new String[raw.length];
            for (int k = 0; k < raw.length; k++) tok[k] = Num.normalize(raw[k]);
            if (tok.length == 0 || tok[0].isEmpty()) continue;

            int i = PEAK.matcher(tok[0]).matches() ? 1 : 0;
            StringBuilder name = new StringBuilder();
            while (i < tok.length && !MEASURE.matcher(tok[i]).matches()) {
                name.append(tok[i]);
                i++;
            }
            Double value = null;
            for (int k = i; k < tok.length; k++) {
                if (MEASURE.matcher(tok[k]).matches()) value = Double.parseDouble(tok[k]);
            }
            if (value == null || name.length() == 0) continue;

            String key = name.toString().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
            if (key.equals("C7")) {
                // The group box at the bottom of the report: the last C7 row wins.
                found.put("n7plus", value);
                found.put("c7plus", value);
                continue;
            }
            String app = resolve(key);
            if (app != null) found.putIfAbsent(app, value);
        }

        Result r = new Result();
        r.values.putAll(found);
        for (String k : KEYS) {
            if (!found.containsKey(k)) r.missing.add(k);
        }
        return r;
    }

    /** Characters the OCR often confuses, mapped to what the report really contains. */
    private static String fixOcr(String key) {
        StringBuilder sb = new StringBuilder(key.length());
        for (char c : key.toCharArray()) {
            switch (c) {
                case 'L': case '1': sb.append('I'); break;   // iC4 read as lC4 / 1C4
                case 'S': sb.append('5'); break;
                case '8': sb.append('B'); break;              // 22DM8 -> 22DMB
                case 'Z': sb.append('2'); break;
                case 'O': sb.append('0'); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }

    /** App key for a report name: exact, then after OCR fixes, then a unique one-character miss. */
    private static String resolve(String key) {
        String exact = SINGLE.get(key);
        if (exact != null) return exact;
        String fixed = fixOcr(key);
        // Compare with the known names after the same fixes, so a name that contains an
        // easily confused character (CIS-1.3-... has S and 1) still matches itself.
        for (Map.Entry<String, String> e : SINGLE.entrySet()) {
            if (fixOcr(e.getKey()).equals(fixed)) return e.getValue();
        }
        if (fixed.length() < 4) return null; // too short: one wrong letter would be ambiguous
        String best = null;
        for (Map.Entry<String, String> e : SINGLE.entrySet()) {
            String known = fixOcr(e.getKey());
            if (known.length() >= 4 && distanceAtMostOne(fixed, known)) {
                if (best != null && !best.equals(e.getValue())) return null; // ambiguous
                best = e.getValue();
            }
        }
        return best;
    }

    private static boolean distanceAtMostOne(String a, String b) {
        if (Math.abs(a.length() - b.length()) > 1) return false;
        int i = 0, j = 0, edits = 0;
        while (i < a.length() && j < b.length()) {
            if (a.charAt(i) == b.charAt(j)) { i++; j++; continue; }
            if (++edits > 1) return false;
            if (a.length() > b.length()) i++;
            else if (a.length() < b.length()) j++;
            else { i++; j++; }
        }
        return edits + (a.length() - i) + (b.length() - j) <= 1;
    }
}
