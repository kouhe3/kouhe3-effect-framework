package io.github.kouhe3.effectframework.fabric.audit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Small dependency-free JSON parser used to read mixin config files before Minecraft classes
 * are loaded. It supports the standard JSON value types.
 */
public final class MiniJson {
    private MiniJson() {
    }

    public static Object parse(String text) {
        if (text == null) {
            throw new IllegalArgumentException("JSON text is null");
        }
        Parser parser = new Parser(text);
        Object value = parser.value();
        parser.skipWhitespace();
        if (!parser.atEnd()) {
            throw new IllegalArgumentException("trailing characters at position " + parser.pos);
        }
        return value;
    }

    private static final class Parser {
        private final String text;
        private int pos;

        private Parser(String text) {
            this.text = text;
        }

        private boolean atEnd() {
            return pos >= text.length();
        }

        private void skipWhitespace() {
            while (!atEnd()) {
                char c = text.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        private char peek() {
            if (atEnd()) {
                throw new IllegalArgumentException("unexpected end of JSON at position " + pos);
            }
            return text.charAt(pos);
        }

        private void expect(char expected) {
            char actual = peek();
            if (actual != expected) {
                throw new IllegalArgumentException(
                        "expected '" + expected + "' at position " + pos + " but found '" + actual + "'");
            }
            pos++;
        }

        private Object value() {
            skipWhitespace();
            char c = peek();
            return switch (c) {
                case '{' -> object();
                case '[' -> array();
                case '"' -> string();
                case 't' -> literal("true", Boolean.TRUE);
                case 'f' -> literal("false", Boolean.FALSE);
                case 'n' -> literal("null", null);
                default -> number();
            };
        }

        private Object literal(String expected, Object value) {
            if (!text.startsWith(expected, pos)) {
                throw new IllegalArgumentException("invalid JSON literal at position " + pos);
            }
            pos += expected.length();
            return value;
        }

        private Map<String, Object> object() {
            expect('{');
            Map<String, Object> result = new LinkedHashMap<>();
            skipWhitespace();
            if (peek() == '}') {
                pos++;
                return result;
            }
            while (true) {
                skipWhitespace();
                String key = string();
                skipWhitespace();
                expect(':');
                Object value = value();
                if (result.put(key, value) != null) {
                    throw new IllegalArgumentException("duplicate JSON key: " + key);
                }
                skipWhitespace();
                char c = peek();
                if (c == ',') {
                    pos++;
                    continue;
                }
                if (c == '}') {
                    pos++;
                    return result;
                }
                throw new IllegalArgumentException(
                        "expected ',' or '}' at position " + pos + " but found '" + c + "'");
            }
        }

        private List<Object> array() {
            expect('[');
            List<Object> result = new ArrayList<>();
            skipWhitespace();
            if (peek() == ']') {
                pos++;
                return result;
            }
            while (true) {
                result.add(value());
                skipWhitespace();
                char c = peek();
                if (c == ',') {
                    pos++;
                    continue;
                }
                if (c == ']') {
                    pos++;
                    return result;
                }
                throw new IllegalArgumentException(
                        "expected ',' or ']' at position " + pos + " but found '" + c + "'");
            }
        }

        private String string() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (true) {
                char c = peek();
                pos++;
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    char esc = peek();
                    pos++;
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
                            if (pos + 4 > text.length()) {
                                throw new IllegalArgumentException("incomplete unicode escape at position " + pos);
                            }
                            String hex = text.substring(pos, pos + 4);
                            pos += 4;
                            try {
                                sb.append((char) Integer.parseInt(hex, 16));
                            } catch (NumberFormatException e) {
                                throw new IllegalArgumentException("invalid unicode escape: " + hex);
                            }
                        }
                        default -> throw new IllegalArgumentException(
                                "invalid escape '\\" + esc + "' at position " + (pos - 1));
                    }
                } else if (c < 0x20) {
                    throw new IllegalArgumentException(
                            "unescaped control character in JSON string at position " + (pos - 1));
                } else {
                    sb.append(c);
                }
            }
        }

        private Object number() {
            int start = pos;
            if (!atEnd() && peek() == '-') {
                pos++;
            }
            boolean fraction = false;
            boolean exponent = false;
            while (!atEnd()) {
                char c = peek();
                if (c >= '0' && c <= '9') {
                    pos++;
                } else if (c == '.' && !fraction && !exponent) {
                    fraction = true;
                    pos++;
                } else if ((c == 'e' || c == 'E') && !exponent) {
                    exponent = true;
                    pos++;
                    if (!atEnd() && (peek() == '+' || peek() == '-')) {
                        pos++;
                    }
                } else {
                    break;
                }
            }
            String token = text.substring(start, pos);
            if (token.isEmpty() || token.equals("-")) {
                throw new IllegalArgumentException("invalid JSON number at position " + start);
            }
            try {
                if (fraction || exponent) {
                    return Double.parseDouble(token);
                }
                return Long.parseLong(token);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("invalid JSON number: " + token, e);
            }
        }
    }
}
