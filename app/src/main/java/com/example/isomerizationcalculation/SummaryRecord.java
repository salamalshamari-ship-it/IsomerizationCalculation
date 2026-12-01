package com.example.isomerizationcalculation;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * The summary figures saved by one press of the save button. One record = one row of the
 * cumulative Excel file and one row of the app's history database. No Android dependencies.
 */
final class SummaryRecord {

    static final String[] HEADERS = {
            "Date & time", "Yield (%)", "RON", "PIN (%)", "X. Factor (wt%)", "LHSV (1/hr)",
            "H2/HC ratio (mol/mol)",
            "Avg. M.Wt Make Up (g/mol)", "Avg. M.Wt Recycle (g/mol)", "Avg. M.Wt Feed (g/mol)",
            "Molar flow Make Up (kmol/hr)", "Molar flow Recycle (kmol/hr)", "Molar flow Feed (kmol/hr)",
            "H2 molar flow Make Up (kmol/hr)", "H2 molar flow Recycle (kmol/hr)"
    };

    /** The figures the trend chart can show, in the order of the chips on the Summary screen. */
    static final String[] TREND_NAMES = {"X. Factor", "H2/HC", "RON", "PIN", "Yield", "LHSV"};
    static final String[] TREND_UNITS = {"wt%", "mol/mol", "", "%", "%", "1/hr"};

    /** Row id in the history database (0 for a record that is not saved yet). */
    final long id;
    /** The values typed on the calculator tabs when it was saved (InputsJson), or null. */
    final String inputs;
    final long savedAt;
    final double yieldPct, ron, pin, xFactor, lhsv, h2hc;
    final double mwMakeUp, mwRecycle, mwFeed;
    final double molarMakeUp, molarRecycle, molarFeed;
    final double h2MolarMakeUp, h2MolarRecycle;

    SummaryRecord(long savedAt, double yieldPct, double ron, double pin, double xFactor, double lhsv,
                  double h2hc, double mwMakeUp, double mwRecycle, double mwFeed,
                  double molarMakeUp, double molarRecycle, double molarFeed,
                  double h2MolarMakeUp, double h2MolarRecycle) {
        this(0, null, savedAt, yieldPct, ron, pin, xFactor, lhsv, h2hc, mwMakeUp, mwRecycle, mwFeed,
                molarMakeUp, molarRecycle, molarFeed, h2MolarMakeUp, h2MolarRecycle);
    }

    private SummaryRecord(long id, String inputs, long savedAt, double yieldPct, double ron,
                          double pin, double xFactor, double lhsv, double h2hc,
                          double mwMakeUp, double mwRecycle, double mwFeed,
                          double molarMakeUp, double molarRecycle, double molarFeed,
                          double h2MolarMakeUp, double h2MolarRecycle) {
        this.id = id;
        this.inputs = inputs;
        this.savedAt = savedAt;
        this.yieldPct = yieldPct;
        this.ron = ron;
        this.pin = pin;
        this.xFactor = xFactor;
        this.lhsv = lhsv;
        this.h2hc = h2hc;
        this.mwMakeUp = mwMakeUp;
        this.mwRecycle = mwRecycle;
        this.mwFeed = mwFeed;
        this.molarMakeUp = molarMakeUp;
        this.molarRecycle = molarRecycle;
        this.molarFeed = molarFeed;
        this.h2MolarMakeUp = h2MolarMakeUp;
        this.h2MolarRecycle = h2MolarRecycle;
    }

    /** The same figures with a database id and the saved inputs. */
    SummaryRecord with(long newId, String newInputs) {
        return new SummaryRecord(newId, newInputs, savedAt, yieldPct, ron, pin, xFactor, lhsv, h2hc,
                mwMakeUp, mwRecycle, mwFeed, molarMakeUp, molarRecycle, molarFeed,
                h2MolarMakeUp, h2MolarRecycle);
    }

    /** The same record at another time of saving. */
    SummaryRecord atTime(long newSavedAt) {
        return new SummaryRecord(id, inputs, newSavedAt, yieldPct, ron, pin, xFactor, lhsv, h2hc,
                mwMakeUp, mwRecycle, mwFeed, molarMakeUp, molarRecycle, molarFeed,
                h2MolarMakeUp, h2MolarRecycle);
    }

    /** The 14 figures in the order of the Excel columns after the date. */
    double[] figureArray() {
        return figures();
    }

    /** The figure for the trend chart (see TREND_NAMES). */
    double trendValue(int metric) {
        switch (metric) {
            case 0: return xFactor;
            case 1: return h2hc;
            case 2: return ron;
            case 3: return pin;
            case 4: return yieldPct;
            case 5: return lhsv;
            default: throw new IllegalArgumentException("metric " + metric);
        }
    }

    /** True when every figure equals the other record's (the time of saving is not compared). */
    boolean sameFigures(SummaryRecord o) {
        double[] a = figures(), b = o.figures();
        for (int i = 0; i < a.length; i++) {
            if (Math.abs(a[i] - b[i]) > 1e-9) return false;
        }
        return true;
    }

    private double[] figures() {
        return new double[]{yieldPct, ron, pin, xFactor, lhsv, h2hc, mwMakeUp, mwRecycle, mwFeed,
                molarMakeUp, molarRecycle, molarFeed, h2MolarMakeUp, h2MolarRecycle};
    }

    /** One Excel row: the date as text, then the figures as numbers. */
    Object[] cells() {
        return new Object[]{
                new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(savedAt)),
                yieldPct, ron, pin, xFactor, lhsv, h2hc,
                mwMakeUp, mwRecycle, mwFeed,
                molarMakeUp, molarRecycle, molarFeed,
                h2MolarMakeUp, h2MolarRecycle
        };
    }

    /** The whole cumulative sheet: a header row and one row per saved record, oldest first. */
    static SheetData sheet(List<SummaryRecord> records) {
        SheetData s = new SheetData("Summary");
        s.header((Object[]) HEADERS);
        for (SummaryRecord r : records) s.add(r.cells());
        return s;
    }
}
