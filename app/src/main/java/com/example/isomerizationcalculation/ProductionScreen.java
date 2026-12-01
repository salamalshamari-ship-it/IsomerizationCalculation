package com.example.isomerizationcalculation;

import android.content.Context;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import java.util.Locale;

/** Feed / Saladin / North / LPG volumes, yield and hourly rates (full-day operation). */
final class ProductionScreen extends Screen {

    /** One input line: mass flow (ton/day) and density (ton/m3). */
    private final class Line {
        final EditText ton;
        final EditText density;

        Line(int tonId, int densityId) {
            ton = find(tonId);
            density = find(densityId);
        }

        double volume() {
            return Calc.volumeM3(Num.parse(ton.getText()), Num.parse(density.getText()), false, 0);
        }

        double hourlyRate() {
            return Calc.hourlyRateM3(Num.parse(ton.getText()), Num.parse(density.getText()));
        }
    }

    private final Line feed;
    private final Line saladin;
    private final Line north;
    private final Line lpg;
    private final TextView tvYield;
    private final TextView tvTotal;
    private final TextView tvDetails;

    ProductionScreen(View root) {
        super(root);

        feed = new Line(R.id.editFeedTon, R.id.editFeedDensity);
        saladin = new Line(R.id.editSaladinTon, R.id.editSaladinDensity);
        north = new Line(R.id.editNorthTon, R.id.editNorthDensity);
        lpg = new Line(R.id.editLpgTon, R.id.editLpgDensity);

        tvYield = find(R.id.tvYield);
        tvTotal = find(R.id.tvTotalProduction);
        tvDetails = find(R.id.textResult);

        // North density is always the Saladin density.
        onChange(() -> north.density.setText(saladin.density.getText().toString()), saladin.density);

        onChange(this::recalculate,
                feed.ton, feed.density,
                saladin.ton, saladin.density,
                north.ton, north.density,
                lpg.ton, lpg.density);

        recalculate();
    }

    /** Yield (%) = (Saladin + North) / Feed x 100. */
    double yieldPercent() {
        return Calc.yieldPercent(saladin.volume() + north.volume(), feed.volume());
    }

    @Override
    protected void recalculate() {
        Context ctx = root.getContext();

        double feedVol = feed.volume();
        double saladinVol = saladin.volume();
        double northVol = north.volume();
        double lpgVol = lpg.volume();
        double totalProd = saladinVol + northVol;
        double yield = Calc.yieldPercent(totalProd, feedVol);

        String unit = ctx.getString(R.string.iso_unit_m3_day);
        String rateUnit = ctx.getString(R.string.iso_unit_m3_hr);

        tvYield.setText(String.format(Locale.US, "%.2f%%", yield));
        tvTotal.setText(ctx.getString(R.string.iso_result_total) + ": " + whole(totalProd) + " " + unit);

        tvDetails.setText(new ResultText(ctx, 14, 10)
                .heading(ctx.getString(R.string.iso_result_volumes) + " (" + unit + ")")
                .row("Feed", whole(feedVol))
                .row("Saladin", whole(saladinVol))
                .row("North", whole(northVol))
                .row("L.P.G gas", whole(lpgVol))
                .gap()
                .heading(ctx.getString(R.string.iso_result_rates) + " (" + rateUnit + ")")
                .row("Feed", whole(feed.hourlyRate()))
                .row("Saladin", whole(saladin.hourlyRate()))
                .row("North", whole(north.hourlyRate()))
                .row("Sal + North", whole(saladin.hourlyRate() + north.hourlyRate()))
                .row("L.P.G gas", whole(lpg.hourlyRate()))
                .build());
    }

    private static String whole(double v) {
        return String.format(Locale.US, "%.0f", v);
    }
}
