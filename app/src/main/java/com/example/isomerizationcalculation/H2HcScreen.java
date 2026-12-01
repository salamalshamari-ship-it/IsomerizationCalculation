package com.example.isomerizationcalculation;

import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

/**
 * H2/HC ratio from three streams: make-up gas, recycle gas and the feed composition.
 * Every result is recomputed whenever any input of the screen changes.
 */
final class H2HcScreen extends Screen {

    private static final int[] MAKEUP_INPUTS_IDS = {
            R.id.input_h2, R.id.input_c1, R.id.input_c2, R.id.input_c3,
            R.id.input_ic4, R.id.input_nc4, R.id.input_ic5, R.id.input_nc5
    };
    private static final int[] MAKEUP_MW_IDS = {
            R.id.mw_h2, R.id.mw_c1, R.id.mw_c2, R.id.mw_c3,
            R.id.mw_ic4, R.id.mw_nc4, R.id.mw_ic5, R.id.mw_nc5
    };
    private static final int[] RECYCLE_INPUTS_IDS = {
            R.id.input_h2_recycle, R.id.input_c1_recycle, R.id.input_c2_recycle, R.id.input_c3_recycle,
            R.id.input_ic4_recycle, R.id.input_nc4_recycle, R.id.input_ic5_recycle, R.id.input_nc5_recycle
    };
    private static final int[] RECYCLE_MW_IDS = {
            R.id.mw_h2_recycle, R.id.mw_c1_recycle, R.id.mw_c2_recycle, R.id.mw_c3_recycle,
            R.id.mw_ic4_recycle, R.id.mw_nc4_recycle, R.id.mw_ic5_recycle, R.id.mw_nc5_recycle
    };
    private static final int[] PRODUCT_INPUTS_IDS = {
            R.id.area_ic4_product, R.id.area_nc4_product, R.id.area_ic5_product, R.id.area_nc5_product,
            R.id.area_22dmb_product, R.id.area_cp_product, R.id.area_23dmb_product, R.id.area_2mp_product,
            R.id.area_3mp_product, R.id.area_nc6_product, R.id.area_22dmpc7_product, R.id.area_mcp_product,
            R.id.area_24dmpc7_product, R.id.area_benzene_product, R.id.area_chx_product, R.id.area_2mhexc7_product,
            R.id.area_23dmpc7_product, R.id.area_3mhexc7_product, R.id.area_cis13dmcpc7_product, R.id.area_trans13dmcpc7_product,
            R.id.area_nhepc7_product, R.id.area_mchc7_product
    };
    private static final int[] PRODUCT_MW_IDS = {
            R.id.mw_ic4_product, R.id.mw_nc4_product, R.id.mw_ic5_product, R.id.mw_nc5_product,
            R.id.mw_22dmb_product, R.id.mw_cp_product, R.id.mw_23dmb_product, R.id.mw_2mp_product,
            R.id.mw_3mp_product, R.id.mw_nc6_product, R.id.mw_22dmpc7_product, R.id.mw_mcp_product,
            R.id.mw_24dmpc7_product, R.id.mw_benzene_product, R.id.mw_chx_product, R.id.mw_2mhexc7_product,
            R.id.mw_23dmpc7_product, R.id.mw_3mhexc7_product, R.id.mw_cis13dmcpc7_product, R.id.mw_trans13dmcpc7_product,
            R.id.mw_nhepc7_product, R.id.mw_mchc7_product
    };

    /** One stream: a composition table plus its flow rate. */
    private final class Stream {
        final EditText[] inputs;
        final TextView[] contributions;
        final double[] molecularWeights;
        final EditText flow;
        /** Converts the flow field to kg/hr (1 for kg/hr, 1000 for t/hr). */
        final double kgPerFlowUnit;
        final TextView tvSum;
        final TextView tvAvgMw;
        final TextView tvMolar;
        /** Null for the feed stream, which has no hydrogen result. */
        final TextView tvH2Molar;

        double sumInput;
        double avgMw;
        double molarFlow;
        double h2MolarFlow;

