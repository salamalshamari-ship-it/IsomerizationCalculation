package com.example.isomerizationcalculation;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Reads the first sheet of an .xlsx file into rows of text. Understands the files this app writes
 * (inline strings) and files saved by Excel (shared strings). No Android dependencies.
 */
final class XlsxReader {

    private static final Pattern ROW = Pattern.compile("<row\\b[^>]*?(?:/>|>(.*?)</row>)", Pattern.DOTALL);
    private static final Pattern CELL = Pattern.compile("<c\\b([^>]*?)(?:/>|>(.*?)</c>)", Pattern.DOTALL);
    private static final Pattern ATTR_R = Pattern.compile("\\br=\"([A-Z]+)\\d*\"");
    private static final Pattern ATTR_T = Pattern.compile("\\bt=\"(\\w+)\"");
    private static final Pattern TEXT = Pattern.compile("<t\\b[^>]*>(.*?)</t>", Pattern.DOTALL);
    private static final Pattern VALUE = Pattern.compile("<v>(.*?)</v>", Pattern.DOTALL);
    private static final Pattern SI = Pattern.compile("<si\\b[^>]*>(.*?)</si>", Pattern.DOTALL);

    private XlsxReader() {}

    static List<String[]> read(InputStream in) throws IOException {
        String sheet = null;
        String sheetName = null;
        String shared = null;
        try (ZipInputStream zip = new ZipInputStream(in)) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                String name = e.getName();
                if (name.equals("xl/sharedStrings.xml")) {
                    shared = text(zip);
                } else if (name.matches("xl/worksheets/sheet\\d+\\.xml")
                        && (sheetName == null || name.compareTo(sheetName) < 0)) {
                    sheet = text(zip);
                    sheetName = name;
                }
            }
        }
        if (sheet == null) throw new IOException("not an Excel (.xlsx) file");
        return parse(sheet, sharedStrings(shared));
    }

    private static String text(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        return b.toString("UTF-8");
    }

    private static List<String> sharedStrings(String xml) {
        List<String> out = new ArrayList<>();
        if (xml == null) return out;
        Matcher m = SI.matcher(xml);
        while (m.find()) out.add(joinText(m.group(1)));
        return out;
    }

    private static String joinText(String xml) {
        StringBuilder b = new StringBuilder();
        Matcher t = TEXT.matcher(xml);
        while (t.find()) b.append(unescape(t.group(1)));
        return b.toString();
    }

    static List<String[]> parse(String sheetXml, List<String> shared) {
        List<String[]> rows = new ArrayList<>();
        Matcher rm = ROW.matcher(sheetXml);
        while (rm.find()) {
            String body = rm.group(1);
            List<String> cells = new ArrayList<>();
            if (body != null) {
                Matcher cm = CELL.matcher(body);
                while (cm.find()) {
                    String attrs = cm.group(1);
                    String inner = cm.group(2) == null ? "" : cm.group(2);
                    int col = cells.size();
                    Matcher r = ATTR_R.matcher(attrs);
                    if (r.find()) col = columnIndex(r.group(1));
                    while (cells.size() <= col) cells.add("");
                    cells.set(col, value(attrs, inner, shared));
                }
            }
            rows.add(cells.toArray(new String[0]));
        }
        return rows;
    }

    private static String value(String attrs, String inner, List<String> shared) {
        Matcher t = ATTR_T.matcher(attrs);
        String type = t.find() ? t.group(1) : "n";
        if (type.equals("inlineStr")) return joinText(inner);
        Matcher v = VALUE.matcher(inner);
        if (!v.find()) return "";
        String raw = unescape(v.group(1)).trim();
        if (type.equals("s")) {
            try {
                int i = Integer.parseInt(raw);
                return i >= 0 && i < shared.size() ? shared.get(i) : "";
            } catch (NumberFormatException e) {
                return "";
            }
        }
        return raw;
    }

    /** "A" -> 0, "B" -> 1, "AA" -> 26. */
    static int columnIndex(String letters) {
        int n = 0;
        for (int i = 0; i < letters.length(); i++) n = n * 26 + (letters.charAt(i) - 'A' + 1);
        return n - 1;
    }

    private static String unescape(String s) {
        return s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                .replace("&apos;", "'").replace("&amp;", "&");
    }
}
