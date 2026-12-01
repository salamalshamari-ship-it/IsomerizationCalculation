package com.example.isomerizationcalculation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;

public class InputsJsonTest {

    @Test
    public void roundTrip() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("area_ic4_product", "0.3");
        m.put("note", "a \"quoted\" \\ back\nslash\t١٢");
        m.put("empty", "");
        Map<String, String> back = InputsJson.decode(InputsJson.encode(m));
        assertEquals(m, back);
    }

    @Test
    public void emptyAndBrokenInputNeverThrow() {
        assertTrue(InputsJson.decode(null).isEmpty());
        assertTrue(InputsJson.decode("").isEmpty());
        assertTrue(InputsJson.decode("not json").isEmpty());
        assertEquals(1, InputsJson.decode("{\"a\":\"1\",\"b\":").size());
        assertEquals("{}", InputsJson.encode(new LinkedHashMap<>()));
    }

    @Test
    public void recordKeepsIdAndInputs() {
        SummaryRecord r = new SummaryRecord(1000L, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14);
        assertEquals(0, r.id);
        assertEquals(null, r.inputs);
        SummaryRecord s = r.with(7, "{\"a\":\"1\"}");
        assertEquals(7, s.id);
        assertEquals("{\"a\":\"1\"}", s.inputs);
        assertTrue(r.sameFigures(s));
        assertEquals(2000L, s.atTime(2000L).savedAt);
        assertEquals(7, s.atTime(2000L).id);
        assertEquals(14, s.figureArray().length);
        assertEquals(14.0, s.figureArray()[13], 0);
    }
}
