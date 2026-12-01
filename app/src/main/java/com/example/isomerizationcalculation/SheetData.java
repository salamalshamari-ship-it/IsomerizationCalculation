package com.example.isomerizationcalculation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * One sheet of the Excel report: a name and rows of cells. A cell is a {@link String}, a
 * {@link Number} or null (empty). No Android dependencies, so it can be tested on a PC.
 */
final class SheetData {

    final String name;
    final List<Object[]> rows = new ArrayList<>();
    final Set<Integer> boldRows = new HashSet<>();

    SheetData(String name) {
        this.name = name;
    }

    /** Appends a normal row (no arguments = an empty row). */
    SheetData add(Object... cells) {
        rows.add(cells);
        return this;
    }

    /** Appends a row shown in bold (titles and column headers). */
    SheetData header(Object... cells) {
        boldRows.add(rows.size());
        rows.add(cells);
        return this;
    }
}
