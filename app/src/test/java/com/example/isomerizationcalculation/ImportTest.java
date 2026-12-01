package com.example.isomerizationcalculation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class ImportTest {

    private static SummaryRecord rec(long t, double base) {
        return new SummaryRecord(t, base, base + 1, base + 2, base + 3, base + 4, base + 5, base + 6,
                base + 7, base + 8, base + 9, base + 10, base + 11, base + 12, base + 13);
    }

    @Test
    public void roundTripThroughExcelFile() throws Exception {
        long t1 = 1_790_000_000_000L, t2 = t1 + 3_600_000L;
        List<SummaryRecord> all = new ArrayList<>();
        all.add(rec(t1, 10.5));
        all.add(rec(t2, 20.25));
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        XlsxWriter.write(buf, Collections.singletonList(SummaryRecord.sheet(all)));

        List<String[]> rows = XlsxReader.read(new ByteArrayInputStream(buf.toByteArray()));
        assertEquals(3, rows.size());
        List<SummaryRecord> back = RecordImporter.fromRows(rows);
        assertEquals(2, back.size());
        assertEquals(t1 / 60000, back.get(0).savedAt / 60000);
        assertEquals(t2 / 60000, back.get(1).savedAt / 60000);
        assertTrue(back.get(1).sameFigures(all.get(1)));
        assertEquals(20.25 + 3, back.get(1).xFactor, 1e-12);
    }

    @Test
    public void readsSharedStringsAndGaps() {
        String sheet = "<worksheet><sheetData><row r=\"1\"><c r=\"A1\" t=\"s\"><v>0</v></c></row>"
                + "<row r=\"2\"><c r=\"A2\" t=\"s\"><v>1</v></c><c r=\"C2\"><v>4.5</v></c></row></sheetData></worksheet>";
        List<String> shared = new ArrayList<>();
        shared.add("Date");
        shared.add("2026-10-01 08:30");
        List<String[]> rows = XlsxReader.parse(sheet, shared);
        assertEquals("Date", rows.get(0)[0]);
        assertEquals("2026-10-01 08:30", rows.get(1)[0]);
        assertEquals("", rows.get(1)[1]);
        assertEquals("4.5", rows.get(1)[2]);
        List<SummaryRecord> r = RecordImporter.fromRows(rows);
        assertEquals(1, r.size());
        assertEquals(4.5, r.get(0).ron, 0);
    }

    @Test
    public void skipsHeaderAndParsesExcelSerialDate() {
        assertEquals(-1, RecordImporter.parseDate("Date & time"));
        assertEquals(-1, RecordImporter.parseDate(""));
        assertTrue(RecordImporter.parseDate("46000.5") > 0);
    }
}