        Stream(int[] inputIds, int[] mwIds, double[] mw, int flowId, double kgPerFlowUnit,
               int sumId, int avgMwId, int molarId, int h2MolarId) {
            this.inputs = new EditText[inputIds.length];
            this.contributions = new TextView[inputIds.length];
            for (int i = 0; i < inputIds.length; i++) {
                inputs[i] = find(inputIds[i]);
                contributions[i] = find(mwIds[i]);
            }
            this.molecularWeights = mw;
            this.flow = find(flowId);
            this.kgPerFlowUnit = kgPerFlowUnit;
            this.tvSum = find(sumId);
            this.tvAvgMw = find(avgMwId);
            this.tvMolar = find(molarId);
            this.tvH2Molar = h2MolarId == 0 ? null : (TextView) find(h2MolarId);
        }

        void recalculate() {
            double[] percent = new double[inputs.length];
            for (int i = 0; i < inputs.length; i++) {
                percent[i] = Num.parse(inputs[i].getText());
            }
            double[] mwc = Calc.mwContributions(percent, molecularWeights);
            for (int i = 0; i < mwc.length; i++) {
                contributions[i].setText(Num.fixed(mwc[i], 4));
            }
            avgMw = Calc.sum(mwc);
            sumInput = Calc.sum(percent);
            tvAvgMw.setText(Num.fixed(avgMw, 4));
            tvSum.setText(Num.fixed(sumInput, 2));

            molarFlow = Calc.molarFlow(Num.parse(flow.getText()) * kgPerFlowUnit, avgMw);
            tvMolar.setText(Num.fixed(molarFlow, 4));

            if (tvH2Molar != null) {
                h2MolarFlow = Calc.h2MolarFlow(molarFlow, percent[0]);
                tvH2Molar.setText(Num.fixed(h2MolarFlow, 4));
            }
        }

        void watch() {
            onChange(H2HcScreen.this::recalculate, inputs);
            onChange(H2HcScreen.this::recalculate, flow);
        }
    }

    private final Stream makeUp;
    private final Stream recycle;
    private final Stream feed;
    private final TextView tvRatio;
    private double ratio;

    H2HcScreen(View root) {
        super(root);
        makeUp = new Stream(MAKEUP_INPUTS_IDS, MAKEUP_MW_IDS, Calc.GAS_MW,
                R.id.input_makeup_flowrate, 1.0,
                R.id.tv_sum_makeup, R.id.tv_avg_mw, R.id.tv_molar_flowrate, R.id.tv_h2_molar_flowrate);
        recycle = new Stream(RECYCLE_INPUTS_IDS, RECYCLE_MW_IDS, Calc.GAS_MW,
                R.id.input_recycle_flowrate, 1000.0,
                R.id.tv_sum_recycle, R.id.tv_avg_mw_recycle, R.id.tv_molar_flowrate_recycle,
                R.id.tv_h2_molar_flowrate_recycle);
        feed = new Stream(PRODUCT_INPUTS_IDS, PRODUCT_MW_IDS, Calc.PRODUCT_MW,
                R.id.input_feed_flowrate, 1000.0,
                R.id.tv_sum_product, R.id.tv_avg_mw_product, R.id.tv_molar_flowrate_feed, 0);
        tvRatio = find(R.id.tv_h2_hc_ratio);

        makeUp.watch();
        recycle.watch();
        feed.watch();
    }

    @Override
    protected void recalculate() {
        makeUp.recalculate();
        recycle.recalculate();
        feed.recalculate();
        ratio = Calc.h2hcRatio(makeUp.h2MolarFlow, recycle.h2MolarFlow, feed.molarFlow);
        tvRatio.setText(Num.fixed(ratio, 4));
    }

    // Results for the Summary (valid after recalculate()).
    double ratio() { return ratio; }
    double makeUpAvgMw() { return makeUp.avgMw; }
    double recycleAvgMw() { return recycle.avgMw; }
    double feedAvgMw() { return feed.avgMw; }
    double makeUpMolar() { return makeUp.molarFlow; }
    double recycleMolar() { return recycle.molarFlow; }
    double feedMolar() { return feed.molarFlow; }
    double makeUpH2Molar() { return makeUp.h2MolarFlow; }
    double recycleH2Molar() { return recycle.h2MolarFlow; }
}
