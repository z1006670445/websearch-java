package io.github.z1006670445.websearch;

/**
 * 一次搜索请求的参数。不可变核心 + 链式配置。
 *
 * <pre>
 * SearchQuery q = SearchQuery.of("金蝶苍穹 BCM")
 *         .count(5)
 *         .freshness(SearchQuery.ONE_YEAR)
 *         .summary(true);
 * </pre>
 */
public final class SearchQuery {

    /** freshness 取值，博查与百度都能接受（百度侧本库会转成 search_recency_filter）。 */
    public static final String ONE_DAY = "oneDay";
    public static final String ONE_WEEK = "oneWeek";
    public static final String ONE_MONTH = "oneMonth";
    public static final String ONE_YEAR = "oneYear";
    public static final String NO_LIMIT = "noLimit";

    private final String query;
    private int count = 10;
    private String freshness = NO_LIMIT;
    private boolean summary = true;

    private SearchQuery(String query) {
        this.query = query;
    }

    public static SearchQuery of(String query) {
        if (query == null || query.trim().isEmpty()) {
            throw new IllegalArgumentException("query is blank");
        }
        return new SearchQuery(query.trim());
    }

    public SearchQuery count(int count) {
        this.count = count < 1 ? 1 : (count > 50 ? 50 : count);
        return this;
    }

    public SearchQuery freshness(String freshness) {
        if (freshness != null && !freshness.isEmpty()) {
            this.freshness = freshness;
        }
        return this;
    }

    public SearchQuery summary(boolean summary) {
        this.summary = summary;
        return this;
    }

    public String query() {
        return query;
    }

    public int count() {
        return count;
    }

    public String freshness() {
        return freshness;
    }

    public boolean summary() {
        return summary;
    }

    /** 缓存键：同一家 provider 下参数完全一致才算命中。 */
    public String cacheKey(String providerName) {
        return providerName + '|' + query + '|' + count + '|' + freshness + '|' + summary;
    }

    @Override
    public String toString() {
        return query + " (count=" + count + ", freshness=" + freshness + ", summary=" + summary + ')';
    }
}
