package io.github.z1006670445.websearch.demo;

import io.github.z1006670445.websearch.SearchException;
import io.github.z1006670445.websearch.SearchProvider;
import io.github.z1006670445.websearch.SearchQuery;
import io.github.z1006670445.websearch.SearchResult;
import io.github.z1006670445.websearch.SearchRouter;
import io.github.z1006670445.websearch.providers.BaiduProvider;
import io.github.z1006670445.websearch.providers.BochaProvider;

import java.util.ArrayList;
import java.util.List;

/**
 * 最小可运行示例。按环境变量里有哪些 key 自动装配 provider。
 *
 * <pre>
 * javac -encoding UTF-8 -d out $(find src -name '*.java')
 * BAIDU_KEY=... java -cp out io.github.z1006670445.websearch.demo.Demo "金蝶苍穹 BCM 合并报表"
 * </pre>
 */
public final class Demo {

    private Demo() {
    }

    public static void main(String[] args) {
        String baiduKey = env("BAIDU_KEY");
        String bochaKey = env("BOCHA_KEY");
        String question = args.length > 0 && args[0].trim().length() > 0 ? args[0] : "金蝶苍穹 BCM 合并报表";

        List<SearchProvider> providers = new ArrayList<SearchProvider>();
        if (baiduKey != null) {
            providers.add(new BaiduProvider(baiduKey));
        }
        if (bochaKey != null) {
            providers.add(new BochaProvider(bochaKey));
        }

        if (providers.isEmpty()) {
            System.out.println("[!] 没有配置任何 key，先设置其中之一再运行：");
            System.out.println("    BAIDU_KEY=bce-v3/ALTAK-...   百度 AI 搜索，月 1500 次，需实名");
            System.out.println("    BOCHA_KEY=sk-...             博查，2000 次一次性，微信扫码即可");
            return;
        }

        SearchRouter router = new SearchRouter(providers, 200).setDailyLimit(800);
        SearchQuery query = SearchQuery.of(question).count(5).freshness(SearchQuery.ONE_YEAR);

        System.out.println("query     = " + query);
        System.out.println("providers = " + providers.size() + " [first=" + providers.get(0).name() + ']');
        System.out.println();

        long started = System.currentTimeMillis();
        try {
            List<SearchResult> results = router.search(query);
            long elapsed = System.currentTimeMillis() - started;

            System.out.println("命中 " + results.size() + " 条，耗时 " + elapsed + "ms，今日已用 " + router.todayUsed() + " 次");
            for (int i = 0; i < results.size(); i++) {
                SearchResult r = results.get(i);
                System.out.println();
                System.out.println((i + 1) + ". " + nvl(r.getTitle()));
                System.out.println("   " + nvl(r.getUrl()));
                System.out.println("   provider=" + nvl(r.getProvider())
                        + "  site=" + nvl(r.getSiteName())
                        + "  date=" + nvl(r.getPublishedAt()));
                String snippet = r.getSnippet();
                if (snippet != null && !snippet.isEmpty()) {
                    System.out.println("   " + (snippet.length() > 180 ? snippet.substring(0, 180) + "..." : snippet));
                }
            }

            // 第二次同样的 query：应当直接命中缓存，耗时接近 0
            long cachedStart = System.currentTimeMillis();
            router.search(query);
            long cachedElapsed = System.currentTimeMillis() - cachedStart;
            System.out.println();
            System.out.println("重复调用耗时 " + cachedElapsed + "ms（应为 0~1，命中缓存），缓存条目 " + router.cacheSize());
        } catch (SearchException e) {
            System.out.println("[x] 搜索失败: " + e.getMessage());
            Throwable[] suppressed = e.getSuppressed();
            for (int i = 0; i < suppressed.length; i++) {
                System.out.println("    - " + suppressed[i].getMessage());
            }
        }
    }

    private static String env(String name) {
        String value = System.getenv(name);
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private static String nvl(String text) {
        return text == null || text.isEmpty() ? "-" : text;
    }
}
