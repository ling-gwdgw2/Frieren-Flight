// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic.geo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Clean-room, zero-dependency RFC-8259 JSON parser for pure-Java Bedrock {@code .geo.json}
 * and {@code .animation.json} loading on JDK 25 without Gson or Jackson on the classpath.
 */
public final class MiniJson {

    private final String src;
    private final int len;
    private int pos;

    private MiniJson(String src) {
        this.src = src;
        this.len = src.length();
        this.pos = 0;
    }

    public static Object parse(String json) {
        if (json == null) {
            throw new IllegalArgumentException("JSON input must not be null");
        }
        MiniJson parser = new MiniJson(json);
        parser.skipWhitespace();
        if (parser.pos < parser.len && parser.src.charAt(parser.pos) == '\uFEFF') {
            parser.pos++;
            parser.skipWhitespace();
        }
        Object value = parser.parseValue();
        parser.skipWhitespace();
        if (parser.pos != parser.len) {
            throw parser.error("Unexpected trailing character '" + parser.src.charAt(parser.pos) + "'");
        }
        return value;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> asObject(Object value, String context) {
        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        throw new IllegalArgumentException("Expected JSON object for " + context);
    }

    @SuppressWarnings("unchecked")
    public static List<Object> asArray(Object value, String context) {
        if (value instanceof List<?> list) {
            return (List<Object>) list;
        }
        throw new IllegalArgumentException("Expected JSON array for " + context);
    }

    public static String asString(Object value, String context) {
        if (value instanceof String s) {
            return s;
        }
        throw new IllegalArgumentException("Expected JSON string for " + context);
    }

    public static double asDouble(Object value, String context) {
        if (value instanceof Number n) {
            double d = n.doubleValue();
            if (!Double.isFinite(d)) {
                throw new IllegalArgumentException("Non-finite number for " + context);
            }
            return d;
        }
        throw new IllegalArgumentException("Expected JSON number for " + context);
    }

    public static float asFloat(Object value, String context) {
        return (float) asDouble(value, context);
    }

    public static int asInt(Object value, String context) {
        return (int) Math.round(asDouble(value, context));
    }

    public static float[] asFloat3(Object value, String context) {
        List<Object> arr = asArray(value, context);
        if (arr.size() != 3) {
            throw new IllegalArgumentException("Expected 3-element float array for " + context + " (got " + arr.size() + ")");
        }
        return new float[]{
                asFloat(arr.get(0), context + "[0]"),
                asFloat(arr.get(1), context + "[1]"),
                asFloat(arr.get(2), context + "[2]")
        };
    }

    public static float[] asFloat2(Object value, String context) {
        List<Object> arr = asArray(value, context);
        if (arr.size() != 2) {
            throw new IllegalArgumentException("Expected 2-element float array for " + context + " (got " + arr.size() + ")");
        }
        return new float[]{
                asFloat(arr.get(0), context + "[0]"),
                asFloat(arr.get(1), context + "[1]")
        };
    }

    private Object parseValue() {
        skipWhitespace();
        if (pos >= len) {
            throw error("Unexpected end of JSON input");
        }
        char c = src.charAt(pos);
        return switch (c) {
            case '{' -> parseObject();
            case '[' -> parseArray();
            case '"' -> parseString();
            case 't' -> parseLiteral("true", Boolean.TRUE);
            case 'f' -> parseLiteral("false", Boolean.FALSE);
            case 'n' -> parseLiteral("null", null);
            default -> {
                if (c == '-' || (c >= '0' && c <= '9')) {
                    yield parseNumber();
                }
                throw error("Unexpected character '" + c + "'");
            }
        };
    }

    private Map<String, Object> parseObject() {
        expect('{');
        Map<String, Object> map = new LinkedHashMap<>();
        skipWhitespace();
        if (peek('}')) {
            pos++;
            return map;
        }
        while (true) {
            skipWhitespace();
            if (!peek('"')) {
                throw error("Expected string key in object");
            }
            String key = parseString();
            skipWhitespace();
            expect(':');
            Object val = parseValue();
            map.put(key, val);
            skipWhitespace();
            if (peek(',')) {
                pos++;
                continue;
            }
            if (peek('}')) {
                pos++;
                return map;
            }
            throw error("Expected ',' or '}' in object");
        }
    }

    private List<Object> parseArray() {
        expect('[');
        List<Object> list = new ArrayList<>();
        skipWhitespace();
        if (peek(']')) {
            pos++;
            return list;
        }
        while (true) {
            list.add(parseValue());
            skipWhitespace();
            if (peek(',')) {
                pos++;
                continue;
            }
            if (peek(']')) {
                pos++;
                return list;
            }
            throw error("Expected ',' or ']' in array");
        }
    }

    private String parseString() {
        expect('"');
        StringBuilder sb = new StringBuilder();
        while (pos < len) {
            char c = src.charAt(pos++);
            if (c == '"') {
                return sb.toString();
            }
            if (c == '\\') {
                if (pos >= len) {
                    throw error("Unterminated escape sequence");
                }
                char esc = src.charAt(pos++);
                switch (esc) {
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case '/' -> sb.append('/');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'u' -> {
                        if (pos + 4 > len) {
                            throw error("Truncated unicode escape");
                        }
                        String hex = src.substring(pos, pos + 4);
                        pos += 4;
                        try {
                            sb.append((char) Integer.parseInt(hex, 16));
                        } catch (NumberFormatException ex) {
                            throw error("Invalid unicode escape \\u" + hex);
                        }
                    }
                    default -> throw error("Invalid escape sequence \\" + esc);
                }
            } else {
                sb.append(c);
            }
        }
        throw error("Unterminated string literal");
    }

    private Double parseNumber() {
        int start = pos;
        if (peek('-')) {
            pos++;
        }
        if (pos >= len) {
            throw error("Unexpected end of number");
        }
        if (peek('0')) {
            pos++;
        } else if (src.charAt(pos) >= '1' && src.charAt(pos) <= '9') {
            while (pos < len && src.charAt(pos) >= '0' && src.charAt(pos) <= '9') {
                pos++;
            }
        } else {
            throw error("Invalid number syntax");
        }
        if (peek('.')) {
            pos++;
            if (pos >= len || src.charAt(pos) < '0' || src.charAt(pos) > '9') {
                throw error("Expected digit after decimal point");
            }
            while (pos < len && src.charAt(pos) >= '0' && src.charAt(pos) <= '9') {
                pos++;
            }
        }
        if (peek('e') || peek('E')) {
            pos++;
            if (peek('+') || peek('-')) {
                pos++;
            }
            if (pos >= len || src.charAt(pos) < '0' || src.charAt(pos) > '9') {
                throw error("Expected digit in exponent");
            }
            while (pos < len && src.charAt(pos) >= '0' && src.charAt(pos) <= '9') {
                pos++;
            }
        }
        String token = src.substring(start, pos);
        try {
            return Double.parseDouble(token);
        } catch (NumberFormatException ex) {
            throw error("Invalid number '" + token + "'");
        }
    }

    private Object parseLiteral(String expected, Object result) {
        if (src.startsWith(expected, pos)) {
            pos += expected.length();
            return result;
        }
        throw error("Expected literal '" + expected + "'");
    }

    private void skipWhitespace() {
        while (pos < len) {
            char c = src.charAt(pos);
            if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                pos++;
            } else {
                break;
            }
        }
    }

    private boolean peek(char ch) {
        return pos < len && src.charAt(pos) == ch;
    }

    private void expect(char ch) {
        if (pos >= len || src.charAt(pos) != ch) {
            throw error("Expected '" + ch + "'");
        }
        pos++;
    }

    private IllegalArgumentException error(String message) {
        int line = 1;
        int col = 1;
        int limit = Math.min(pos, len);
        for (int i = 0; i < limit; i++) {
            if (src.charAt(i) == '\n') {
                line++;
                col = 1;
            } else {
                col++;
            }
        }
        return new IllegalArgumentException("JSON parse error at line " + line + ", col " + col + ": " + message);
    }
}
