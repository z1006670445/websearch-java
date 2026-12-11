package io.github.z1006670445.websearch.providers;

import io.github.z1006670445.websearch.AbstractHttpProvider;
import io.github.z1006670445.websearch.Extractors;
import io.github.z1006670445.websearch.Json;
import io.github.z1006670445.websearch.SearchException;
import io.github.z1006670445.websearch.SearchQuery;
import io.github.z1006670445.websearch.SearchResult;

import java.util.ArrayList;
import java.util.List;

/**
 * 博查 Web Search API。
 *
 * <p>申请：https://open.bochaai.com （微信扫码，控制台建 Key，记得去「资源包管理」
 * 领免费试用，再在「总览 → 兑换」输口令）。
 *
 * <p>响应结构按官方示例强类型解析：{@code data.webPages.value[]}，
 * 每条含 {@code name / url / snippet / summary / siteName / datePublished}。
 * 若结构变化导致解析为空，自动退回 {@link Extractors#tolerant} 兜底。
 */
public final class BochaProvider extends AbstractHttpProvider {

    private static final String ENDPOINT = "https://api.bochaai.com/v1/web-search";

    public BochaProvider(String apiKey) {
        super(apiKey);
    }

    @Override
    public String name() {
        return "bocha";
    }

    @Override
    public List<SearchResult> search(SearchQuery query) throws SearchException {
        String body = "{"
                + "\"query\":\"" + jsonEscape(query.query()) + "\","
                + "\"count\":" + query.count() + ","
                + "\"summary\":" + query.summary() + ","
                + "\"freshness\":\"" + jsonEscape(query.freshness()) + "\""
                + "}";

        String response = postJson(ENDPOINT, "Bearer " + apiKey, body);
        Json root = Json.parse(response);

        List<SearchResult> out = new ArrayList<SearchResult>();
        Json data = root.get("data");
        Json webPages = data == null ? null : data.get("webPages");
        Json values = webPages == null ? null : webPages.get("value");

        if (values != null && values.isArray()) {
            for (Json item : values.items()) {
                if (out.size() >= query.count()) {
                    break;
                }
                String url = text(item, "url");
                if (url == null) {
                    continue;
                }
                SearchResult r = new SearchResult();
                r.setProvider(name());
                r.setUrl(url);
                r.setTitle(text(item, "name"));
                r.setSiteName(text(item, "siteName"));
                r.setPublishedAt(text(item, "datePublished"));

                String summary = text(item, "summary");
                r.setSnippet(summary != null ? summary : text(item, "snippet"));
                out.add(r);
            }
        }

        if (out.isEmpty()) {
            out = Extractors.tolerant(root, name(), query.count());
        }
        return out;
    }

    private static String text(Json node, String key) {
        Json v = node.get(key);
        return v == null ? null : v.asText(null);
    }
}
