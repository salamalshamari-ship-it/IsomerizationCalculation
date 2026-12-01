package com.example.isomerizationcalculation;

/**
 * All the unit calculations. Pure functions with no Android dependencies, so they can be
 * tested on a PC (see CalcTest).
 */
final class Calc {

    static final double HOURS_PER_DAY = 24.0;

    private Calc() {}

    // ===================================================================================
    // Production
    // ===================================================================================

    /** Volume per day (m3/day) from a mass flow in ton/day and a density in ton/m3. */
    static double dailyVolumeM3(double tonPerDay, double density) {
        return density > 0 ? tonPerDay / density : 0;
    }

    /**
     * Volume over the operating period.
     * Full operation: one whole day = (ton/day) / density.
     * Partial operation: ((ton/day) / 24) x hours / density.
     */
    static double volumeM3(double tonPerDay, double density, boolean partial, double hours) {
        double daily = dailyVolumeM3(tonPerDay, density);
        return partial ? daily / HOURS_PER_DAY * hours : daily;
    }

    /** Hourly rate (m3/h) = ((ton/day) / density) / 24, in both operating modes. */
    static double hourlyRateM3(double tonPerDay, double density) {
        return dailyVolumeM3(tonPerDay, density) / HOURS_PER_DAY;
    }

    /** Yield (%) = total production volume / feed volume x 100. */
    static double yieldPercent(double productM3, double feedM3) {
        return feedM3 > 0 ? productM3 / feedM3 * 100.0 : 0;
    }

    // ===================================================================================
    // RON / PIN
    // ===================================================================================

    /** Reference RON of the 15 components, in the order of the table. */
    static final double[] RON_REF = {
            100.2, 95.0, 93.5, 61.7, 102.3, 94.0, 105.0,
            74.4, 75.5, 31.0, 96.0, 120.0, 84.0, 55.0, 76.0
    };

    static final int IDX_IC5 = 2;
    static final int IDX_NC5 = 3;
    static final int IDX_22DMB = 5;
    static final int IDX_23DMB = 6;
    static final int IDX_2MP = 7;
    static final int IDX_3MP = 8;
    static final int IDX_NC6 = 9;
    static final int IDX_P7PLUS = 13;
    static final int IDX_N7PLUS = 14;

    static final class RonResult {
        /** Area / 100 for each component (N7+ already corrected). */
        final double[] fraction;
        /** REF x fraction for each component. */
        final double[] contribution;
        /** Sum of the corrected areas, should be close to 100. */
        final double areaSum;
        final double ron;
        final double pin;

        RonResult(double[] fraction, double[] contribution, double areaSum, double ron, double pin) {
            this.fraction = fraction;
            this.contribution = contribution;
            this.areaSum = areaSum;
            this.ron = ron;
            this.pin = pin;
        }
    }

    /**
     * @param area       the 15 areas as typed, in table order
     * @param n7Entered  whether the N7+ field has been filled. When it has, N7+ is corrected to
     *                   N7+ - P7+ for the calculation; the typed value itself is never modified.
     */
    static RonResult ron(double[] area, boolean n7Entered) {
        int n = RON_REF.length;
        double[] eff = area.clone();
        if (n7Entered) {
            eff[IDX_N7PLUS] = area[IDX_N7PLUS] - area[IDX_P7PLUS];
        }

        double[] fraction = new double[n];
        double[] contribution = new double[n];
        double ron = 0;
        double areaSum = 0;
        for (int i = 0; i < n; i++) {
            fraction[i] = eff[i] / 100.0;
            contribution[i] = RON_REF[i] * fraction[i];
            ron += contribution[i];
            areaSum += eff[i];
        }
        return new RonResult(fraction, contribution, areaSum, ron, pin(area));
    }

    /** PIN = iP5/(iP5+nP5) + 2,2DMB/SumP6 + 2,3DMB/SumP6, in %. */
    static double pin(double[] area) {
        double ip5 = area[IDX_IC5];
        double sumP5 = ip5 + area[IDX_NC5];
        double dmb22 = area[IDX_22DMB];
        double dmb23 = area[IDX_23DMB];
        double sumP6 = dmb22 + dmb23 + area[IDX_2MP] + area[IDX_3MP] + area[IDX_NC6];

        double pin = 0;
        if (sumP5 > 0) pin += ip5 / sumP5;
        if (sumP6 > 0) pin += dmb22 / sumP6 + dmb23 / sumP6;
        return pin * 100.0;
    }

    // ===================================================================================
    // X. Factor / LHSV
    // ===================================================================================

    /** X. Factor = CHX + Benzene + C7+ (wt%). */
    static double xFactor(double chx, double benzene, double c7plus) {
        return chx + benzene + c7plus;
    }

    /** LHSV (1/h) = (flow ton/h / density ton/m3) / catalyst volume m3. */
    static double lhsv(double densityTonPerM3, double flowTonPerH, double catalystM3) {
        if (densityTonPerM3 <= 0 || catalystM3 <= 0) return 0;
        return (flowTonPerH / densityTonPerM3) / catalystM3;
    }

    // ===================================================================================
    // H2/HC ratio
    // ===================================================================================

    /** Molecular weights: H2, C1, C2, C3, iC4, nC4, iC5, nC5 (make-up and recycle gas). */
    static final double[] GAS_MW = {2.016, 16.04, 30.07, 44.10, 58.12, 58.12, 72.15, 72.15};

    /**
     * Feed components of the H2/HC page, in the order of the table (22 components):
     * IC4, NC4, IC5, NC5, 2.2DMB, CP, 2.3DMB, 2MP, 3MP, N.HEX, 2.2DMP-C7, MCP, 2.4DMP-C7, BEN,
     * C.HEX, 2M-HEX-C7, 2.3DMP-C7, 3M-HEX-C7, CIS-1.3-DMCP-C7, TRANS-1.3-DMCP-C7, N-HEP-C7, MCH-C7.
     */
    static final double[] PRODUCT_MW = {
            58.12, 58.12, 72.15, 72.15, 86.18, 70.13,
            86.18, 86.18, 86.18, 86.18, 100.20, 84.16,
            100.20, 78.11, 84.16, 100.20, 100.20, 100.20,
            98.19, 98.19, 100.20, 98.19
    };

    /** (percent / 100) x MW for each component. */
    static double[] mwContributions(double[] percent, double[] mw) {
        double[] out = new double[mw.length];
        for (int i = 0; i < mw.length; i++) {
            out[i] = percent[i] / 100.0 * mw[i];
        }
        return out;
    }

    static double sum(double[] values) {
        double s = 0;
        for (double v : values) s += v;
        return s;
    }

    /** kmol/h = (kg/h) / (kg/kmol). */
    static double molarFlow(double massKgPerH, double avgMw) {
        return avgMw > 0 ? massKgPerH / avgMw : 0;
    }

    static double h2MolarFlow(double molarFlow, double h2Percent) {
        return molarFlow * (h2Percent / 100.0);
    }

    /** H2/HC = (H2 make-up + H2 recycle) / feed molar flow. */
    static double h2hcRatio(double h2MakeUp, double h2Recycle, double feedMolar) {
        return feedMolar > 0 ? (h2MakeUp + h2Recycle) / feedMolar : 0;
    }
}
