package com.example.isomerizationcalculation;

import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

/** Liquid hourly space velocity. */
final class LhsvScreen extends Screen {

    private final EditText density;
    private final EditText flowRate;
    private final EditText catalystVolume;
    private final TextView tvResult;

    LhsvScreen(View root) {
        super(root);
        density = find(R.id.editLHSVDensity);
        flowRate = find(R.id.editLHSVFlowRate);
        catalystVolume = find(R.id.editLHSVCatalystVolume);
        tvResult = find(R.id.tvLHSVResult);

        onChange(this::recalculate, density, flowRate, catalystVolume);
    }

    /** LHSV in 1/hr. */
    double value() {
        return Calc.lhsv(Num.parse(density.getText()), Num.parse(flowRate.getText()),
                Num.parse(catalystVolume.getText()));
    }

    @Override
    protected void recalculate() {
        tvResult.setText(Num.fixed(value(), 4) + " hr⁻¹");
    }
}
