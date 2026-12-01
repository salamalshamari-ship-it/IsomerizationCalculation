package com.example.isomerizationcalculation;

import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

/** X. Factor = CHX + Benzene + C7+. */
final class XFactorScreen extends Screen {

    private final EditText chx;
    private final EditText benzene;
    private final EditText c7plus;
    private final TextView tvResult;

    XFactorScreen(View root) {
        super(root);
        chx = find(R.id.area_chx_xf);
        benzene = find(R.id.area_benzene_xf);
        c7plus = find(R.id.area_c7plus);
        tvResult = find(R.id.tv_final_xfactor);

        onChange(this::recalculate, chx, benzene, c7plus);
    }

    /** X. Factor in wt%. */
    double value() {
        return Calc.xFactor(Num.parse(chx.getText()), Num.parse(benzene.getText()),
                Num.parse(c7plus.getText()));
    }

    @Override
    protected void recalculate() {
        tvResult.setText(Num.fixed(value(), 4) + " wt%");
    }
}
