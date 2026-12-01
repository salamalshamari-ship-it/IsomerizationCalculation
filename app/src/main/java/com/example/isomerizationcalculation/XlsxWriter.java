package com.example.isomerizationcalculation;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Writes a plain .xlsx file (Excel / Google Sheets / LibreOffice open it) using only java.util.zip,
 * so the app needs no extra library. Numbers are stored as real numbers, which keeps the file
 * usable for formulas and charts. No Android dependencies.
 */
final class XlsxWriter {

    private static final String XML = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n";
    private static final String NS_MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    private static final String NS_REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    private static final String NS_PKG_REL = "http://schemas.openxmlformats.org/package/2006/relationships";

    private XlsxWriter() {}

    /** Writes the workbook to {@code out}. The caller closes the stream. */
    static void write(OutputStream out, List<SheetData> sheets) throws IOException {
        if (sheets.isEmpty()) throw new IllegalArgumentException("no sheets");
        ZipOutputStream zip = new ZipOutputStream(out);
        String[] names = uniqueNames(sheets);

        put(zip, "[Content_Types].xml", contentTypes(sheets.size()));
        put(zip, "_rels/.rels", XML
                + "<Relationships xmlns=\"" + NS_PKG_REL + "\">"
                + "<Relationship Id=\"rId1\" Type=\"" + NS_REL + "/officeDocument\" Target=\"xl/workbook.xml\"/>"
                + "</Relationships>");
        put(zip, "xl/workbook.xml", workbook(names));
        put(zip, "xl/_rels/workbook.xml.rels", workbookRels(sheets.size()));
        put(zip, "xl/styles.xml", STYLES);
        for (int i = 0; i < sheets.size(); i++) {
            put(zip, "xl/worksheets/sheet" + (i + 1) + ".xml", sheetXml(sheets.get(i)));
        }
        zip.finish();
        zip.flush();
    }

