package com.example.isomerizationcalculation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CurveTest {

    private static final double EPS = 1e-9;

    @Test
    public void straightLine_hasConstantSlope() {
        double[] m = Curve.tangents(new double[]{0, 1, 2, 3}, new double[]{1, 3, 5, 7});
        for (double v : m) assertEquals(2.0, v, EPS);
    }

    @Test
    public void turningPoint_hasFlatTangent() {
        // up then down: the peak must be flat so the curve cannot overshoot above it
        double[] m = Curve.tangents(new double[]{0, 1, 2}, new double[]{0, 5, 0});
        assertEquals(0.0, m[1], EPS);
    }

    @Test
    public void plateau_staysFlat() {
        double[] m = Curve.tangents(new double[]{0, 1, 2, 3}, new double[]{1, 4, 4, 1});
        assertEquals(0.0, m[1], EPS);
        assertEquals(0.0, m[2], EPS);
    }

    @Test
    public void curve_neverLeavesTheRangeOfTwoNeighbours() {
        // Sample the cubic between every pair of points and check it stays inside [min, max] of the pair.
        double[] x = {0, 1, 2, 3, 4, 5, 6};
        double[] y = {2.0, 2.1, 5.0, 4.9, 4.95, 1.0, 1.2};
        double[] m = Curve.tangents(x, y);
        for (int k = 0; k < x.length - 1; k++) {
            double lo = Math.min(y[k], y[k + 1]) - 1e-9;
            double hi = Math.max(y[k], y[k + 1]) + 1e-9;
            for (int s = 0; s <= 50; s++) {
                double t = s / 50.0, h = x[k + 1] - x[k];
                double h00 = 2 * t * t * t - 3 * t * t + 1, h10 = t * t * t - 2 * t * t + t;
                double h01 = -2 * t * t * t + 3 * t * t, h11 = t * t * t - t * t;
                double v = h00 * y[k] + h10 * h * m[k] + h01 * y[k + 1] + h11 * h * m[k + 1];
                assertTrue("segment " + k + " t=" + t + " v=" + v, v >= lo && v <= hi);
            }
        }
    }

    @Test
    public void fewPoints_doNotCrash() {
        assertEquals(0, Curve.tangents(new double[0], new double[0]).length);
        assertEquals(0.0, Curve.tangents(new double[]{5}, new double[]{3})[0], EPS);
        double[] two = Curve.tangents(new double[]{0, 2}, new double[]{1, 5});
        assertEquals(2.0, two[0], EPS);
        assertEquals(2.0, two[1], EPS);
    }

    @Test
    public void niceBounds_coverTheDataWithRoundSteps() {
        double[] b = Curve.niceBounds(0.82, 1.43, 4);
        assertTrue(b[0] <= 0.82 && b[1] >= 1.43);
        assertEquals(0.0, (b[0] / b[2]) - Math.rint(b[0] / b[2]), 1e-6);   // low is a multiple of the step
        assertEquals(0.0, (b[1] / b[2]) - Math.rint(b[1] / b[2]), 1e-6);
        double mantissa = b[2] / Math.pow(10, Math.floor(Math.log10(b[2])));
        assertTrue(Math.abs(mantissa - 1) < 1e-6 || Math.abs(mantissa - 2) < 1e-6
                || Math.abs(mantissa - 5) < 1e-6);
    }

    @Test
    public void niceBounds_flatData_stillHasARange() {
        double[] b = Curve.niceBounds(3.0, 3.0, 4);
        assertTrue(b[0] < 3.0 && b[1] > 3.0);
    }

    @Test
    public void niceBounds_neverNegativeData_doesNotGoBelowZero() {
        double[] b = Curve.niceBounds(0.0, 0.4, 4);
        assertEquals(0.0, b[0], EPS);
        double[] c = Curve.niceBounds(-2.0, 1.0, 4);
        assertTrue(c[0] <= -2.0);
    }

    @Test
    public void decimalsFor_matchesTheStep() {
        assertEquals(0, Curve.decimalsFor(1));
        assertEquals(0, Curve.decimalsFor(20));
        assertEquals(1, Curve.decimalsFor(0.5));
        assertEquals(1, Curve.decimalsFor(0.1));
        assertEquals(2, Curve.decimalsFor(0.05));
        assertEquals(3, Curve.decimalsFor(0.002));
    }
}
