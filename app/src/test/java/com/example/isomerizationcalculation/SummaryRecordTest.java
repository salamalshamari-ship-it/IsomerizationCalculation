package com.example.isomerizationcalculation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SummaryRecordTest {

    private static SummaryRecord sample() {
        return new SummaryRecord(1000L, 95.5, 82.1, 40.2, 1.3, 2.4, 0.9,
                1, 2, 3, 4, 5, 6, 7, 8);
    }

    @Test
    public void trendValue_followsTheChipOrder() {
        SummaryRecord r = sample();
        assertEquals(1.3, r.trendValue(0), 0);   // X. Factor
        assertEquals(0.9, r.trendValue(1), 0);   // H2/HC
        assertEquals(82.1, r.trendValue(2), 0);  // RON
        assertEquals(40.2, r.trendValue(3), 0);  // PIN
        assertEquals(95.5, r.trendValue(4), 0);  // Yield
        assertEquals(2.4, r.trendValue(5), 0);   // LHSV
    }

    @Test
    public void namesAndUnitsMatchTheMetricCount() {
        assertEquals(6, SummaryRecord.TREND_NAMES.length);
        assertEquals(6, SummaryRecord.TREND_UNITS.length);
    }

    @Test
    public void sameFigures_ignoresTheTimeOfSaving() {
        SummaryRecord a = sample();
        SummaryRecord later = new SummaryRecord(99999L, 95.5, 82.1, 40.2, 1.3, 2.4, 0.9,
                1, 2, 3, 4, 5, 6, 7, 8);
        assertTrue(a.sameFigures(later));
    }

    @Test
    public void sameFigures_detectsAnyChangedFigure() {
        SummaryRecord changed = new SummaryRecord(1000L, 95.5, 82.1, 40.2, 1.3, 2.4, 0.9,
                1, 2, 3, 4, 5, 6, 7, 8.5);   // only the last figure differs
        assertFalse(sample().sameFigures(changed));
    }

    @Test
    public void excelHeaders_carryTheirUnits() {
        assertEquals(15, SummaryRecord.HEADERS.length);
        assertTrue(SummaryRecord.HEADERS[7].contains("g/mol"));
        assertTrue(SummaryRecord.HEADERS[6].contains("mol/mol"));
        assertEquals(sample().cells().length, SummaryRecord.HEADERS.length);
    }

    @Test
    public void unknownMetric_isRejected() {
        try {
            sample().trendValue(6);
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // ok
        }
    }
}
