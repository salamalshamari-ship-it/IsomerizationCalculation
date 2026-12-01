package com.example.isomerizationcalculation;

/** Compares version names such as "1.7.2" and "v1.10" (no Android dependencies). */
final class VersionCompare {

    private VersionCompare() {}

    /** True when {@code remote} is a higher version than {@code local}. */
    static boolean isNewer(String remote, String local) {
        int[] r = parts(remote);
        int[] l = parts(local);
        if (r.length == 0) return false; // not a version at all: never offer it
        int n = Math.max(r.length, l.length);
        for (int i = 0; i < n; i++) {
            int a = i < r.length ? r[i] : 0;
            int b = i < l.length ? l[i] : 0;
            if (a != b) return a > b;
        }
        return false;
    }

    /** The numbers of a version name: "v1.7.2-beta" gives 1, 7, 2. */
    static int[] parts(String version) {
        if (version == null) return new int[0];
        String s = version.trim();
        if (s.startsWith("v") || s.startsWith("V")) s = s.substring(1);
        int end = 0;
        while (end < s.length() && (Character.isDigit(s.charAt(end)) || s.charAt(end) == '.')) end++;
        s = s.substring(0, end);
        if (s.isEmpty()) return new int[0];
        String[] items = s.split("\\.");
        int[] out = new int[items.length];
        int count = 0;
        for (String item : items) {
            if (item.isEmpty()) continue;
            try {
                out[count++] = Integer.parseInt(item);
            } catch (NumberFormatException e) {
                return new int[0];
            }
        }
        int[] trimmed = new int[count];
        System.arraycopy(out, 0, trimmed, 0, count);
        return trimmed;
    }
}
