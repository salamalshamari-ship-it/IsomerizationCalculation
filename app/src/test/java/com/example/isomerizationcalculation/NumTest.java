package com.example.isomerizationcalculation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class NumTest {

    @Test
    public void parsesPlainNumbers() {
        assertEquals(12.5, Num.parse("12.5"), 0);
        assertEquals(0.0, Num.parse(""), 0);
        assertEquals(0.0, Num.parse(null), 0);
        assertEquals(5.0, Num.parse("5."), 0);
        assertEquals(0.5, Num.parse(".5"), 0);
    }

    @Test
    public void acceptsCommaAsDecimalMark() {
        assertEquals(0.65, Num.parse("0,65"), 0);
    }

    @Test
    public void acceptsArabicIndicDigitsAndDecimalMark() {
        // ١٢٫٥ = 12.5
        assertEquals(12.5, Num.parse("\u0661\u0662\u066B\u0665"), 0);
        // Persian digits ۱۲ = 12
        assertEquals(12.0, Num.parse("\u06F1\u06F2"), 0);
    }

    @Test
    public void invalidInputIsZeroNotACrash() {
        assertEquals(0.0, Num.parse("."), 0);
        assertEquals(0.0, Num.parse("1.2.3"), 0);
        assertEquals(0.0, Num.parse("abc"), 0);
        assertEquals(0.0, Num.parse("NaN"), 0);
    }

    @Test
    public void blankDetection() {
        assertTrue(Num.isBlank(null));
        assertTrue(Num.isBlank("  "));
        assertFalse(Num.isBlank("0"));
    }

    @Test
    public void fixedUsesDotSeparator() {
        assertEquals("3.1416", Num.fixed(Math.PI, 4));
    }
}
