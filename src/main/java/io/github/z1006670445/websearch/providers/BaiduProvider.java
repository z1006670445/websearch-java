package io.github.z1006670445.websearch.providers;

import io.github.z1006670445.websearch.AbstractHttpProvider;
import io.github.z1006670445.websearch.Extractors;
import io.github.z1006670445.websearch.Json;
import io.github.z1006670445.websearch.SearchException;
import io.github.z1006670445.websearch.SearchQuery;
import io.github.z1006670445.websearch.SearchResult;

import java.util.List;

/**
 * 百度 AI 搜索（千帆平台 {@code /v2/ai_search/web_search}）。
 *
 * <p>申请：百度智能云 → 千帆大模型平台 → 系统管理 → API Key。
 * Key 形如 {@code bce-v3/ALTAK-xxx/xxx}，永久有效。
 * 免费额度每月 1500 次（按天发放约 50 次），超额报 429 —— 只要不开"后付费"就不会扣钱。
 *
 * <p>响应结构未在公开文档中给出稳定契约，故走 {@link Extractors#tolerant} 宽容解析。
 * 首次接入时建议打印原始响应核对提取结果。
 */
public final class BaiduProvider extends AbstractHttpProvider {

    private static final String ENDPOINT = "https://qianfan.baidubce.com/v2/ai_search/web_search";

    /** 百度单轮 query 上限 72 字符，超长官方会截断，这里主动截。 */
    private static final int MAX_QUERY_LEN = 72;

    public BaiduProvider(String apiKey) {
        super(apiKey);
    }

    @Override
    public String name() {
        return "baidu";
    }

    @Override
    public List<SearchResult> search(SearchQuery query) throws SearchException {
        String text = query.query();
        if (text.length() > MAX_QUERY_LEN) {
            text = text.substring(0, MAX_QUERY_LEN);
        }

        StringBuilder body = new StringBuilder(256);
        body.append("{\"messages\":[{\"role\":\"user\",\"content\":\"").append(jsonEscape(text)).append("\"}],");
        body.append("\"search_source\":\"baidu_search_v2\",");
        body.append("\"resource_type_filter\":[{\"type\":\"web\",\"top_k\":").append(query.count()).append("}]");

        String recency = toRecencyFilter(query.freshness());
        if (recency != null) {
            body.append(",\"search_recency_filter\":\"").append(recency).append('"');
        }
        body.append('}');

        String response = postJson(ENDPOINT, "Bearer " + apiKey, body.toString());
        return Extractors.tolerant(Json.parse(response), name(), query.count());
    }

    /** 本库统一的 freshness 取值 → 百度的 search_recency_filter。 */
    private static String toRecencyFilter(String freshness) {
        if (SearchQuery.ONE_DAY.equals(freshness)) {
            return "day";
        }
        if (SearchQuery.ONE_WEEK.equals(freshness)) {
            return "week";
        }
        if (SearchQuery.ONE_MONTH.equals(freshness)) {
            return "month";
        }
        if (SearchQuery.ONE_YEAR.equals(freshness)) {
            return "year";
        }
        return null;
    }
}
