package com.example.isomerizationcalculation;

/**
 * The maths of the photo editor, with no Android dependencies so it can be tested on a PC.
 *
 * Conventions: the picture is shown rotated by {@code deg} degrees clockwise (screen y points
 * down) around its centre. "Rotated space" has its origin at that centre and is measured in
 * source pixels; a crop rectangle is given there as (left, top, width, height).
 */
final class ImageGeometry {

    private static final int WHITE = 0xFFFFFFFF;

    private ImageGeometry() {}

    /** Width and height of the box that contains a w x h picture rotated by deg. */
    static double[] rotatedSize(double w, double h, double deg) {
        double r = Math.toRadians(deg);
        double c = Math.abs(Math.cos(r)), s = Math.abs(Math.sin(r));
        return new double[]{w * c + h * s, w * s + h * c};
    }

    /** Scale that makes the whole rotated picture fit in a box. */
    static double fitScale(double w, double h, double deg, double boxW, double boxH) {
        double[] b = rotatedSize(w, h, deg);
        return Math.min(boxW / b[0], boxH / b[1]);
    }

    /** Angle in the range (-180, 180]. */
    static double normalize(double deg) {
        double a = deg % 360.0;
        if (a > 180.0) a -= 360.0;
        if (a <= -180.0) a += 360.0;
        return a;
    }

    /**
     * Renders a crop of the rotated picture. Output pixel (ox, oy) shows the point
     * (left + (ox + 0.5) * step, top + (oy + 0.5) * step) of rotated space; places outside the
     * picture are white. Bilinear sampling keeps the text smooth.
     */
    static int[] render(int[] src, int sw, int sh, double deg,
                        double left, double top, double step, int ow, int oh) {
        double r = Math.toRadians(deg);
        double cos = Math.cos(r), sin = Math.sin(r);
        double hw = sw / 2.0, hh = sh / 2.0;
        int[] out = new int[ow * oh];
        for (int oy = 0; oy < oh; oy++) {
            double py = top + (oy + 0.5) * step;
            for (int ox = 0; ox < ow; ox++) {
                double px = left + (ox + 0.5) * step;
                // Inverse of the clockwise rotation: back to source pixel coordinates.
                double sx = px * cos + py * sin + hw - 0.5;
                double sy = -px * sin + py * cos + hh - 0.5;
                out[oy * ow + ox] = sample(src, sw, sh, sx, sy);
            }
        }
        return out;
    }

    private static int sample(int[] src, int sw, int sh, double x, double y) {
        if (x < -1 || y < -1 || x > sw || y > sh) return WHITE;
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        double fx = x - x0, fy = y - y0;
        int p00 = pixel(src, sw, sh, x0, y0), p10 = pixel(src, sw, sh, x0 + 1, y0);
        int p01 = pixel(src, sw, sh, x0, y0 + 1), p11 = pixel(src, sw, sh, x0 + 1, y0 + 1);
        int result = 0xFF000000;
        for (int shift = 16; shift >= 0; shift -= 8) {
            double top = ((p00 >> shift) & 0xFF) * (1 - fx) + ((p10 >> shift) & 0xFF) * fx;
            double bottom = ((p01 >> shift) & 0xFF) * (1 - fx) + ((p11 >> shift) & 0xFF) * fx;
            int v = (int) Math.round(top * (1 - fy) + bottom * fy);
            result |= Math.max(0, Math.min(255, v)) << shift;
        }
        return result;
    }

    private static int pixel(int[] src, int sw, int sh, int x, int y) {
        if (x < 0 || y < 0 || x >= sw || y >= sh) return WHITE;
        return src[y * sw + x] | 0xFF000000;
    }
}
