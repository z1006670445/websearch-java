package io.github.z1006670445.websearch;

/**
 * 一条搜索结果。字段是所有供应商的交集，取不到就是 null。
 */
public class SearchResult {

    private String title;
    private String url;
    private String snippet;
    private String siteName;
    private String publishedAt;
    private String provider;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getSnippet() {
        return snippet;
    }

    public void setSnippet(String snippet) {
        this.snippet = snippet;
    }

    public String getSiteName() {
        return siteName;
    }

    public void setSiteName(String siteName) {
        this.siteName = siteName;
    }

    public String getPublishedAt() {
        return publishedAt;
    }

    public void setPublishedAt(String publishedAt) {
        this.publishedAt = publishedAt;
    }

    /** 由哪家 provider 返回的，便于排查和计费归因。 */
    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    @Override
    public String toString() {
        return "SearchResult{" + provider + " | " + title + " | " + url + '}';
    }
}
