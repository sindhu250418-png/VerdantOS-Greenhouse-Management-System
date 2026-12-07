package com.greenhouse.api;

import com.greenhouse.model.BaseEntity;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight, zero-dependency JSON parser and serializer for flat JSON objects
 * and BaseEntity collections.
 */
public final class JsonUtil {
    private JsonUtil() {
    }

    public static String toJsonArray(List<? extends BaseEntity> entities) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < entities.size(); i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append(entities.get(i).toJson());
        }
        sb.append("]");
        return sb.toString();
    }

    public static String escape(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    public static String errorJson(String message) {
        return "{\"error\":\"" + escape(message) + "\"}";
    }

    /**
     * Parses a flat JSON object string (e.g. {"key":"val","num":12}) into a String map.
     */
    public static Map<String, String> parseObject(String json) {
        Map<String, String> map = new LinkedHashMap<>();
        if (json == null) {
            return map;
        }
        String trimmed = json.trim();
        if (trimmed.isEmpty() || !trimmed.startsWith("{") || !trimmed.endsWith("}")) {
            return map;
        }

        int i = 1;
        int n = trimmed.length() - 1;
        while (i < n) {
            i = skipWhitespaceAndCommas(trimmed, i, n);
            if (i >= n) {
                break;
            }
            if (trimmed.charAt(i) != '"') {
                i++;
                continue;
            }
            int keyEnd = findStringEnd(trimmed, i + 1, n);
            String key = unescape(trimmed.substring(i + 1, keyEnd));
            i = keyEnd + 1;
            while (i < n && trimmed.charAt(i) != ':') {
                i++;
            }
            i++; // skip ':'
            i = skipWhitespace(trimmed, i, n);
            if (i >= n) {
                break;
            }
            char c = trimmed.charAt(i);
            if (c == '"') {
                int valEnd = findStringEnd(trimmed, i + 1, n);
                String val = unescape(trimmed.substring(i + 1, valEnd));
                map.put(key, val);
                i = valEnd + 1;
            } else {
                int valStart = i;
                while (i < n && trimmed.charAt(i) != ',' && trimmed.charAt(i) != '}') {
                    i++;
                }
                String raw = trimmed.substring(valStart, i).trim();
                if ("null".equals(raw)) {
                    map.put(key, null);
                } else {
                    map.put(key, raw);
                }
            }
        }
        return map;
    }

    private static int skipWhitespace(String s, int i, int n) {
        while (i < n && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
        return i;
    }

    private static int skipWhitespaceAndCommas(String s, int i, int n) {
        while (i < n && (Character.isWhitespace(s.charAt(i)) || s.charAt(i) == ',')) {
            i++;
        }
        return i;
    }

    private static int findStringEnd(String s, int start, int n) {
        int i = start;
        while (i < n) {
            char c = s.charAt(i);
            if (c == '\\') {
                i += 2;
                continue;
            }
            if (c == '"') {
                return i;
            }
            i++;
        }
        return n;
    }

    private static String unescape(String s) {
        return s.replace("\\\"", "\"")
                .replace("\\\\", "\\")
                .replace("\\n", "\n")
                .replace("\\r", "\r")
                .replace("\\t", "\t");
    }
}
