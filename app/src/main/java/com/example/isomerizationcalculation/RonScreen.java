package com.example.isomerizationcalculation;

import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

/** RON and PIN from the GC areas of 15 components. */
final class RonScreen extends Screen {

    private static final int[] AREA_IDS = {
            R.id.area_ic4, R.id.area_nc4, R.id.area_ic5, R.id.area_nc5, R.id.area_cp,
            R.id.area_22dmb, R.id.area_23dmb, R.id.area_2mp, R.id.area_3mp, R.id.area_nc6,
            R.id.area_mcp, R.id.area_benzene, R.id.area_chx, R.id.area_p7plus, R.id.area_n7plus
    };
    private static final int[] PERCENT_IDS = {
            R.id.per_ic4, R.id.per_nc4, R.id.per_ic5, R.id.per_nc5, R.id.per_cp,
            R.id.per_22dmb, R.id.per_23dmb, R.id.per_2mp, R.id.per_3mp, R.id.per_nc6,
            R.id.per_mcp, R.id.per_benzene, R.id.per_chx, R.id.per_p7plus, R.id.per_n7plus
    };
    private static final int[] SUM_IDS = {
            R.id.sum_ic4, R.id.sum_nc4, R.id.sum_ic5, R.id.sum_nc5, R.id.sum_cp,
            R.id.sum_22dmb, R.id.sum_23dmb, R.id.sum_2mp, R.id.sum_3mp, R.id.sum_nc6,
            R.id.sum_mcp, R.id.sum_benzene, R.id.sum_chx, R.id.sum_p7plus, R.id.sum_n7plus
    };

    private final EditText[] area = new EditText[AREA_IDS.length];
    private final TextView[] fraction = new TextView[AREA_IDS.length];
    private final TextView[] contribution = new TextView[AREA_IDS.length];
    private final TextView tvRon;
    private final TextView tvPin;
    private final TextView tvAreaSum;

    /** The N7+ field. */
    private final EditText n7;
    /**
     * N7+ as the user typed it. While the field is not being edited it shows N7+ - P7+ instead,
     * and this value is what the calculation uses.
     */
    private String n7Kept = "";

    RonScreen(View root) {
        super(root);
        for (int i = 0; i < AREA_IDS.length; i++) {
            area[i] = find(AREA_IDS[i]);
            fraction[i] = find(PERCENT_IDS[i]);
            contribution[i] = find(SUM_IDS[i]);
        }
        tvRon = find(R.id.tv_final_ron);
        tvPin = find(R.id.tv_final_pin);
        tvAreaSum = find(R.id.tv_sum_ron_area);

        n7 = area[Calc.IDX_N7PLUS];
        n7.setOnFocusChangeListener((v, focused) -> {
            if (focused) {
                // Editing: show the typed value again so it can be changed digit by digit.
                if (!n7.getText().toString().equals(n7Kept)) {
                    n7.setText(n7Kept);
                    n7.setSelection(n7.length());
                }
            } else {
                // Done editing: remember what was typed; the field now shows N7+ - P7+.
                n7Kept = n7.getText().toString();
            }
            recalculate();
        });

        // Every typed or deleted character in any field recalculates (P7+ included).
        onChange(this::recalculate, area);
        recalculate();
    }

    /** N7+ as typed: the live text while editing, otherwise the kept value. */
    private String n7Text() {
        return n7.hasFocus() ? n7.getText().toString() : n7Kept;
    }

    @Override
    protected String rawText(EditText field) {
        return field == n7 ? n7Text() : super.rawText(field);
    }

    @Override
    protected void setRawText(EditText field, String text) {
        if (field != n7) {
            super.setRawText(field, text);
            return;
        }
        n7Kept = text;
        if (n7.hasFocus()) n7.setText(text);
        else showN7Display();
    }

    /** Writes N7+ - P7+ into the N7+ field while it is not being edited. */
    private void showN7Display() {
        String shown = Num.isBlank(n7Kept)
                ? ""
                : Num.fixed(Num.parse(n7Kept) - Num.parse(area[Calc.IDX_P7PLUS].getText()), 4);
        if (!shown.equals(n7.getText().toString())) {
            n7.setText(shown);
        }
    }

    private Calc.RonResult compute() {
        double[] values = new double[area.length];
        for (int i = 0; i < area.length; i++) {
            values[i] = i == Calc.IDX_N7PLUS ? Num.parse(n7Text()) : Num.parse(area[i].getText());
        }
        boolean n7Entered = !Num.isBlank(n7Text());
        return Calc.ron(values, n7Entered);
    }

    double ron() {
        return compute().ron;
    }

    double pin() {
        return compute().pin;
    }

    @Override
    protected void recalculate() {
        if (!n7.hasFocus()) showN7Display();
        Calc.RonResult r = compute();
        for (int i = 0; i < area.length; i++) {
            fraction[i].setText(Num.fixed(r.fraction[i], 4));
            contribution[i].setText(Num.fixed(r.contribution[i], 4));
        }
        tvRon.setText(Num.fixed(r.ron, 4));
        tvPin.setText(Num.fixed(r.pin, 4));
        tvAreaSum.setText(Num.fixed(r.areaSum, 2));
    }
}
