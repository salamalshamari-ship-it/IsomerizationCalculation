package com.example.isomerizationcalculation;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CalcTest {

    private static final double EPS = 1e-9;

    // ---------- Production ----------

    @Test
    public void fullOperation_volumeIsTonPerDayOverDensity() {
        assertEquals(1000.0, Calc.volumeM3(650, 0.65, false, 0), EPS);
    }

    @Test
    public void partialOperation_usesTonPerDayDividedBy24TimesHours() {
        // 480 ton/day, density 0.6 -> 800 m3/day -> 800/24 x 6 h = 200 m3
        assertEquals(200.0, Calc.volumeM3(480, 0.6, true, 6), EPS);
    }

    @Test
    public void partialOperation_noHoursMeansNoVolume() {
        assertEquals(0.0, Calc.volumeM3(480, 0.6, true, 0), EPS);
    }

    @Test
    public void hourlyRate_isTheSameInBothModes() {
        assertEquals(800.0 / 24.0, Calc.hourlyRateM3(480, 0.6), EPS);
    }

    @Test
    public void zeroDensity_givesZeroNotInfinity() {
        assertEquals(0.0, Calc.volumeM3(100, 0, false, 0), EPS);
        assertEquals(0.0, Calc.hourlyRateM3(100, 0), EPS);
    }

    @Test
    public void yield_isProductOverFeed() {
        assertEquals(95.0, Calc.yieldPercent(950, 1000), EPS);
        assertEquals(0.0, Calc.yieldPercent(950, 0), EPS);
    }

    // ---------- RON / PIN ----------

    @Test
    public void ron_isSumOfRefTimesFraction() {
        double[] area = new double[15];
        area[0] = 50; // iC4, ref 100.2
        area[1] = 50; // nC4, ref 95.0
        Calc.RonResult r = Calc.ron(area, false);
        assertEquals(97.6, r.ron, EPS);
        assertEquals(100.0, r.areaSum, EPS);
    }

    @Test
    public void n7plus_isCorrectedByP7plusOnlyWhenEntered() {
        double[] area = new double[15];
        area[Calc.IDX_P7PLUS] = 3;
        area[Calc.IDX_N7PLUS] = 10;

        Calc.RonResult entered = Calc.ron(area, true);
        assertEquals(0.07, entered.fraction[Calc.IDX_N7PLUS], EPS);

        Calc.RonResult notEntered = Calc.ron(area, false);
        assertEquals(0.10, notEntered.fraction[Calc.IDX_N7PLUS], EPS);
    }

    @Test
    public void ron_doesNotModifyTheTypedAreas() {
        double[] area = new double[15];
        area[Calc.IDX_P7PLUS] = 3;
        area[Calc.IDX_N7PLUS] = 10;
        Calc.ron(area, true);
        Calc.ron(area, true); // a second call must give the same answer (no double subtraction)
        assertEquals(10.0, area[Calc.IDX_N7PLUS], EPS);
        assertEquals(Calc.ron(area, true).ron, Calc.ron(area, true).ron, EPS);
    }

    @Test
    public void pin_followsTheFormula() {
        double[] area = new double[15];
        area[Calc.IDX_IC5] = 60;
        area[Calc.IDX_NC5] = 40;     // iP5/(iP5+nP5) = 0.6
        area[Calc.IDX_22DMB] = 10;
        area[Calc.IDX_23DMB] = 10;
        area[Calc.IDX_2MP] = 40;
        area[Calc.IDX_3MP] = 20;
        area[Calc.IDX_NC6] = 20;     // sumP6 = 100 -> 0.1 + 0.1
        assertEquals(80.0, Calc.pin(area), 1e-9);
    }

    @Test
    public void pin_isZeroWhenNothingEntered() {
        assertEquals(0.0, Calc.pin(new double[15]), EPS);
    }

    // ---------- X factor / LHSV ----------

    @Test
    public void xFactor_isTheSumOfThree() {
        assertEquals(6.5, Calc.xFactor(1.5, 2.0, 3.0), EPS);
    }

    @Test
    public void lhsv_followsTheFormula() {
        // (60 t/h / 0.66 t/m3) / 90 m3
        assertEquals((60 / 0.66) / 90, Calc.lhsv(0.66, 60, 90), EPS);
        assertEquals(0.0, Calc.lhsv(0, 60, 90), EPS);
        assertEquals(0.0, Calc.lhsv(0.66, 60, 0), EPS);
    }

    // ---------- H2/HC ----------

    @Test
    public void avgMw_ofPureHydrogenIsItsMolecularWeight() {
        double[] pct = new double[8];
        pct[0] = 100;
        double avg = Calc.sum(Calc.mwContributions(pct, Calc.GAS_MW));
        assertEquals(2.016, avg, EPS);
    }

    @Test
    public void molarFlow_isMassOverAvgMw() {
        assertEquals(500.0, Calc.molarFlow(1000, 2.0), EPS);
        assertEquals(0.0, Calc.molarFlow(1000, 0), EPS);
    }

    @Test
    public void h2hcRatio_combinesMakeUpAndRecycle() {
        assertEquals(2.5, Calc.h2hcRatio(100, 150, 100), EPS);
        assertEquals(0.0, Calc.h2hcRatio(100, 150, 0), EPS);
    }

    @Test
    public void feedTableHasTwentyTwoComponents() {
        assertEquals(22, Calc.PRODUCT_MW.length);
        // All of the C7 paraffins weigh 100.20 and the C7 naphthenes 98.19.
        double[] pct = new double[22];
        pct[10] = 100; // 2.2 DMP-C7
        assertEquals(100.20, Calc.sum(Calc.mwContributions(pct, Calc.PRODUCT_MW)), 1e-9);
        pct[10] = 0;
        pct[21] = 100; // M.C.H-C7
        assertEquals(98.19, Calc.sum(Calc.mwContributions(pct, Calc.PRODUCT_MW)), 1e-9);
    }
}
