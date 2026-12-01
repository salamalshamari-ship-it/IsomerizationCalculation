package com.example.isomerizationcalculation;

import android.graphics.Point;
import com.google.mlkit.vision.text.Text;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Turns the text recognised by ML Kit into table rows. A hand-held photo is rarely straight, so
 * the tilt of the text is measured first and positions are rotated back before lines are grouped:
 * pieces that sit on the same horizontal line are then joined, left to right, into one row.
 */
final class GcScanner {

    private GcScanner() {}

    private static final class Item {
        final String text;
        double x, y;      // centre, after removing the tilt
        final double h;   // line height
        Item(String text, double x, double y, double h) {
            this.text = text; this.x = x; this.y = y; this.h = h;
        }
    }

    static List<String> rows(Text text) {
        List<Item> items = new ArrayList<>();
        List<Double> angles = new ArrayList<>();
        for (Text.TextBlock block : text.getTextBlocks()) {
            for (Text.Line line : block.getLines()) {
                Point[] c = line.getCornerPoints();
                if (c == null || c.length < 4) continue;
                double cx = (c[0].x + c[1].x + c[2].x + c[3].x) / 4.0;
                double cy = (c[0].y + c[1].y + c[2].y + c[3].y) / 4.0;
                double h = Math.hypot(c[3].x - c[0].x, c[3].y - c[0].y);
                // Only lines with some width give a trustworthy angle.
                if (Math.hypot(c[1].x - c[0].x, c[1].y - c[0].y) > 2 * h) {
                    angles.add(Math.atan2(c[1].y - c[0].y, c[1].x - c[0].x));
                }
                items.add(new Item(line.getText(), cx, cy, Math.max(h, 1)));
            }
        }
        if (items.isEmpty()) return new ArrayList<>();

        // Median tilt of the text lines, then rotate every centre back by it.
        double tilt = 0;
        if (!angles.isEmpty()) {
            Collections.sort(angles);
            tilt = angles.get(angles.size() / 2);
        }
        double cos = Math.cos(tilt), sin = Math.sin(tilt);
        for (Item it : items) {
            double x = it.x * cos + it.y * sin;
            double y = -it.x * sin + it.y * cos;
            it.x = x;
            it.y = y;
        }

        Collections.sort(items, (a, b) -> Double.compare(a.y, b.y));

        List<List<Item>> rows = new ArrayList<>();
        List<Item> current = null;
        double rowCentre = 0, rowHeight = 0;
        for (Item it : items) {
            // Same row when the centre is within half a line height of the row's first piece.
            if (current != null && Math.abs(it.y - rowCentre) <= rowHeight / 2) {
                current.add(it);
            } else {
                current = new ArrayList<>();
                current.add(it);
                rows.add(current);
                rowCentre = it.y;
                rowHeight = it.h;
            }
        }

        List<String> out = new ArrayList<>();
        for (List<Item> row : rows) {
            Collections.sort(row, (a, b) -> Double.compare(a.x, b.x));
            StringBuilder sb = new StringBuilder();
            for (Item it : row) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(it.text);
            }
            out.add(sb.toString());
        }
        return out;
    }
}
