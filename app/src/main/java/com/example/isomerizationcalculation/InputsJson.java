package com.example.isomerizationcalculation;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A flat map of text to text written as a small JSON object, used to keep the values typed on the
 * calculator tabs inside a saved record. No Android dependencies, so it can be tested on a PC.
 */
final class InputsJson {

    private InputsJson() {}

    static String encode(Map<String, String> map) {
        StringBuilder b = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, String> e : map.entrySet()) {
            if (!first) b.append(',');
            first = false;
            quote(b, e.getKey());
            b.append(':');
            quote(b, e.getValue());
        }
        return b.append('}').toString();
    }

    /** Never throws: text that is not valid gives the entries read so far (or none). */
    static Map<String, String> decode(String json) {
        Map<String, String> out = new LinkedHashMap<>();
        if (json == null) return out;
        int[] pos = {0};
        skipSpaces(json, pos);
        if (pos[0] >= json.length() || json.charAt(pos[0]) != '{') return out;
        pos[0]++;
        while (true) {
            skipSpaces(json, pos);
            if (pos[0] >= json.length() || json.charAt(pos[0]) == '}') return out;
            String key = readString(json, pos);
            if (key == null) return out;
            skipSpaces(json, pos);
            if (pos[0] >= json.length() || json.charAt(pos[0]) != ':') return out;
            pos[0]++;
            skipSpaces(json, pos);
            String value = readString(json, pos);
            if (value == null) return out;
            out.put(key, value);
            skipSpaces(json, pos);
            if (pos[0] < json.length() && json.charAt(pos[0]) == ',') pos[0]++;
        }
    }

    private static void quote(StringBuilder b, String s) {
        b.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
                    else b.append(c);
            }
        }
        b.append('"');
    }

    private static void skipSpaces(String s, int[] pos) {
        while (pos[0] < s.length() && Character.isWhitespace(s.charAt(pos[0]))) pos[0]++;
    }

    /** Reads a quoted string starting at pos; null when it is not one. */
    private static String readString(String s, int[] pos) {
        if (pos[0] >= s.length() || s.charAt(pos[0]) != '"') return null;
        StringBuilder b = new StringBuilder();
        int i = pos[0] + 1;
        while (i < s.length()) {
            char c = s.charAt(i++);
            if (c == '"') {
                pos[0] = i;
                return b.toString();
            }
            if (c != '\\') {
                b.append(c);
                continue;
            }
            if (i >= s.length()) return null;
            char n = s.charAt(i++);
            switch (n) {
                case 'n': b.append('\n'); break;
                case 'r': b.append('\r'); break;
                case 't': b.append('\t'); break;
                case 'u':
                    if (i + 4 > s.length()) return null;
                    try {
                        b.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                    } catch (NumberFormatException e) {
                        return null;
                    }
                    i += 4;
                    break;
                default: b.append(n);
            }
        }
        return null;
    }
}
