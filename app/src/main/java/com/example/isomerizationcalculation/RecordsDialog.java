package com.example.isomerizationcalculation;

import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * The list of saved records, newest first. A record can be opened in the calculator (when its
 * typed values were saved), have its final figures edited by hand, or be deleted.
 */
final class RecordsDialog {

    /** What the screen behind the dialog has to do. */
    interface Host {
        /** A record was changed or deleted: rewrite the Excel file and redraw the chart. */
        void onRecordsChanged();

        /** Load the typed values of this record into the calculator tabs. */
        void onOpenInCalculator(SummaryRecord record);
    }

    private static final String DATE_FORMAT = "yyyy-MM-dd HH:mm";

    private RecordsDialog() {}

    static void show(Context ctx, Host host) {
        List<SummaryRecord> records;
        try {
            records = HistoryDb.loadAll(ctx);
        } catch (RuntimeException e) {
            records = new ArrayList<>();
        }
        if (records.isEmpty()) {
            new AlertDialog.Builder(ctx)
                    .setTitle(R.string.iso_records_title)
                    .setMessage(R.string.iso_records_empty)
                    .setPositiveButton(R.string.iso_records_close, null)
                    .show();
            return;
        }
        Collections.reverse(records);
        final List<SummaryRecord> list = records;
        String[] labels = new String[list.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = label(list.get(i));

        new AlertDialog.Builder(ctx)
                .setTitle(R.string.iso_records_title)
                .setItems(labels, (d, which) -> showActions(ctx, host, list.get(which)))
                .setPositiveButton(R.string.iso_records_close, null)
                .show();
    }

    private static String date(long time) {
        return new SimpleDateFormat(DATE_FORMAT, Locale.US).format(new Date(time));
    }

    private static String label(SummaryRecord r) {
        return date(r.savedAt) + (r.inputs != null ? "  \u270E" : "")
                + "\nRON " + Num.fixed(r.ron, 2) + "  |  H\u2082/HC " + Num.fixed(r.h2hc, 3)
                + "  |  X " + Num.fixed(r.xFactor, 2);
    }

    private static void showActions(Context ctx, Host host, SummaryRecord r) {
        boolean canOpen = r.inputs != null;
        List<String> items = new ArrayList<>();
        if (canOpen) items.add(ctx.getString(R.string.iso_record_open));
        items.add(ctx.getString(R.string.iso_record_edit));
        items.add(ctx.getString(R.string.iso_record_delete));

        String title = date(r.savedAt) + (canOpen ? "" : "\n" + ctx.getString(R.string.iso_record_old));
        new AlertDialog.Builder(ctx)
                .setTitle(title)
                .setItems(items.toArray(new String[0]), (d, which) -> {
                    int action = canOpen ? which : which + 1; // 0 open, 1 edit, 2 delete
                    if (action == 0) host.onOpenInCalculator(r);
                    else if (action == 1) showEditor(ctx, host, r);
                    else confirmDelete(ctx, host, r);
                })
                .setNegativeButton(R.string.iso_cancel, (d, w) -> show(ctx, host))
                .show();
    }

    private static void confirmDelete(Context ctx, Host host, SummaryRecord r) {
        new AlertDialog.Builder(ctx)
                .setTitle(R.string.iso_record_delete)
                .setMessage(R.string.iso_record_delete_confirm)
                .setPositiveButton(R.string.iso_delete, (d, w) -> {
                    try {
                        HistoryDb.delete(ctx, r.id);
                    } catch (RuntimeException e) {
                        Toast.makeText(ctx, String.valueOf(e.getMessage()), Toast.LENGTH_LONG).show();
                        return;
                    }
                    host.onRecordsChanged();
                    show(ctx, host);
                })
                .setNegativeButton(R.string.iso_cancel, (d, w) -> show(ctx, host))
                .show();
    }

    /** A number as text without trailing zeros, so an untouched field keeps its exact value. */
    private static String plain(double v) {
        String s = String.format(Locale.US, "%.6f", v);
        if (s.indexOf('.') >= 0) s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return s.isEmpty() ? "0" : s;
    }

    private static void showEditor(Context ctx, Host host, SummaryRecord r) {
        float dp = ctx.getResources().getDisplayMetrics().density;
        int pad = (int) (16 * dp);
        LinearLayout column = new LinearLayout(ctx);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(pad, pad / 2, pad, 0);

        final EditText[] fields = new EditText[SummaryRecord.HEADERS.length];
        final String[] original = new String[fields.length];
        double[] figures = r.figureArray();
        for (int i = 0; i < fields.length; i++) {
            TextView label = new TextView(ctx);
            label.setText(SummaryRecord.HEADERS[i]);
            label.setTextSize(12);
            label.setPadding(0, (int) (10 * dp), 0, 0);
            column.addView(label);

            EditText field = new EditText(ctx);
            field.setSingleLine(true);
            if (i == 0) {
                original[i] = date(r.savedAt);
                field.setInputType(InputType.TYPE_CLASS_DATETIME);
            } else {
                original[i] = plain(figures[i - 1]);
                field.setInputType(InputType.TYPE_CLASS_NUMBER
                        | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
            }
            field.setText(original[i]);
            fields[i] = field;
            column.addView(field);
        }
        ScrollView scroll = new ScrollView(ctx);
        scroll.addView(column);

        AlertDialog dialog = new AlertDialog.Builder(ctx)
                .setTitle(R.string.iso_record_edit)
                .setView(scroll)
                .setPositiveButton(R.string.iso_save, null)
                .setNegativeButton(R.string.iso_cancel, (d, w) -> show(ctx, host))
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener((View v) -> {
                    long time = r.savedAt;
                    String dateText = fields[0].getText().toString().trim();
                    if (!dateText.equals(original[0])) {
                        time = RecordImporter.parseDate(dateText);
                        if (time < 0) {
                            Toast.makeText(ctx, R.string.iso_edit_date_bad, Toast.LENGTH_LONG).show();
                            return;
                        }
                    }
                    double[] v2 = new double[figures.length];
                    for (int i = 0; i < v2.length; i++) {
                        String text = fields[i + 1].getText().toString();
                        v2[i] = text.trim().equals(original[i + 1]) ? figures[i] : Num.parse(text);
                    }
                    SummaryRecord edited = new SummaryRecord(time, v2[0], v2[1], v2[2], v2[3], v2[4],
                            v2[5], v2[6], v2[7], v2[8], v2[9], v2[10], v2[11], v2[12], v2[13])
                            .with(r.id, r.inputs);
                    try {
                        HistoryDb.update(ctx, edited);
                    } catch (RuntimeException e) {
                        Toast.makeText(ctx, String.valueOf(e.getMessage()), Toast.LENGTH_LONG).show();
                        return;
                    }
                    dialog.dismiss();
                    host.onRecordsChanged();
                    show(ctx, host);
                }));
        dialog.show();
    }
}
