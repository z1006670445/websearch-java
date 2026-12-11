package io.github.z1006670445.websearch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 宽容提取器：不依赖固定响应结构，从任意 JSON 里"打捞"搜索结果。
 *
 * <p>为什么需要它：各家搜索 API 的成功响应结构差异极大且会变。写死路径
 * （如 {@code data.webPages.value[]}）只要供应商改一个字段名就全军覆没。
 * 这里改成按候选键名启发式提取：递归遍历整棵 JSON 树，凡是"同时含 http 链接
 * 和某种标题"的对象就当作一条结果。
 *
 * <p>代价：可能漏掉某些字段，也可能把非结果对象误判成结果（概率低，因为
 * 要求 URL 以 http/https 开头）。生产上建议首次接入时打印原始响应核对一遍。
 */
public final class Extractors {

    private static final List<String> URL_KEYS = Arrays.asList(
            "url", "link", "href", "displayUrl", "uri", "sourceUrl");

    private static final List<String> TITLE_KEYS = Arrays.asList(
            "title", "name", "headline", "displayName");

    private static final List<String> BODY_KEYS = Arrays.asList(
            "snippet", "summary", "description", "content", "abstract", "body", "excerpt", "text");

    private static final List<String> SITE_KEYS = Arrays.asList(
            "siteName", "site", "source", "publisher", "domain", "host");

    private static final List<String> DATE_KEYS = Arrays.asList(
            "datePublished", "publishedAt", "publishTime", "published", "date");

    private Extractors() {
    }

    /**
     * @param root     已解析的响应 JSON
     * @param provider provider 名，写进每条结果
     * @param max      最多返回多少条
     */
    public static List<SearchResult> tolerant(Json root, String provider, int max) {
        List<SearchResult> out = new ArrayList<SearchResult>();
        walk(root, provider, max, out);
        return out;
    }

    private static void walk(Json node, String provider, int max, List<SearchResult> out) {
        if (node == null || out.size() >= max) {
            return;
        }
        if (node.isObject()) {
            String url = firstText(node, URL_KEYS);
            if (url != null && (url.startsWith("http://") || url.startsWith("https://"))) {
                SearchResult r = new SearchResult();
                r.setProvider(provider);
                r.setUrl(url);
                r.setTitle(firstText(node, TITLE_KEYS));
                r.setSnippet(longestText(node, BODY_KEYS));
                r.setSiteName(firstText(node, SITE_KEYS));
                r.setPublishedAt(firstText(node, DATE_KEYS));
                out.add(r);
                return;
            }
            for (Json child : node.items()) {
                if (out.size() >= max) {
                    return;
                }
                walk(child, provider, max, out);
            }
            return;
        }
        if (node.isArray()) {
            for (Json child : node.items()) {
                if (out.size() >= max) {
                    return;
                }
                walk(child, provider, max, out);
            }
        }
    }

    private static String firstText(Json obj, List<String> keys) {
        for (String key : keys) {
            Json v = obj.get(key);
            if (v == null) {
                continue;
            }
            String text = v.asText(null);
            if (text != null && !text.isEmpty()) {
                return text;
            }
        }
        return null;
    }

    private static String longestText(Json obj, List<String> keys) {
        String best = null;
        for (String key : keys) {
            Json v = obj.get(key);
            if (v == null) {
                continue;
            }
            String text = v.asText(null);
            if (text == null || text.isEmpty()) {
                continue;
            }
            if (best == null || text.length() > best.length()) {
                best = text;
            }
        }
        return best;
    }
}
