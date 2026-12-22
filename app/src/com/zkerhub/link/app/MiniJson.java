package com.zkerhub.link.app;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tiny pure-Java JSON reader (objects as {@code Map<String, Object>}, arrays as {@code List<Object>}, strings,
 * {@code Double}/{@code Long} numbers, {@code Boolean}, {@code null}). Runs identically on Android and plain-JVM tests
 * without external libraries or {@code org.json} stubs.
 */
final class MiniJson {
    private static final int MAX_DEPTH = 32;
    private final String s;
    private int i;

    private MiniJson(String s) {
        this.s = s == null ? "" : s;
    }

    static Object parse(String json) {
        MiniJson p = new MiniJson(json);
        p.ws();
        Object v = p.value(0);
        p.ws();
        if (p.i != p.s.length()) {
            throw new IllegalArgumentException("Trailing JSON at " + p.i);
        }
        return v;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> obj(Object v) {
        return v instanceof Map ? (Map<String, Object>) v : null;
    }

    @SuppressWarnings("unchecked")
    static List<Object> arr(Object v) {
        return v instanceof List ? (List<Object>) v : null;
    }

    static String str(Map<String, Object> m, String key, String def) {
        if (m == null) {
            return def;
        }
        Object v = m.get(key);
        return v instanceof String ? (String) v : def;
    }

    static long numLong(Map<String, Object> m, String key, long def) {
        if (m == null) {
            return def;
        }
        Object v = m.get(key);
        if (v instanceof Long) {
            return ((Long) v).longValue();
        }
        if (v instanceof Double) {
            return Math.round(((Double) v).doubleValue());
        }
        return def;
    }

    static int numInt(Map<String, Object> m, String key, int def) {
        return (int) numLong(m, key, def);
    }

    static double numDouble(Map<String, Object> m, String key, double def) {
        if (m == null) {
            return def;
        }
        Object v = m.get(key);
        if (v instanceof Double) {
            return ((Double) v).doubleValue();
        }
        if (v instanceof Long) {
            return ((Long) v).doubleValue();
        }
        return def;
    }

    static boolean bool(Map<String, Object> m, String key, boolean def) {
        if (m == null) {
            return def;
        }
        Object v = m.get(key);
        return v instanceof Boolean ? ((Boolean) v).booleanValue() : def;
    }

    static double[] doubleArray(Map<String, Object> m, String key, int expectedLen) {
        List<Object> list = m == null ? null : arr(m.get(key));
        if (list == null || list.size() != expectedLen) {
            return null;
        }
        double[] out = new double[expectedLen];
        for (int k = 0; k < expectedLen; k++) {
            Object v = list.get(k);
            if (v instanceof Double) {
                out[k] = ((Double) v).doubleValue();
            } else if (v instanceof Long) {
                out[k] = ((Long) v).doubleValue();
            } else {
                return null;
            }
        }
        return out;
    }

    private Object value(int depth) {
        if (depth > MAX_DEPTH) {
            throw new IllegalArgumentException("JSON nesting too deep");
        }
        ws();
        if (i >= s.length()) {
            throw new IllegalArgumentException("Unexpected end of JSON");
        }
        char c = s.charAt(i);
        if (c == '{') {
            return readObj(depth + 1);
        }
        if (c == '[') {
            return readArr(depth + 1);
        }
        if (c == '"') {
            return readStr();
        }
        if (c == 't' && s.startsWith("true", i)) {
            i += 4;
            return Boolean.TRUE;
        }
        if (c == 'f' && s.startsWith("false", i)) {
            i += 5;
            return Boolean.FALSE;
        }
        if (c == 'n' && s.startsWith("null", i)) {
            i += 4;
            return null;
        }
        if (c == '-' || (c >= '0' && c <= '9')) {
            return readNum();
        }
        throw new IllegalArgumentException("Unexpected char '" + c + "' at " + i);
    }

    private Map<String, Object> readObj(int depth) {
        i++; // '{'
        Map<String, Object> out = new HashMap<>();
        ws();
        if (i < s.length() && s.charAt(i) == '}') {
            i++;
            return out;
        }
        while (true) {
            ws();
            if (i >= s.length() || s.charAt(i) != '"') {
                throw new IllegalArgumentException("Expected string key at " + i);
            }
            String k = readStr();
            ws();
            expect(':');
            out.put(k, value(depth));
            ws();
            if (i < s.length() && s.charAt(i) == ',') {
                i++;
                continue;
            }
            expect('}');
            return out;
        }
    }

    private List<Object> readArr(int depth) {
        i++; // '['
        List<Object> out = new ArrayList<>();
        ws();
        if (i < s.length() && s.charAt(i) == ']') {
            i++;
            return out;
        }
        while (true) {
            out.add(value(depth));
            ws();
            if (i < s.length() && s.charAt(i) == ',') {
                i++;
                continue;
            }
            expect(']');
            return out;
        }
    }

    private String readStr() {
        expect('"');
        StringBuilder sb = new StringBuilder();
        while (i < s.length()) {
            char c = s.charAt(i++);
            if (c == '"') {
                return sb.toString();
            }
            if (c == '\\') {
                if (i >= s.length()) {
                    throw new IllegalArgumentException("Unterminated escape");
                }
                char e = s.charAt(i++);
                if (e == '"' || e == '\\' || e == '/') {
                    sb.append(e);
                } else if (e == 'b') {
                    sb.append('\b');
                } else if (e == 'f') {
                    sb.append('\f');
                } else if (e == 'n') {
                    sb.append('\n');
                } else if (e == 'r') {
                    sb.append('\r');
                } else if (e == 't') {
                    sb.append('\t');
                } else if (e == 'u' && i + 4 <= s.length()) {
                    sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                    i += 4;
                } else {
                    throw new IllegalArgumentException("Bad escape \\" + e);
                }
            } else {
                sb.append(c);
            }
        }
        throw new IllegalArgumentException("Unterminated string");
    }

    private Object readNum() {
        int start = i;
        boolean flt = false;
        if (s.charAt(i) == '-') {
            i++;
        }
        while (i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9') {
            i++;
        }
        if (i < s.length() && s.charAt(i) == '.') {
            flt = true;
            i++;
            while (i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9') {
                i++;
            }
        }
        if (i < s.length() && (s.charAt(i) == 'e' || s.charAt(i) == 'E')) {
            flt = true;
            i++;
            if (i < s.length() && (s.charAt(i) == '+' || s.charAt(i) == '-')) {
                i++;
            }
            while (i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9') {
                i++;
            }
        }
        String raw = s.substring(start, i);
        return flt ? Double.valueOf(Double.parseDouble(raw)) : Long.valueOf(Long.parseLong(raw));
    }

    private void expect(char ch) {
        if (i >= s.length() || s.charAt(i) != ch) {
            throw new IllegalArgumentException("Expected '" + ch + "' at " + i);
        }
        i++;
    }

    private void ws() {
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                i++;
            } else {
                break;
            }
        }
    }
}
