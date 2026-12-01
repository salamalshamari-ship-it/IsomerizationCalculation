package com.example.isomerizationcalculation;

import android.content.Context;
import android.view.View;
import android.widget.TextView;
import com.google.android.material.chip.ChipGroup;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;

/**
 * Summary of the RON, X-Factor, LHSV and H2/HC results, in the same card style as the Production
 * screen. X. Factor and H2/HC are shown in highlighted cards at the top. Below them a curve shows
 * how the saved figures changed over time, read from the app's history database. It has no inputs
 * of its own and refreshes every time it is opened.
 */
final class SummaryScreen extends Screen {

    private final ProductionScreen production;
    private final RonScreen ron;
    private final XFactorScreen xFactor;
    private final LhsvScreen lhsv;
    private final H2HcScreen h2hc;

    /** The chart shows at most this many of the latest records, so the curve stays readable. */
    private static final int MAX_POINTS = 60;
    private static final int[] CHIP_IDS = {
            R.id.chipXFactor, R.id.chipH2hc, R.id.chipRon, R.id.chipPin, R.id.chipYield, R.id.chipLhsv
    };

    private final TextView tvRon;
    private final TextView tvPin;
    private final TextView tvXFactor;
    private final TextView tvH2hc;
    private final TextView tvLhsv;
    private boolean triedImport;
    private final TextView tvDetails;
    private final TrendChartView chart;
    private final TextView tvTrendInfo;

    private List<SummaryRecord> history = new ArrayList<>();
    private int metric = 0;

