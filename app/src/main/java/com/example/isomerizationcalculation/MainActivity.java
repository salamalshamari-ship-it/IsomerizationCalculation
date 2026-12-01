package com.example.isomerizationcalculation;

import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.snackbar.Snackbar;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.util.List;
import java.util.Map;

/**
 * Hosts the calculators and the summary. Only one is visible at a time. The five tabs are in the
 * bottom bar; the summary has its own full-width button under them, and its save button is the
 * only place that saves (database + cumulative Excel file).
 *
 * The camera button reads a photo of a GC lab report, and which report it is depends on the tab:
 * - RON tab: the PRODUCT analysis, which fills only the 15 RON fields;
 * - X-Factor and H2/HC tabs: the FEED analysis, which fills the X-Factor fields and the feed
 *   components of H2/HC (both read the same sheet).
 */
public class MainActivity extends AppCompatActivity {

    private static final String STATE_SCREEN = "current_screen";

    private static final int[] NAV_IDS = {
            R.id.btnShowProd, R.id.btnShowRon, R.id.btnShowXFactor, R.id.btnShowLHSV, R.id.btnShowH2HC
    };
    private static final int[] TITLES = {
            R.string.title_production, R.string.title_ron, R.string.title_xfactor,
            R.string.title_lhsv, R.string.title_h2hc, R.string.iso_title_summary
    };
    private static final int SUMMARY = 5;
    private static final int RON = 1, XFACTOR = 2, H2HC = 4;

    /** Which lab report the camera is reading. */
    private static final int SHEET_PRODUCT = 0, SHEET_FEED = 1;

    /** Field ids of the RON page, in GcParser.KEYS order. */
    private static final int[] RON_FIELDS = {
            R.id.area_ic4, R.id.area_nc4, R.id.area_ic5, R.id.area_nc5, R.id.area_cp,
            R.id.area_22dmb, R.id.area_23dmb, R.id.area_2mp, R.id.area_3mp, R.id.area_nc6,
            R.id.area_mcp, R.id.area_benzene, R.id.area_chx, R.id.area_p7plus, R.id.area_n7plus
    };
    /** Feed components of the H2/HC page, keyed the same way (keys without a feed field are skipped). */
    private static final String[] FEED_KEYS = {
            "ic4", "nc4", "ic5", "nc5", "22dmb", "cp",
            "23dmb", "2mp", "3mp", "nc6", "22dmpc7", "mcp",
            "24dmpc7", "benzene", "chx", "2mhexc7", "23dmpc7", "3mhexc7",
            "cis13dmcpc7", "trans13dmcpc7", "p7plus", "mchc7"
    };
    /** Everything a FEED report fills: the feed components plus the C7+ group of X-Factor. */
    private static final String[] FEED_REPORT_KEYS = {
            "ic4", "nc4", "ic5", "nc5", "22dmb", "cp",
            "23dmb", "2mp", "3mp", "nc6", "22dmpc7", "mcp",
            "24dmpc7", "benzene", "chx", "2mhexc7", "23dmpc7", "3mhexc7",
            "cis13dmcpc7", "trans13dmcpc7", "p7plus", "mchc7", "c7plus"
    };
    private static final int[] FEED_FIELDS = {
            R.id.area_ic4_product, R.id.area_nc4_product, R.id.area_ic5_product,
            R.id.area_nc5_product, R.id.area_22dmb_product, R.id.area_cp_product,
            R.id.area_23dmb_product, R.id.area_2mp_product, R.id.area_3mp_product,
            R.id.area_nc6_product, R.id.area_22dmpc7_product, R.id.area_mcp_product,
            R.id.area_24dmpc7_product, R.id.area_benzene_product, R.id.area_chx_product,
            R.id.area_2mhexc7_product, R.id.area_23dmpc7_product, R.id.area_3mhexc7_product,
            R.id.area_cis13dmcpc7_product, R.id.area_trans13dmcpc7_product, R.id.area_nhepc7_product,
            R.id.area_mchc7_product
    };

    private ProductionScreen production;
    private RonScreen ron;
    private XFactorScreen xFactor;
    private LhsvScreen lhsv;
    private H2HcScreen h2hc;
    private SummaryScreen summary;
    /** The saved record opened in the calculator for editing (0 when none). */
    private long editingId = 0;
    private long editingSavedAt = 0;
    private Screen[] screens;
    private int current = 0;

