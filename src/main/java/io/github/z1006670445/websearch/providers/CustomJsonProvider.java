package io.github.z1006670445.websearch.providers;

import io.github.z1006670445.websearch.AbstractHttpProvider;
import io.github.z1006670445.websearch.Extractors;
import io.github.z1006670445.websearch.Json;
import io.github.z1006670445.websearch.SearchException;
import io.github.z1006670445.websearch.SearchQuery;
import io.github.z1006670445.websearch.SearchResult;

import java.util.List;

/**
 * 通用 JSON 搜索接口适配器：接任何"POST 一个 JSON、拿回一个 JSON"的供应商，
 * 不用为每家写一个类。
 *
 * <p>模板约定：{@code bodyTemplate} 里用 {@code %s} 占 query（已做 JSON 转义）、
 * {@code %d} 占条数。如果模板本身需要字面量百分号，写 {@code %%}。
 *
 * <pre>
 * new CustomJsonProvider(
 *     "anysearch",
 *     "https://api.anysearch.com/v1/search",       // 换成官方文档里的真实地址
 *     "Bearer " + key,
 *     "{\"query\":\"%s\",\"limit\":%d}");
 * </pre>
 *
 * <p>响应解析走 {@link Extractors#tolerant}，兼容大多数"结果数组"结构。
 */
public final class CustomJsonProvider extends AbstractHttpProvider {

    private final String providerName;
    private final String endpoint;
    private final String bearer;
    private final String bodyTemplate;

    public CustomJsonProvider(String providerName, String endpoint, String bearer, String bodyTemplate) {
        super(bearer);
        if (providerName == null || providerName.trim().isEmpty()) {
            throw new IllegalArgumentException("providerName is blank");
        }
        if (endpoint == null || endpoint.trim().isEmpty()) {
            throw new IllegalArgumentException("endpoint is blank");
        }
        if (bodyTemplate == null || bodyTemplate.trim().isEmpty()) {
            throw new IllegalArgumentException("bodyTemplate is blank");
        }
        this.providerName = providerName.trim();
        this.endpoint = endpoint.trim();
        this.bearer = bearer == null ? "" : bearer.trim();
        this.bodyTemplate = bodyTemplate;
    }

    @Override
    public String name() {
        return providerName;
    }

    @Override
    public List<SearchResult> search(SearchQuery query) throws SearchException {
        String body = String.format(bodyTemplate,
                jsonEscape(query.query()),
                Integer.valueOf(query.count()));
        String response = postJson(endpoint, bearer, body);
        return Extractors.tolerant(Json.parse(response), providerName, query.count());
    }
}