    private static void put(ZipOutputStream zip, String path, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(path));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static String contentTypes(int sheetCount) {
        StringBuilder b = new StringBuilder(XML);
        b.append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">");
        b.append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>");
        b.append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>");
        b.append("<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>");
        b.append("<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>");
        for (int i = 1; i <= sheetCount; i++) {
            b.append("<Override PartName=\"/xl/worksheets/sheet").append(i)
                    .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");
        }
        return b.append("</Types>").toString();
    }

    private static String workbook(String[] names) {
        StringBuilder b = new StringBuilder(XML);
        b.append("<workbook xmlns=\"").append(NS_MAIN).append("\" xmlns:r=\"").append(NS_REL).append("\"><sheets>");
        for (int i = 0; i < names.length; i++) {
            b.append("<sheet name=\"").append(escape(names[i])).append("\" sheetId=\"").append(i + 1)
                    .append("\" r:id=\"rId").append(i + 1).append("\"/>");
        }
        return b.append("</sheets></workbook>").toString();
    }

    private static String workbookRels(int sheetCount) {
        StringBuilder b = new StringBuilder(XML);
        b.append("<Relationships xmlns=\"").append(NS_PKG_REL).append("\">");
        for (int i = 1; i <= sheetCount; i++) {
            b.append("<Relationship Id=\"rId").append(i).append("\" Type=\"").append(NS_REL)
                    .append("/worksheet\" Target=\"worksheets/sheet").append(i).append(".xml\"/>");
        }
        b.append("<Relationship Id=\"rId").append(sheetCount + 1).append("\" Type=\"").append(NS_REL)
                .append("/styles\" Target=\"styles.xml\"/>");
        return b.append("</Relationships>").toString();
    }

    /** Style 0 = normal, style 1 = bold. */
    private static final String STYLES = XML
            + "<styleSheet xmlns=\"" + NS_MAIN + "\">"
            + "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font>"
            + "<font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts>"
            + "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill>"
            + "<fill><patternFill patternType=\"gray125\"/></fill></fills>"
            + "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>"
            + "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
            + "<cellXfs count=\"2\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"
            + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/></cellXfs>"
            + "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>"
            + "</styleSheet>";

    private static String sheetXml(SheetData sheet) {
        int cols = 0;
        for (Object[] row : sheet.rows) cols = Math.max(cols, row.length);
        int[] width = new int[cols];
        for (Object[] row : sheet.rows) {
            for (int c = 0; c < row.length; c++) {
                Object v = row[c];
                int len = v == null ? 0 : (v instanceof Number ? 10 : String.valueOf(v).length());
                width[c] = Math.max(width[c], len);
            }
        }

        StringBuilder b = new StringBuilder(XML);
        b.append("<worksheet xmlns=\"").append(NS_MAIN).append("\">");
        if (cols > 0) {
            b.append("<cols>");
            for (int c = 0; c < cols; c++) {
                int w = Math.min(60, Math.max(12, width[c] + 2));
                b.append("<col min=\"").append(c + 1).append("\" max=\"").append(c + 1)
                        .append("\" width=\"").append(w).append("\" customWidth=\"1\"/>");
            }
            b.append("</cols>");
        }
        b.append("<sheetData>");
        for (int r = 0; r < sheet.rows.size(); r++) {
            Object[] row = sheet.rows.get(r);
            int rowNo = r + 1;
            boolean bold = sheet.boldRows.contains(r);
            if (row.length == 0) {
                b.append("<row r=\"").append(rowNo).append("\"/>");
                continue;
            }
            b.append("<row r=\"").append(rowNo).append("\">");
            for (int c = 0; c < row.length; c++) {
                Object v = row[c];
                if (v == null) continue;
                String ref = columnName(c) + rowNo;
                String style = bold ? " s=\"1\"" : "";
                if (v instanceof Number) {
                    double d = ((Number) v).doubleValue();
                    if (Double.isNaN(d) || Double.isInfinite(d)) continue;
                    b.append("<c r=\"").append(ref).append("\"").append(style).append("><v>")
                            .append(number(d)).append("</v></c>");
                } else {
                    b.append("<c r=\"").append(ref).append("\"").append(style).append(" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                            .append(escape(String.valueOf(v))).append("</t></is></c>");
                }
            }
            b.append("</row>");
        }
        return b.append("</sheetData></worksheet>").toString();
    }

    private static String number(double d) {
        if (d == Math.rint(d) && Math.abs(d) < 1e15) return String.format(Locale.US, "%.0f", d);
        return Double.toString(d);
    }

    /** 0 -> A, 25 -> Z, 26 -> AA. */
    static String columnName(int index) {
        StringBuilder s = new StringBuilder();
        int n = index + 1;
        while (n > 0) {
            int rem = (n - 1) % 26;
            s.insert(0, (char) ('A' + rem));
            n = (n - 1) / 26;
        }
        return s.toString();
    }

    /** Excel sheet names: at most 31 characters, none of  [ ] : * ? / \ , and unique. */
    private static String[] uniqueNames(List<SheetData> sheets) {
        String[] out = new String[sheets.size()];
        Set<String> used = new HashSet<>();
        for (int i = 0; i < out.length; i++) {
            String n = sheets.get(i).name.replaceAll("[\\[\\]:*?/\\\\]", "-").trim();
            if (n.isEmpty()) n = "Sheet" + (i + 1);
            if (n.length() > 31) n = n.substring(0, 31);
            String candidate = n;
            int k = 2;
            while (!used.add(candidate.toLowerCase(Locale.ROOT))) {
                String suffix = " (" + k++ + ")";
                candidate = n.substring(0, Math.min(n.length(), 31 - suffix.length())) + suffix;
            }
            out[i] = candidate;
        }
        return out;
    }

    /** Escapes XML special characters and drops characters XML cannot carry. */
    private static String escape(String s) {
        StringBuilder b = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&': b.append("&amp;"); break;
                case '<': b.append("&lt;"); break;
                case '>': b.append("&gt;"); break;
                case '"': b.append("&quot;"); break;
                default:
                    if (c >= 0x20 || c == '\t' || c == '\n' || c == '\r') b.append(c);
            }
        }
        return b.toString();
    }
}
