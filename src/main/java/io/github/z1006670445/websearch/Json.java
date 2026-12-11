package io.github.z1006670445.websearch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 极简 JSON 解析器（零第三方依赖，JDK 8 可用）。
 *
 * <p>只做解析，不做序列化 —— 本库只需要把各家搜索 API 的响应读出来。
 * 支持对象、数组、字符串（含 \\uXXXX 转义）、数字、true/false/null。
 *
 * <p>设计取舍：不做流式、不做校验、不做严格模式。遇到畸形 JSON 抛
 * {@link IllegalArgumentException}，调用方在 Provider 层捕获并降级。
 */
public final class Json {

    private static final int T_OBJECT = 1;
    private static final int T_ARRAY = 2;
    private static final int T_STRING = 3;
    private static final int T_NUMBER = 4;
    private static final int T_BOOL = 5;
    private static final int T_NULL = 6;

    private final int type;
    private final String str;
    private final double num;
    private final boolean bool;
    private final List<Json> arr;
    private final Map<String, Json> obj;

    private Json(int type, String str, double num, boolean bool, List<Json> arr, Map<String, Json> obj) {
        this.type = type;
        this.str = str;
        this.num = num;
        this.bool = bool;
        this.arr = arr;
        this.obj = obj;
    }

    public static Json parse(String text) {
        if (text == null) {
            throw new IllegalArgumentException("json text is null");
        }
        Parser p = new Parser(text);
        p.skipWs();
        Json v = p.value();
        p.skipWs();
        return v;
    }

    public boolean isObject() {
        return type == T_OBJECT;
    }

    public boolean isArray() {
        return type == T_ARRAY;
    }

    public boolean isString() {
        return type == T_STRING;
    }

    public boolean isNumber() {
        return type == T_NUMBER;
    }

    public boolean isNull() {
        return type == T_NULL;
    }

    /** 按键取子节点；非对象或键不存在返回 null。 */
    public Json get(String key) {
        if (type != T_OBJECT || obj == null) {
            return null;
        }
        return obj.get(key);
    }

    /** 按下标取子节点；非数组或越界返回 null。 */
    public Json at(int index) {
        if (type != T_ARRAY || arr == null || index < 0 || index >= arr.size()) {
            return null;
        }
        return arr.get(index);
    }

    public int size() {
        if (type == T_ARRAY && arr != null) {
            return arr.size();
        }
        if (type == T_OBJECT && obj != null) {
            return obj.size();
        }
        return 0;
    }

    /** 数组元素或对象取值集合，用于递归遍历。 */
    public Iterable<Json> items() {
        if (type == T_ARRAY && arr != null) {
            return Collections.unmodifiableList(arr);
        }
        if (type == T_OBJECT && obj != null) {
            return Collections.unmodifiableCollection(obj.values());
        }
        return Collections.<Json>emptyList();
    }

    /** 尽力转成字符串：字符串原样返回，数字/布尔转字面量，其他返回 defaultText。 */
    public String asText(String defaultText) {
        if (type == T_STRING) {
            return str;
        }
        if (type == T_NUMBER) {
            if (!Double.isInfinite(num) && !Double.isNaN(num) && num == Math.floor(num)) {
                return String.valueOf((long) num);
            }
            return String.valueOf(num);
        }
        if (type == T_BOOL) {
            return String.valueOf(bool);
        }
        return defaultText;
    }

    public double asDouble(double defaultNumber) {
        if (type == T_NUMBER) {
            return num;
        }
        return defaultNumber;
    }

    private static final class Parser {

        private final String s;
        private final int n;
        private int i;

        Parser(String s) {
            this.s = s;
            this.n = s.length();
            this.i = 0;
        }

        void skipWs() {
            while (i < n) {
                char c = s.charAt(i);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                    i++;
                } else {
                    break;
                }
            }
        }