    SummaryScreen(View root, ProductionScreen production, RonScreen ron, XFactorScreen xFactor,
                  LhsvScreen lhsv, H2HcScreen h2hc) {
        super(root);
        this.production = production;
        this.ron = ron;
        this.xFactor = xFactor;
        this.lhsv = lhsv;
        this.h2hc = h2hc;
        tvRon = find(R.id.tvSummaryRon);
        tvPin = find(R.id.tvSummaryPin);
        tvXFactor = find(R.id.tvSummaryXFactor);
        tvH2hc = find(R.id.tvSummaryH2hc);
        tvLhsv = find(R.id.tvSummaryLhsv);
        tvDetails = find(R.id.textSummary);
        chart = find(R.id.trendChart);
        tvTrendInfo = find(R.id.tvTrendInfo);

        ChipGroup chips = find(R.id.chipsTrend);
        chips.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            for (int i = 0; i < CHIP_IDS.length; i++) {
                if (CHIP_IDS[i] == checkedIds.get(0)) {
                    metric = i;
                    showTrend();
                    return;
                }
            }
        });
        recalculate();
    }

    @Override
    protected void onShown() {
        recalculate();
        refreshTrend();
    }

    /** Reloads the saved records from the database and redraws the curve. */
    void refreshTrend() {
        try {
            Context c = root.getContext();
            history = HistoryDb.loadAll(c);
            if (history.isEmpty() && !triedImport) {
                // The database is new or empty: fill it from the Excel file of earlier saves.
                triedImport = true;
                java.io.InputStream in = ExportManager.openExisting(c);
                if (in != null) {
                    try (java.io.InputStream stream = in) {
                        HistoryDb.importMissing(c,
                                RecordImporter.fromRows(XlsxReader.read(stream)));
                    } catch (Exception ignored) {
                        // unreadable file: the chart simply starts empty
                    }
                    history = HistoryDb.loadAll(c);
                }
            }
        } catch (RuntimeException e) {
            history = new ArrayList<>();
        }
        showTrend();
    }

    /** True when anything is typed on any of the calculator tabs. */
    private boolean anyInput() {
        for (Screen s : new Screen[]{production, ron, xFactor, lhsv, h2hc}) {
            if (Screen.hasInput(s.snapshot())) return true;
        }
        return false;
    }

    /**
     * Draws the saved records and, after them, the figures typed right now. The chart therefore
     * has something to show without waiting for a save. The current point is left out when it
     * is the same as the last saved record (just after saving) or when nothing is entered.
     */
    private void showTrend() {
        Context ctx = root.getContext();
        int total = history.size();

        SummaryRecord now = anyInput() ? record(System.currentTimeMillis()) : null;
        if (now != null && total > 0 && now.sameFigures(history.get(total - 1))) now = null;
        boolean hasNow = now != null;

        int saved = Math.min(total, hasNow ? MAX_POINTS - 1 : MAX_POINTS);
        int from = total - saved;
        int n = saved + (hasNow ? 1 : 0);

        double[] values = new double[n];
        long[] times = new long[n];
        for (int i = 0; i < saved; i++) {
            SummaryRecord r = history.get(from + i);
            values[i] = r.trendValue(metric);
            times[i] = r.savedAt;
        }
        if (hasNow) {
            values[n - 1] = now.trendValue(metric);
            times[n - 1] = now.savedAt;
        }
        chart.setData(values, times, SummaryRecord.TREND_UNITS[metric], hasNow);

        SimpleDateFormat day = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        tvTrendInfo.setText("");
        String countLine = ctx.getString(R.string.iso_trend_saved_count, total);
        if (n == 0) {
            tvTrendInfo.setText(R.string.iso_trend_empty);
        } else if (n == 1 && hasNow) {
            tvTrendInfo.setText(R.string.iso_trend_current_only);
        } else if (n == 1) {
            tvTrendInfo.setText(R.string.iso_trend_one);
        } else if (hasNow) {
            tvTrendInfo.setText(ctx.getString(R.string.iso_trend_info_now, saved,
                    day.format(new Date(times[0]))));
        } else {
            String first = day.format(new Date(times[0]));
            String last = day.format(new Date(times[n - 1]));
            tvTrendInfo.setText(total > n
                    ? ctx.getString(R.string.iso_trend_info_last, n, total, first, last)
                    : ctx.getString(R.string.iso_trend_info, n, first, last));
        }
        tvTrendInfo.append("\n" + countLine);
    }

    @Override
    protected void recalculate() {
        Context ctx = root.getContext();
        h2hc.recalculate();

        tvXFactor.setText(Num.fixed(xFactor.value(), 4));
        tvH2hc.setText(Num.fixed(h2hc.ratio(), 4));
        tvLhsv.setText(Num.fixed(lhsv.value(), 4));
        tvRon.setText(Num.fixed(ron.ron(), 4));
        tvPin.setText(Num.fixed(ron.pin(), 4));

        tvDetails.setText(new ResultText(ctx, 18, 10)
                .heading("H2/HC")
                .row("Avg. M.Wt Make Up", Num.fixed(h2hc.makeUpAvgMw(), 4), "g/mol")
                .row("Avg. M.Wt Recycle", Num.fixed(h2hc.recycleAvgMw(), 4), "g/mol")
                .row("Avg. M.Wt Feed", Num.fixed(h2hc.feedAvgMw(), 4), "g/mol")
                .row("Molar Make Up", Num.fixed(h2hc.makeUpMolar(), 4), "kmol/hr")
                .row("Molar Recycle", Num.fixed(h2hc.recycleMolar(), 4), "kmol/hr")
                .row("Molar Feed", Num.fixed(h2hc.feedMolar(), 4), "kmol/hr")
                .row("H2 Molar Make Up", Num.fixed(h2hc.makeUpH2Molar(), 4), "kmol/hr")
                .row("H2 Molar Recycle", Num.fixed(h2hc.recycleH2Molar(), 4), "kmol/hr")
                .build());
    }

    /** Everything typed on the calculator tabs, keyed by field name. */
    private Map<String, String> allInputs() {
        Map<String, String> all = new LinkedHashMap<>();
        for (Screen screen : new Screen[]{production, ron, xFactor, lhsv, h2hc}) {
            all.putAll(screen.namedInputs());
        }
        return all;
    }

    /** Fills the calculator tabs with the values of a saved record. */
    void loadInputs(Map<String, String> values) {
        for (Screen screen : new Screen[]{production, ron, xFactor, lhsv, h2hc}) {
            screen.loadNamed(values);
        }
    }

    /** The figures to save now, as one record (with the typed values, so it can be reopened). */
    SummaryRecord record(long savedAt) {
        recalculate();
        return new SummaryRecord(savedAt,
                production.yieldPercent(),
                ron.ron(), ron.pin(), xFactor.value(), lhsv.value(), h2hc.ratio(),
                h2hc.makeUpAvgMw(), h2hc.recycleAvgMw(), h2hc.feedAvgMw(),
                h2hc.makeUpMolar(), h2hc.recycleMolar(), h2hc.feedMolar(),
                h2hc.makeUpH2Molar(), h2hc.recycleH2Molar())
                .with(0, InputsJson.encode(allInputs()));
    }
}
