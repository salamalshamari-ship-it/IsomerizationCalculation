package com.example.isomerizationcalculation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class GcParserTest {

    private static final List<String> FEED_SHEET = Arrays.asList(
            "1 IC4 1.500 0.3000",
            "2 NC4 1.800 1.1000",
            "3 IC5 2.194 20.8261",
            "4 NC5 2.500 25.0000",
            "5 22DMB 2.900 1.2000",
            "6 CHEX 4.100 0.8000",
            "7 N-HEP-C7 5.000 0.5000",
            "C7 5.000 0.5000");

    @Test
    public void readsNamesAndAreas() {
        GcParser.Result r = GcParser.parse(FEED_SHEET);
        assertEquals(20.8261, r.values.get("ic5"), 1e-9);
        assertEquals(0.8, r.values.get("chx"), 1e-9);
        assertEquals(0.5, r.values.get("c7plus"), 1e-9);
    }

    @Test
    public void missingLabels_listOnlyWhatTheReportLacks() {
        GcParser.Result r = GcParser.parse(FEED_SHEET);
        List<String> missing = GcParser.missingLabels(r, "ic5", "benzene", "chx", "c7plus");
        assertEquals(Arrays.asList("Benzene"), missing);
    }

    @Test
    public void missingLabels_namesTheGroupValueC7plus() {
        GcParser.Result r = GcParser.parse(Arrays.asList("3 IC5 2.194 20.8261"));
        assertTrue(GcParser.missingLabels(r, "c7plus").contains("C7+"));
    }

    @Test
    public void labelOf_usesTheDisplayNames() {
        assertEquals("22DMB", GcParser.labelOf("22dmb"));
        assertEquals("nC6", GcParser.labelOf("nc6"));
        assertEquals("C7+", GcParser.labelOf("c7plus"));
    }

    @Test
    public void readsTheFeedOnlyComponents() {
        GcParser.Result r = GcParser.parse(Arrays.asList(
                "11 2,2DMP-C7 3.100 0.1100",
                "12 2.4-DMP-C7 3.200 0.2200",
                "13 2.M-HEX-C7 3.300 0.3300",
                "14 2.3-DMP-C7 3.400 0.4400",
                "15 3M-HEX-C7 3.500 0.5500",
                "16 CIS-1.3-DMCP-C7 3.600 0.6600",
                "17 TRANS-1.3-DMCP-C7 3.700 0.7700",
                "18 N-HEP-C7 3.800 0.8800",
                "19 M.C.H-C7 3.900 0.9900"));
        assertEquals(0.11, r.values.get("22dmpc7"), 1e-9);
        assertEquals(0.22, r.values.get("24dmpc7"), 1e-9);
        assertEquals(0.33, r.values.get("2mhexc7"), 1e-9);
        assertEquals(0.44, r.values.get("23dmpc7"), 1e-9);
        assertEquals(0.55, r.values.get("3mhexc7"), 1e-9);
        assertEquals(0.66, r.values.get("cis13dmcpc7"), 1e-9);
        assertEquals(0.77, r.values.get("trans13dmcpc7"), 1e-9);
        assertEquals(0.88, r.values.get("p7plus"), 1e-9);
        assertEquals(0.99, r.values.get("mchc7"), 1e-9);
    }

    @Test
    public void feedOnlyLabels() {
        assertEquals("CIS-1.3-DMCP-C7", GcParser.labelOf("cis13dmcpc7"));
        assertEquals("MCH-C7", GcParser.labelOf("mchc7"));
    }
}
