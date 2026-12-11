package io.github.z1006670445.websearch;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;

/**
 * Provider 基类：统一处理 HTTP 细节、超时、鉴权头、错误映射。
 *
 * <p>用 {@link HttpURLConnection} 而不是 HttpClient/OkHttp，是为了 JDK 8 兼容 ——
 * 很多企业项目（含金蝶苍穹系）还跑在 1.8 上，加新依赖的审批成本比写这几十行高得多。
 */
public abstract class AbstractHttpProvider implements SearchProvider {

    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final String USER_AGENT = "websearch-java/1.0 (+https://github.com/z1006670445/websearch-java)";

    protected final String apiKey;
    protected int timeoutMs = 15000;

    protected AbstractHttpProvider(String apiKey) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    public void setTimeoutMs(int timeoutMs) {
        if (timeoutMs > 0) {
            this.timeoutMs = timeoutMs;
        }
    }

    /**
     * POST 一个 JSON 并拿回响应体。
     *
     * @param bearer Authorization 头，传 null 或空串则不发送该头
     * @throws SearchException HTTP 非 2xx 或 I/O 失败
     */
    protected String postJson(String endpoint, String bearer, String body) throws SearchException {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(endpoint).openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(timeoutMs);
            conn.setReadTimeout(timeoutMs);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", USER_AGENT);
            if (bearer != null && !bearer.isEmpty()) {
                conn.setRequestProperty("Authorization", bearer);
            }

            byte[] payload = body.getBytes(UTF8);
            conn.setFixedLengthStreamingMode(payload.length);
            OutputStream os = conn.getOutputStream();
            try {
                os.write(payload);
            } finally {
                os.close();
            }

            int status = conn.getResponseCode();
            boolean ok = status >= 200 && status < 300;
            InputStream in = ok ? conn.getInputStream() : conn.getErrorStream();
            String text = readAll(in);

            if (!ok) {
                boolean retryable = status == 429 || status >= 500 || status == 408;
                throw new SearchException(name(), status, "HTTP " + status + ": " + abbreviate(text, 300), null, retryable);
            }
            return text;
        } catch (SearchException e) {
            throw e;
        } catch (IOException e) {
            throw new SearchException(name(), -1, "I/O error: " + e.getMessage(), e, true);
        } catch (RuntimeException e) {
            throw new SearchException(name(), -1, "request failed: " + e.getMessage(), e, true);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static String readAll(InputStream in) throws IOException {
        if (in == null) {
            return "";
        }
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int read;
            while ((read = in.read(buf)) != -1) {
                bos.write(buf, 0, read);
            }
            return new String(bos.toByteArray(), UTF8);
        } finally {
            in.close();
        }
    }

    protected static String abbreviate(String text, int max) {
        if (text == null) {
            return "";
        }
        if (text.length() <= max) {
            return text;
        }
        return text.substring(0, max) + "...";
    }

    /** 把字符串转义成可安全嵌入 JSON 双引号内的形式。 */
    protected static String jsonEscape(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(text.length() + 16);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }
}