        Json value() {
            if (i >= n) {
                throw error("unexpected end of input");
            }
            char c = s.charAt(i);
            switch (c) {
                case '{':
                    return object();
                case '[':
                    return array();
                case '"':
                    return string();
                case 't':
                    expect("true");
                    return new Json(T_BOOL, null, 0, true, null, null);
                case 'f':
                    expect("false");
                    return new Json(T_BOOL, null, 0, false, null, null);
                case 'n':
                    expect("null");
                    return new Json(T_NULL, null, 0, false, null, null);
                default:
                    if (c == '-' || (c >= '0' && c <= '9')) {
                        return number();
                    }
                    throw error("unexpected character '" + c + "'");
            }
        }

        private Json object() {
            i++;
            Map<String, Json> map = new LinkedHashMap<String, Json>();
            skipWs();
            if (i < n && s.charAt(i) == '}') {
                i++;
                return new Json(T_OBJECT, null, 0, false, null, map);
            }
            while (true) {
                skipWs();
                if (i >= n || s.charAt(i) != '"') {
                    throw error("expected a key string");
                }
                String key = string().str;
                skipWs();
                if (i >= n || s.charAt(i) != ':') {
                    throw error("expected ':'");
                }
                i++;
                skipWs();
                map.put(key, value());
                skipWs();
                if (i >= n) {
                    throw error("unclosed object");
                }
                char c = s.charAt(i);
                if (c == ',') {
                    i++;
                    continue;
                }
                if (c == '}') {
                    i++;
                    break;
                }
                throw error("expected ',' or '}'");
            }
            return new Json(T_OBJECT, null, 0, false, null, map);
        }

        private Json array() {
            i++;
            List<Json> list = new ArrayList<Json>();
            skipWs();
            if (i < n && s.charAt(i) == ']') {
                i++;
                return new Json(T_ARRAY, null, 0, false, list, null);
            }
            while (true) {
                skipWs();
                list.add(value());
                skipWs();
                if (i >= n) {
                    throw error("unclosed array");
                }
                char c = s.charAt(i);
                if (c == ',') {
                    i++;
                    continue;
                }
                if (c == ']') {
                    i++;
                    break;
                }
                throw error("expected ',' or ']'");
            }
            return new Json(T_ARRAY, null, 0, false, list, null);
        }

        private Json string() {
            i++;
            StringBuilder sb = new StringBuilder();
            while (true) {
                if (i >= n) {
                    throw error("unclosed string");
                }
                char c = s.charAt(i++);
                if (c == '"') {
                    break;
                }
                if (c != '\\') {
                    sb.append(c);
                    continue;
                }
                if (i >= n) {
                    throw error("bad escape sequence");
                }
                char e = s.charAt(i++);
                switch (e) {
                    case '"':
                        sb.append('"');
                        break;
                    case '\\':
                        sb.append('\\');
                        break;
                    case '/':
                        sb.append('/');
                        break;
                    case 'b':
                        sb.append('\b');
                        break;
                    case 'f':
                        sb.append('\f');
                        break;
                    case 'n':
                        sb.append('\n');
                        break;
                    case 'r':
                        sb.append('\r');
                        break;
                    case 't':
                        sb.append('\t');
                        break;
                    case 'u':
                        if (i + 4 > n) {
                            throw error("bad unicode escape");
                        }
                        sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                        i += 4;
                        break;
                    default:
                        throw error("bad escape \\" + e);
                }
            }
            return new Json(T_STRING, sb.toString(), 0, false, null, null);
        }

        private Json number() {
            int start = i;
            if (s.charAt(i) == '-') {
                i++;
            }
            while (i < n) {
                char c = s.charAt(i);
                if ((c >= '0' && c <= '9') || c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-') {
                    i++;
                } else {
                    break;
                }
            }
            return new Json(T_NUMBER, null, Double.parseDouble(s.substring(start, i)), false, null, null);
        }

        private void expect(String word) {
            if (i + word.length() > n || !s.regionMatches(i, word, 0, word.length())) {
                throw error("expected '" + word + "'");
            }
            i += word.length();
        }

        private RuntimeException error(String message) {
            return new IllegalArgumentException("JSON parse error at offset " + i + ": " + message);
        }
    }
}
