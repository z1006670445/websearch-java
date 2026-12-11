package io.github.z1006670445.websearch;

/**
 * 搜索过程中的可恢复错误。
 *
 * <p>{@link #isRetryable()} 表示"换一家 provider 可能就好了"：
 * 网络超时、429 限流、5xx 都属于这类；401/403 说明 key 或权限有问题，重试无意义。
 */
public class SearchException extends Exception {

    private static final long serialVersionUID = 1L;

    private final String provider;
    private final int httpStatus;
    private final boolean retryable;

    public SearchException(String provider, int httpStatus, String message, Throwable cause, boolean retryable) {
        super(message, cause);
        this.provider = provider;
        this.httpStatus = httpStatus;
        this.retryable = retryable;
    }

    public String getProvider() {
        return provider;
    }

    /** HTTP 状态码，未发出请求或网络层失败时为 -1。 */
    public int getHttpStatus() {
        return httpStatus;
    }

    public boolean isRetryable() {
        return retryable;
    }

    /** 是否触发了限流（429）或当日额度耗尽。 */
    public boolean isQuotaExceeded() {
        return httpStatus == 429;
    }

    @Override
    public String toString() {
        return "SearchException{provider=" + provider + ", http=" + httpStatus
                + ", retryable=" + retryable + ", msg=" + getMessage() + '}';
    }
}
