package com.example.isomerizationcalculation;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;

/**
 * The app's own history: one row per save, with the summary figures in their own columns so a
 * trend chart can read them directly. Uses only the SQLite classes built into Android.
 */
final class HistoryDb extends SQLiteOpenHelper {

    private static final String NAME = "isomerization_history.db";
    private static final int VERSION = 3;
    static final String TABLE = "summary_records";

    private HistoryDb(Context ctx) {
        super(ctx.getApplicationContext(), NAME, null, VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        createTable(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        createTable(db);
        if (oldVersion < 3) {
            try {
                db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN inputs TEXT");
            } catch (RuntimeException alreadyThere) {
                // the column exists (a fresh table already has it)
            }
        }
    }

    private static void createTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "saved_at INTEGER NOT NULL, "          // milliseconds since 1970
                + "yield_pct REAL, ron REAL, pin REAL, xfactor REAL, lhsv REAL, h2hc REAL, "
                + "mw_makeup REAL, mw_recycle REAL, mw_feed REAL, "
                + "molar_makeup REAL, molar_recycle REAL, molar_feed REAL, "
                + "h2_molar_makeup REAL, h2_molar_recycle REAL, "
                + "inputs TEXT)");
    }

    private static ContentValues values(SummaryRecord r) {
        ContentValues v = new ContentValues();
        v.put("saved_at", r.savedAt);
        v.put("yield_pct", r.yieldPct);
        v.put("ron", r.ron);
        v.put("pin", r.pin);
        v.put("xfactor", r.xFactor);
        v.put("lhsv", r.lhsv);
        v.put("h2hc", r.h2hc);
        v.put("mw_makeup", r.mwMakeUp);
        v.put("mw_recycle", r.mwRecycle);
        v.put("mw_feed", r.mwFeed);
        v.put("molar_makeup", r.molarMakeUp);
        v.put("molar_recycle", r.molarRecycle);
        v.put("molar_feed", r.molarFeed);
        v.put("h2_molar_makeup", r.h2MolarMakeUp);
        v.put("h2_molar_recycle", r.h2MolarRecycle);
        v.put("inputs", r.inputs);
        return v;
    }

    /** Adds one record. Throws when it could not be written. */
    static void insert(Context ctx, SummaryRecord r) {
        HistoryDb helper = new HistoryDb(ctx);
        try {
            if (helper.getWritableDatabase().insert(TABLE, null, values(r)) < 0) {
                throw new IllegalStateException("insert failed");
            }
        } finally {
            helper.close();
        }
    }

    /** Replaces the record with the same id. Throws when no such record exists. */
    static void update(Context ctx, SummaryRecord r) {
        HistoryDb helper = new HistoryDb(ctx);
        try {
            int rows = helper.getWritableDatabase().update(TABLE, values(r), "id=?",
                    new String[]{String.valueOf(r.id)});
            if (rows != 1) throw new IllegalStateException("record not found");
        } finally {
            helper.close();
        }
    }

    static void delete(Context ctx, long id) {
        HistoryDb helper = new HistoryDb(ctx);
        try {
            helper.getWritableDatabase().delete(TABLE, "id=?", new String[]{String.valueOf(id)});
        } finally {
            helper.close();
        }
    }

    /**
     * Adds the records that are not in the database yet (same minute = already there) and
     * returns how many were added.
     */
    static int importMissing(Context ctx, List<SummaryRecord> records) {
        java.util.Set<Long> have = new java.util.HashSet<>();
        for (SummaryRecord r : loadAll(ctx)) have.add(r.savedAt / 60000L);
        int added = 0;
        for (SummaryRecord r : records) {
            if (have.add(r.savedAt / 60000L)) {
                insert(ctx, r);
                added++;
            }
        }
        return added;
    }

    /** Every saved record, oldest first. */
    static List<SummaryRecord> loadAll(Context ctx) {
        List<SummaryRecord> out = new ArrayList<>();
        HistoryDb helper = new HistoryDb(ctx);
        try {
            Cursor c = helper.getReadableDatabase().query(TABLE, null, null, null, null, null,
                    "saved_at ASC, id ASC");
            try {
                while (c.moveToNext()) {
                    int inputsCol = c.getColumnIndexOrThrow("inputs");
                    String inputs = c.isNull(inputsCol) ? null : c.getString(inputsCol);
                    out.add(new SummaryRecord(
                            c.getLong(c.getColumnIndexOrThrow("saved_at")),
                            col(c, "yield_pct"), col(c, "ron"), col(c, "pin"), col(c, "xfactor"),
                            col(c, "lhsv"), col(c, "h2hc"),
                            col(c, "mw_makeup"), col(c, "mw_recycle"), col(c, "mw_feed"),
                            col(c, "molar_makeup"), col(c, "molar_recycle"), col(c, "molar_feed"),
                            col(c, "h2_molar_makeup"), col(c, "h2_molar_recycle"))
                            .with(c.getLong(c.getColumnIndexOrThrow("id")), inputs));
                }
            } finally {
                c.close();
            }
        } finally {
            helper.close();
        }
        return out;
    }

    private static double col(Cursor c, String name) {
        return c.getDouble(c.getColumnIndexOrThrow(name));
    }
}
