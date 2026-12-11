package io.github.z1006670445.websearch;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 搜索路由：按优先级依次尝试多个 provider，带 LRU 缓存、连续失败冷却、本地每日配额。
 *
 * <pre>
 * SearchRouter router = new SearchRouter(providers, 200).setDailyLimit(800);
 * List&lt;SearchResult&gt; results = router.search(SearchQuery.of("xxx").count(5));
 * </pre>
 *
 * <p>行为约定：
 * <ul>
 *   <li>缓存命中直接返回，不消耗任何额度</li>
 *   <li>某家抛 {@link SearchException} 就换下一家，不中断</li>
 *   <li>同一家连续失败 {@code maxConsecutiveFails} 次后进入冷却，冷却期内跳过它</li>
 *   <li>本地每日配额（可用调用次数）用尽后抛 429 语义的异常，而不是让上游扣钱</li>
 *   <li>全部失败时抛出汇总异常，每一家的失败原因挂在 suppressed 上</li>
 * </ul>
 *
 * <p>线程安全：{@link #search} 整体加锁，因为内部有非并发容器且低频场景无需并行。
 * 高频场景请在外面套线程池并各自持有独立的 Router 实例。
 */
public final class SearchRouter {

    private final List<SearchProvider> providers;
    private final LruCache<String, List<SearchResult>> cache;
    private final Map<String, Integer> consecutiveFails = new HashMap<String, Integer>();
    private final Map<String, Long> cooldownUntil = new HashMap<String, Long>();

    private final int maxConsecutiveFails;
    private final long cooldownMs;

    private int dailyLimit = -1;
    private final AtomicInteger todayCount = new AtomicInteger(0);
    private String today = LocalDate.now().toString();

    public SearchRouter(List<SearchProvider> providers, int cacheCapacity) {
        this(providers, cacheCapacity, 3, 5L * 60L * 1000L);
    }

    public SearchRouter(List<SearchProvider> providers, int cacheCapacity,
                        int maxConsecutiveFails, long cooldownMs) {
        if (providers == null || providers.isEmpty()) {
            throw new IllegalArgumentException("providers must not be empty");
        }
        this.providers = new ArrayList<SearchProvider>(providers);
        this.cache = new LruCache<String, List<SearchResult>>(cacheCapacity);
        this.maxConsecutiveFails = maxConsecutiveFails < 1 ? 1 : maxConsecutiveFails;
        this.cooldownMs = cooldownMs < 0 ? 0 : cooldownMs;
    }

    /** 本地每日调用上限，<=0 表示不限制。 */
    public SearchRouter setDailyLimit(int limit) {
        this.dailyLimit = limit;
        return this;
    }

    public int todayUsed() {
        rollDay();
        return todayCount.get();
    }

    public int cacheSize() {
        return cache.size();
    }

    public void clearCache() {
        cache.clear();
    }

    public synchronized List<SearchResult> search(SearchQuery query) throws SearchException {
        if (query == null) {
            throw new IllegalArgumentException("query == null");
        }

        // 1) 先扫一遍缓存：任何一家有缓存就直接返回，完全不碰配额
        for (int i = 0; i < providers.size(); i++) {
            List<SearchResult> cached = cache.get(query.cacheKey(providers.get(i).name()));
            if (cached != null) {
                return cached;
            }
        }

        // 2) 本地配额只检查一次，且放在循环外。
        //    否则第一家失败后，降级名额会被自己的计数器用光，后面的 provider 直接被挡住。
        rollDay();
        if (dailyLimit > 0 && todayCount.get() >= dailyLimit) {
            throw new SearchException("router", 429,
                    "local daily limit " + dailyLimit + " reached on " + today + ", refusing to call upstream", null, false);
        }

        // 3) 依次尝试，失败的换下一家
        List<SearchException> errors = new ArrayList<SearchException>();

        for (int i = 0; i < providers.size(); i++) {
            SearchProvider provider = providers.get(i);
            String name = provider.name();
            String cacheKey = query.cacheKey(name);

            if (isCoolingDown(name)) {
                errors.add(new SearchException(name, -1, "skipped: in cooldown after repeated failures", null, true));
                continue;
            }

            try {
                List<SearchResult> results = provider.search(query);
                if (results != null && !results.isEmpty()) {
                    // 只有拿到结果才计入配额：失败的尝试不该挤占降级名额
                    todayCount.incrementAndGet();
                    cache.put(cacheKey, results);
                    consecutiveFails.remove(name);
                    cooldownUntil.remove(name);
                    return results;
                }
                errors.add(new SearchException(name, -1, "empty result set", null, false));
                markFailed(name);
            } catch (SearchException e) {
                errors.add(e);
                markFailed(name);
            }
        }

        SearchException head = new SearchException("router", -1,
                "all " + providers.size() + " provider(s) failed", null, false);
        for (int i = 0; i < errors.size(); i++) {
            head.addSuppressed(errors.get(i));
        }
        throw head;
    }

    private void markFailed(String name) {
        Integer current = consecutiveFails.get(name);
        int next = current == null ? 1 : current.intValue() + 1;
        consecutiveFails.put(name, Integer.valueOf(next));
        if (next >= maxConsecutiveFails) {
            cooldownUntil.put(name, Long.valueOf(System.currentTimeMillis() + cooldownMs));
        }
    }

    private boolean isCoolingDown(String name) {
        Long until = cooldownUntil.get(name);
        if (until == null) {
            return false;
        }
        if (System.currentTimeMillis() >= until.longValue()) {
            cooldownUntil.remove(name);
            consecutiveFails.remove(name);
            return false;
        }
        return true;
    }

    private void rollDay() {
        String now = LocalDate.now().toString();
        if (!now.equals(today)) {
            today = now;
            todayCount.set(0);
        }
    }
}
