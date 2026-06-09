package com.stockmonitor.smsys.crawler;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.Callable;

/**
 * 爬虫重试工具 — 失败后最多重试3次，指数退避
 */
@Slf4j
public final class CrawlRetryUtil {

    private static final int MAX_RETRIES = 3;
    /** 初始退避时间(毫秒) */
    private static final long BASE_BACKOFF_MS = 2000;

    private CrawlRetryUtil() {}

    /**
     * 带重试的执行
     *
     * @param jobName  任务名（用于日志）
     * @param callable 爬取逻辑
     * @param <T>      返回类型
     * @return 执行结果
     * @throws Exception 全部重试失败后抛出最后一次异常
     */
    public static <T> T executeWithRetry(String jobName, Callable<T> callable) throws Exception {
        Exception lastException = null;
        for (int i = 0; i <= MAX_RETRIES; i++) {
            try {
                if (i > 0) {
                    long backoff = BASE_BACKOFF_MS * (1L << (i - 1)); // 2s, 4s, 8s
                    log.info("[{}] 第{}次重试, 等待{}ms", jobName, i, backoff);
                    Thread.sleep(backoff);
                }
                return callable.call();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw e;
            } catch (Exception e) {
                lastException = e;
                log.warn("[{}] 第{}次尝试失败: {}", jobName, i + 1, e.getMessage());
            }
        }
        log.error("[{}] 已达最大重试次数({})", jobName, MAX_RETRIES);
        throw lastException != null ? lastException : new RuntimeException("Unknown error");
    }
}
