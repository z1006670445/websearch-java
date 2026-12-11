# websearch-java

> 免费网页搜索 API 的统一 Java 客户端 —— 百度 AI 搜索 / 博查 / 任意 JSON 接口，
> 主备自动切换、LRU 缓存、配额守卫。**零第三方依赖，JDK 8 即可编译运行。**

写这个东西的原因很直接：2026 年底这一堆"给 AI 用的搜索 API"，每家的免费额度、
申请门槛、返回结构、限流规则都不一样。想低成本把搜索能力接进自己的应用，就得
同时注册三四家、写四套 HTTP 代码、还得自己做降级。这个库把这一层收掉了。

---

## 免费额度横向对比（2026-12 核对各家官方定价页）

| 供应商 | 免费额度 | 折合搜索次数 | 每月刷新 | 要信用卡 | 国内直连 | 备注 |
|---|---|---|---|---|---|---|
| **AnySearch**（开发者认证后） | 每日 2000 次 | **≈6 万次/月** | 是（每日） | 否 | 待实测 | 需 GitHub 账号认证，额度最大 |
| **AnySearch**（未认证） | 每日 1000 次 | ≈3 万次/月 | 是（每日） | 否 | 待实测 | 注册即得 |
| **百度 AI 搜索** | 月 1500 次，按天放 ~50 | 1500 次/月 | 是 | 否 | ✓ | 需百度云实名；日墙明显 |
| **Exa** | $10/月 + 首月再 $10 | ~2500 次/月（Lite） | 是（每月 1 日） | 否 | ✗ 需代理 | 一次返回正文，省一轮抓取 |
| **Tavily** | 1000 credits/月 | 1000 次（basic） | 是（每月 1 日） | 否 | ✗ 延迟高 | advanced 搜索消耗翻倍 |
| **Firecrawl** | 1000 credits/月 | **仅 ~500 次搜索** | 是 | 否 | ✗ | credit 扣法对搜索不友好 |
| **博查 Bocha** | 1000 次 + 口令再 1000 | 2000 次（**一次性**） | **否** | 否 | ✓ ~150ms | 中文质量高，之后 ¥3.6/千次 |
| **Brave** | $5/月 | ~1000 次 | 是 | **是** | ✗ | 只给 snippet 不给正文 |

> 额度会变。用之前请对照各家官方定价页，别信二手文章——网上流传的
> "DeepSeek 开发者扶持计划：GitHub ≥3 个公开仓库 + 博客月更 2 篇"是编的，
> 官方从来没有过这个计划。

---

## 特性

- **一套接口，多家后端**：`SearchProvider` 抽象，换供应商只改一行配置
- **主备自动切换**：`SearchRouter` 依次尝试，前一家挂了/超额了自动用下一家
- **LRU 缓存**：同一个 query 重复调用不重复消耗额度（调试期能省掉 90% 的调用）
- **配额守卫**：可设每日调用上限，超了直接抛异常而不是默默扣钱
- **宽容解析**：`Extractors` 按字段名启发式提取结果，供应商改响应结构时不至于全挂
- **零依赖**：自带一个 200 行的 JSON 解析器，不需要 Jackson/Gson/OkHttp
- **JDK 8**：`HttpURLConnection` 实现，金蝶苍穹 / 老 Spring 项目直接扔进去

---

## 快速开始

### 方式一：直接编译（不需要 Maven）

```bash
git clone https://github.com/z1006670445/websearch-java.git
cd websearch-java
javac -encoding UTF-8 -d out $(find src -name '*.java')
java -cp out io.github.z1006670445.websearch.demo.Demo "金蝶苍穹 BCM 合并报表"
```

Windows（PowerShell，没有 `find`）：

```powershell
javac -encoding UTF-8 -d out (Get-ChildItem -Recurse -Filter *.java src | ForEach-Object FullName)
java -cp out io.github.z1006670445.websearch.demo.Demo "金蝶苍穹 BCM 合并报表"
```

### 方式二：Maven

```xml
<dependency>
  <groupId>io.github.z1006670445</groupId>
  <artifactId>websearch-java</artifactId>
  <version>1.0.0</version>
</dependency>
```

---

## 用法

