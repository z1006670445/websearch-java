package io.github.z1006670445.websearch;

import java.util.List;

/**
 * 一个搜索供应商。实现类只需关心"怎么发请求、怎么把响应变成 SearchResult"，
 * 降级、缓存、配额都由 {@link SearchRouter} 统一处理。
 */
public interface SearchProvider {

    /** 供应商短名，用于日志和缓存键。 */
    String name();

    /**
     * 执行一次搜索。
     *
     * @throws SearchException 网络错误、HTTP 非 2xx、响应无法解析
     */
    List<SearchResult> search(SearchQuery query) throws SearchException;
}