    private ScrollView scrollView;
    private TextView tvTitle;
    private View btnClear;
    private View btnCamera;
    private MaterialButtonToggleGroup navGroup;
    private View btnShowSummary;

    /** Where the camera writes the photo; set just before the camera opens. */
    private Uri pendingPhoto;
    /** The report being read now, fixed when the camera button is pressed. */
    private int labSheet = SHEET_FEED;

    private final ActivityResultLauncher<Uri> takePhoto = registerForActivityResult(
            new ActivityResultContracts.TakePicture(), ok -> {
                Uri photo = pendingPhoto;
                pendingPhoto = null;
                if (ok && photo != null) {
                    editThenRead(photo);
                } else if (photo != null) {
                    getContentResolver().delete(photo, null, null); // remove the empty entry
                }
            });

    private final ActivityResultLauncher<String> pickImage = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) editThenRead(uri);
            });

    private final ActivityResultLauncher<String[]> pickExcel = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) importExcel(uri);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        applySystemBarInsets();
        UpdateManager.checkInBackground(this);

        scrollView = findViewById(R.id.mainScrollView);
        tvTitle = findViewById(R.id.tvScreenTitle);
        navGroup = findViewById(R.id.navGroup);
        btnClear = findViewById(R.id.btnClear);
        btnCamera = findViewById(R.id.btnCamera);
        btnShowSummary = findViewById(R.id.btnShowSummary);

        production = new ProductionScreen(findViewById(R.id.main_content_layout));
        ron = new RonScreen(findViewById(R.id.includedRonLayout));
        xFactor = new XFactorScreen(findViewById(R.id.includedXFactorLayout));
        lhsv = new LhsvScreen(findViewById(R.id.includedLHSVLayout));
        h2hc = new H2HcScreen(findViewById(R.id.includedH2HCLayout));
        summary = new SummaryScreen(findViewById(R.id.includedSummaryLayout),
                production, ron, xFactor, lhsv, h2hc);
        screens = new Screen[]{production, ron, xFactor, lhsv, h2hc, summary};

        btnClear.setOnClickListener(v -> clearCurrentScreen());
        btnCamera.setOnClickListener(v -> chooseLabImage());
        btnShowSummary.setOnClickListener(v -> openSummary());
        findViewById(R.id.btnSaveExcel).setOnClickListener(v -> saveSummary());
        findViewById(R.id.btnRecords).setOnClickListener(v -> RecordsDialog.show(this, recordsHost));
        findViewById(R.id.btnImportExcel).setOnClickListener(v -> pickExcel.launch(new String[]{
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "application/octet-stream", "*/*"}));

        navGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            for (int i = 0; i < NAV_IDS.length; i++) {
                if (NAV_IDS[i] == checkedId) {
                    showScreen(i);
                    return;
                }
            }
        });

        int start = savedInstanceState != null ? savedInstanceState.getInt(STATE_SCREEN, 0) : 0;
        if (start < 0 || start >= screens.length) start = 0;
        if (start == SUMMARY) {
            openSummary();
        } else {
            navGroup.check(NAV_IDS[start]);
            showScreen(start);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        UpdateManager.resumePendingInstall(this);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_SCREEN, current);
    }

    /** Android 15+ draws the app edge to edge: keep content clear of the status and navigation bars. */
    private void applySystemBarInsets() {
        View rootLayout = findViewById(R.id.rootLayout);
        ViewCompat.setOnApplyWindowInsetsListener(rootLayout, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }

    private void openSummary() {
        navGroup.clearChecked();
        showScreen(SUMMARY);
    }

    private void showScreen(int index) {
        current = index;
        for (int i = 0; i < screens.length; i++) {
            screens[i].setVisible(i == index);
        }
        tvTitle.setText(TITLES[index]);
        // The summary has no inputs, so there is nothing to clear there.
        btnClear.setVisibility(index == SUMMARY ? View.INVISIBLE : View.VISIBLE);
        // The camera only has a job on the pages that take lab data, and its label says which report.
        boolean labPage = index == RON || index == XFACTOR || index == H2HC;
        btnCamera.setVisibility(labPage ? View.VISIBLE : View.INVISIBLE);
        if (labPage) {
            ((android.widget.TextView) btnCamera).setText(
                    index == RON ? R.string.iso_camera_product : R.string.iso_camera_feed);
        }
        hideKeyboard();
        scrollView.scrollTo(0, 0);
    }

    private void clearCurrentScreen() {
        if (current == SUMMARY) return;
        Screen screen = screens[current];
        Map<EditText, String> before = screen.snapshot();
        if (!Screen.hasInput(before)) return;

        hideKeyboard();
        screen.clear();
        Snackbar.make(findViewById(R.id.rootLayout), R.string.cleared_message, Snackbar.LENGTH_LONG)
                .setAnchorView(navGroup)
                .setAction(R.string.action_undo, v -> screen.restore(before))
                .show();
    }

    // ----- lab report photo -----

    private void chooseLabImage() {
        hideKeyboard();
        labSheet = current == RON ? SHEET_PRODUCT : SHEET_FEED;
        new AlertDialog.Builder(this)
                .setTitle(labSheet == SHEET_PRODUCT
                        ? R.string.iso_camera_title_product : R.string.iso_camera_title_feed)
                .setItems(new String[]{
                        getString(R.string.iso_camera_take),
                        getString(R.string.iso_camera_gallery)
                }, (dialog, which) -> {
                    if (which == 0) takeLabPhoto();
                    else pickImage.launch("image/*");
                })
                .show();
    }

    private void takeLabPhoto() {
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME, "GC_" + System.currentTimeMillis() + ".jpg");
        v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
        v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Isomerization Unit");
        Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
        if (uri == null) {
            showMessage(getString(R.string.iso_gc_failed, "storage"));
            return;
        }
        pendingPhoto = uri;
        takePhoto.launch(uri);
    }

    /** Lets the user rotate and crop the picture, then reads the report from the result. */
    private void editThenRead(Uri uri) {
        ImageEditor.show(this, uri, new ImageEditor.Callback() {
            @Override public void onDone(Bitmap bitmap) {
                showMessage(getString(R.string.iso_gc_reading));
                readLabImage(bitmap);
            }
            @Override public void onError(String message) {
                showMessage(getString(R.string.iso_edit_failed, message));
            }
        });
    }

    /** Reads the rows of the report from the picture, then fills the fields. */
    private void readLabImage(Bitmap bitmap) {
        TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener(text -> applyLabRows(GcScanner.rows(text)))
                .addOnFailureListener(e ->
                        showMessage(getString(R.string.iso_gc_failed, String.valueOf(e.getMessage()))));
    }

    /** A value found in the report, or 0 for a component the report does not list. */
    private static String valueText(Double v) {
        return v == null || v == 0 ? "0" : Num.fixed(v, 4);
    }

    private void applyLabRows(List<String> rows) {
        GcParser.Result r = GcParser.parse(rows);
        if (r.values.isEmpty()) {
            showMessage(getString(R.string.iso_gc_none));
            return;
        }
        if (labSheet == SHEET_PRODUCT) {
            applyProductSheet(r);
        } else {
            applyFeedSheet(r);
        }
    }

    /** PRODUCT report -> the 15 RON fields only. A component missing from the report is 0 (often BEN). */
    private void applyProductSheet(GcParser.Result r) {
        for (int i = 0; i < GcParser.KEYS.length; i++) {
            Double v = r.values.get(GcParser.KEYS[i]);
            // N7+ is shown as N7+ - P7+, so a missing N7+ takes P7+'s value and shows as 0.
            if (v == null && GcParser.KEYS[i].equals("n7plus")) v = r.values.get("p7plus");
            ron.setRawText(findViewById(RON_FIELDS[i]), valueText(v));
        }
        List<String> zeroed = GcParser.missingLabels(r, GcParser.KEYS);
        showMessage(getString(R.string.iso_gc_result_product,
                GcParser.TOTAL - zeroed.size(), GcParser.TOTAL, joinOrNone(zeroed)));
    }

    /** FEED report -> the X-Factor fields and the feed components of H2/HC; RON is not touched. */
    private void applyFeedSheet(GcParser.Result r) {
        setValue(xFactor, R.id.area_chx_xf, r.values.get("chx"));
        setValue(xFactor, R.id.area_benzene_xf, r.values.get("benzene"));
        setValue(xFactor, R.id.area_c7plus, r.values.get("c7plus"));
        for (int i = 0; i < FEED_KEYS.length; i++) {
            setValue(h2hc, FEED_FIELDS[i], r.values.get(FEED_KEYS[i]));
        }
        List<String> zeroed = GcParser.missingLabels(r, FEED_REPORT_KEYS);
        showMessage(getString(R.string.iso_gc_result_feed,
                FEED_REPORT_KEYS.length - zeroed.size(), FEED_REPORT_KEYS.length, joinOrNone(zeroed)));
    }

    private String joinOrNone(List<String> labels) {
        return labels.isEmpty() ? getString(R.string.iso_gc_missing_none) : String.join(", ", labels);
    }

    private void setValue(Screen screen, int fieldId, Double v) {
        screen.setRawText(findViewById(fieldId), valueText(v));
    }

    // ----- save -----

    /** What the records list asks of this screen. */
    private final RecordsDialog.Host recordsHost = new RecordsDialog.Host() {
        @Override
        public void onRecordsChanged() {
            try {
                ExportManager.saveCumulative(MainActivity.this,
                        SummaryRecord.sheet(HistoryDb.loadAll(MainActivity.this)));
            } catch (Exception e) {
                showMessage(getString(R.string.iso_excel_failed, String.valueOf(e.getMessage())));
                return;
            }
            summary.refreshTrend();
            showMessage(getString(R.string.iso_records_changed));
        }

        @Override
        public void onOpenInCalculator(SummaryRecord record) {
            summary.loadInputs(InputsJson.decode(record.inputs));
            editingId = record.id;
            editingSavedAt = record.savedAt;
            ((TextView) findViewById(R.id.btnSaveExcel)).setText(R.string.iso_update_summary);
            navGroup.check(NAV_IDS[0]);
            showMessage(getString(R.string.iso_editing_open,
                    new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                            .format(new java.util.Date(record.savedAt))));
        }
    };

    /**
     * Saves the summary: one new record in the app's database (or an update of the record opened
     * for editing), then the cumulative Excel file is rewritten with every record so far.
     */
    private void saveSummary() {
        hideKeyboard();

        boolean anyInput = false;
        for (int i = 0; i < SUMMARY; i++) {
            if (Screen.hasInput(screens[i].snapshot())) {
                anyInput = true;
                break;
            }
        }
        if (!anyInput) {
            showMessage(getString(R.string.iso_nothing_to_save));
            return;
        }

        if (editingId != 0) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.iso_save_choice_title)
                    .setItems(new String[]{
                            getString(R.string.iso_save_update),
                            getString(R.string.iso_save_new)
                    }, (dialog, which) -> doSave(which == 0))
                    .setNegativeButton(R.string.iso_cancel, null)
                    .show();
            return;
        }
        doSave(false);
    }

    private void doSave(boolean updateOpened) {
        try {
            if (updateOpened) {
                SummaryRecord r = summary.record(editingSavedAt);
                HistoryDb.update(this, r.with(editingId, r.inputs));
            } else {
                HistoryDb.insert(this, summary.record(System.currentTimeMillis()));
            }
        } catch (Exception e) {
            showMessage(getString(R.string.iso_db_failed, String.valueOf(e.getMessage())));
            return;
        }
        editingId = 0;
        editingSavedAt = 0;
        ((TextView) findViewById(R.id.btnSaveExcel)).setText(R.string.iso_save_summary);

        List<SummaryRecord> all;
        String where;
        try {
            all = HistoryDb.loadAll(this);
            where = ExportManager.saveCumulative(this, SummaryRecord.sheet(all));
        } catch (Exception e) {
            showMessage(getString(R.string.iso_excel_failed, String.valueOf(e.getMessage())));
            return;
        }
        summary.refreshTrend();
        showMessage(getString(R.string.iso_saved_message, all.size(), where));
    }

    /** Adds the records of a chosen Excel file to the history database and redraws the chart. */
    private void importExcel(Uri uri) {
        try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) throw new java.io.IOException("cannot open the file");
            List<SummaryRecord> records = RecordImporter.fromRows(XlsxReader.read(in));
            int added = HistoryDb.importMissing(this, records);
            summary.refreshTrend();
            showMessage(records.isEmpty()
                    ? getString(R.string.iso_import_none)
                    : getString(R.string.iso_import_done, added, records.size()));
        } catch (Exception e) {
            showMessage(getString(R.string.iso_import_failed, String.valueOf(e.getMessage())));
        }
    }

    private void showMessage(String text) {
        Snackbar bar = Snackbar.make(findViewById(R.id.rootLayout), text, Snackbar.LENGTH_LONG)
                .setAnchorView(navGroup);
        TextView tv = bar.getView().findViewById(com.google.android.material.R.id.snackbar_text);
        if (tv != null) tv.setMaxLines(5);
        bar.show();
    }

    private void hideKeyboard() {
        View focused = getCurrentFocus();
        if (focused == null) return;
        focused.clearFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(focused.getWindowToken(), 0);
    }
}