```java
import io.github.z1006670445.websearch.*;
import io.github.z1006670445.websearch.providers.*;

// 1. 有几个 key 就配几个 provider（按你希望的优先级排）
List<SearchProvider> providers = new ArrayList<SearchProvider>();
if (System.getenv("BAIDU_KEY") != null) {
    providers.add(new BaiduProvider(System.getenv("BAIDU_KEY")));
}
if (System.getenv("BOCHA_KEY") != null) {
    providers.add(new BochaProvider(System.getenv("BOCHA_KEY")));
}

// 2. 组装路由：缓存 200 条，每天最多 800 次调用
SearchRouter router = new SearchRouter(providers, 200);
router.setDailyLimit(800);

// 3. 查
SearchQuery q = SearchQuery.of("金蝶苍穹 BCM 合并报表")
        .count(5)
        .freshness(SearchQuery.ONE_YEAR)
        .summary(true);

List<SearchResult> results = router.search(q);
for (SearchResult r : results) {
    System.out.println(r.getTitle());
    System.out.println("  " + r.getUrl() + "  [" + r.getProvider() + "]");
    System.out.println("  " + r.getSnippet());
}
```

### 接一个库里没有的供应商

AnySearch / Tavily / Exa 这类只要"POST 一个 JSON、拿回一个 JSON"的，不用写新类：

```java
CustomJsonProvider anysearch = new CustomJsonProvider(
    "anysearch",
    "https://api.anysearch.com/v1/search",          // 换成官方文档里的真实地址
    "Bearer " + System.getenv("ANYSEARCH_KEY"),
    "{\"query\":\"%s\",\"limit\":%d}");             // %s=query, %d=count

providers.add(anysearch);
```

> 地址和 body 结构请照官方文档填。**不要照抄本文件里的示例地址**，那只是占位。

---

## 各供应商 Key 申请

| 供应商 | 入口 | 门槛 |
|---|---|---|
| 博查 | https://open.bochaai.com | 微信扫码。控制台建 Key（**只显示一次**），再到「资源包管理」领免费试用，最后在「总览 → 兑换」输口令 `博查搜索` 再拿 1000 次 |
| 百度 AI 搜索 | https://console.bce.baidu.com → 千帆 | 需实名。安全认证 → API Key → 创建，权限选「全部权限」或「全部产品权限」。**别开"后付费"**，额度用完报 429 才是白嫖 |
| AnySearch | https://www.anysearch.com | 注册 → 绑定邮箱 → GitHub 账号认证（学生走教育邮箱）。认证后每日 2000 次 |
| Exa / Tavily / Firecrawl | 各自官网 | 邮箱注册即得，无卡。Exa/Tavily 需代理 |

---

## 设计说明：为什么用"宽容解析"

各家的成功响应结构差异很大，而且会变。本库分两层：

1. **强类型解析**（`BochaProvider`）：按博查官方示例的 `data.webPages.value[]` 精确取字段
2. **宽容解析**（`Extractors`）：递归遍历 JSON 树，找"同时含 http/https 链接 + 标题"的对象节点，
   按候选键名（`url`/`link`/`href`、`title`/`name`/`headline`、
   `snippet`/`summary`/`description`/`content`）打捞。百度 AI 搜索走这条路。

宽容解析不是偷懒，是因为**没有一份可长期信任的响应契约**。供应商悄悄改字段时，
强类型解析直接抛 NPE，宽容解析还能出结果。代价是可能漏掉一些字段 ——
`SearchResult` 只保留所有供应商共有的那六个字段（title / url / snippet / siteName /
publishedAt / provider）。需要更多字段时，继承 `AbstractHttpProvider` 自己写一个
Provider，用 `Json.get()` 按真实路径精确取即可，路由和缓存照样复用。

**首次接入某家时，建议先 `System.out.println` 一下原始响应**，确认提取结果符合预期再进生产。

---

## 已知限制

- 只做了 `POST + JSON` 这一种形态。GET 型接口（如 Brave `?q=`）用 `CustomJsonProvider` 接不了，
  需要自己实现 `SearchProvider`（就三个方法，不难）
- 百度 `messages.content` 限 72 字符，超长会被本库截断（`BaiduProvider` 里有 `MAX_QUERY_LEN`）
- 没有做异步/并发。低频场景（每天几十次）同步调用足够，高频请自行加线程池
- 缓存是进程内的，不持久化。重启即失效
- 没有单元测试（真正的测试需要真实 API key，不适合放进公开 CI）

---

## 变更记录

- **1.0.0** — 首个版本：`SearchRouter` 路由/降级/缓存/配额，`BaiduProvider`、`BochaProvider`、
  `CustomJsonProvider`，零依赖 JSON 解析器

---

## License

MIT © z1006670445
