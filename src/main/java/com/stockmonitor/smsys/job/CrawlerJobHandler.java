package com.stockmonitor.smsys.job;

import com.stockmonitor.smsys.crawler.*;
import com.stockmonitor.smsys.service.StockQuoteService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 爬虫定时任务处理器 - XXL-Job 调度（含重试机制）
 *
 * 调度策略配置建议（在 XXL-Job 管理台设置）:
 *   - 路由策略: 第一个
 *   - 阻塞处理策略: 丢弃后续调度
 *   - 任务超时时间: 120秒
 *   - 失败重试次数: 0（重试由代码层 CrawlRetryUtil 控制）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CrawlerJobHandler {

    private final CrawlerNewStockCalendarService newStockCalendarService;
    private final CrawlerSecurityNewsService securityNewsService;
    private final CrawlerHsgtTrendService hsgtTrendService;
    private final CrawlerSectorCapitalFlowService sectorCapitalFlowService;
    private final CrawlerStockQuoteService stockQuoteService;
    private final GenericTableCrawler genericTableCrawler;
    private final StockQuoteService stockQuoteQueryService;

    private final CrawlGuard crawlGuard;
    private final DistLockService distLockService;

    /**
     * 安全执行：幂等守卫 + 分布式锁 + 重试
     */
    private void safeExecute(String jobName, String crawlName, java.util.concurrent.Callable<Integer> callable) {
        if (!crawlGuard.tryAcquire(crawlName)) {
            XxlJobHelper.handleFail("已有运行中实例，跳过");
            return;
        }
        if (!distLockService.tryLock(jobName)) {
            XxlJobHelper.handleFail("分布式锁未获取到，跳过");
            return;
        }
        try {
            int count = CrawlRetryUtil.executeWithRetry(jobName, callable);
            XxlJobHelper.handleSuccess("入库 " + count + " 条");
        } catch (Exception e) {
            log.error("{} 多次重试后仍失败", jobName, e);
            XxlJobHelper.handleFail(e.getMessage());
        } finally {
            distLockService.unlock(jobName);
        }
    }

    // ==================== 1. 新股日历爬取 ====================

    @XxlJob("crawlNewStockJob")
    public void crawlNewStockJob() {
        log.info(">>> XXL-Job 触发: crawlNewStockJob");
        safeExecute("crawlNewStockJob", "CrawlerNewStockCalendar",
                () -> newStockCalendarService.crawl());
    }

    // ==================== 2. 证券快讯爬取 ====================

    @XxlJob("crawlNewsJob")
    public void crawlNewsJob() {
        log.debug(">>> XXL-Job 触发: crawlNewsJob");
        safeExecute("crawlNewsJob", "CrawlerSecurityNews",
                () -> securityNewsService.crawl());
    }

    // ==================== 3. 港股通动向爬取 ====================

    @XxlJob("crawlHsgtJob")
    public void crawlHsgtJob() {
        log.info(">>> XXL-Job 触发: crawlHsgtJob");
        safeExecute("crawlHsgtJob", "CrawlerHsgtTrend",
                () -> hsgtTrendService.crawl());
    }

    // ==================== 4. 板块资金流爬取 ====================

    @XxlJob("crawlSectorFlowJob")
    public void crawlSectorFlowJob() {
        log.info(">>> XXL-Job 触发: crawlSectorFlowJob");
        safeExecute("crawlSectorFlowJob", "CrawlerSectorCapitalFlow",
                () -> sectorCapitalFlowService.crawl());
    }

    // ==================== 5. 个股行情爬取 ====================

    /**
     * 每分钟执行 - 爬取个股实时行情（分时数据 + 每日快照）
     */
    @XxlJob("crawlStockQuoteJob")
    public void crawlStockQuoteJob() {
        log.info(">>> XXL-Job 触发: crawlStockQuoteJob");
        safeExecute("crawlStockQuoteJob", "CrawlerStockQuote",
                () -> stockQuoteService.crawl());
    }

    // ==================== 6. 通用爬虫引擎 ====================

    /**
     * 每10分钟执行 - 执行所有 t_system_config 中配置的通用爬虫规则
     */
    @XxlJob("crawlGenericJob")
    public void crawlGenericJob() {
        log.info(">>> XXL-Job 触发: crawlGenericJob");
        safeExecute("crawlGenericJob", "GenericTableCrawler",
                () -> genericTableCrawler.crawlAll());
    }

    // ==================== 7. 数据维护 ====================

    /**
     * 清理7天前的分时数据（每天凌晨2:00 / 或手动触发）
     */
    @XxlJob("cleanCrawlDataJob")
    public void cleanCrawlDataJob() {
        log.info(">>> XXL-Job 触发: cleanCrawlDataJob");
        try {
            int deleted = stockQuoteQueryService.cleanOldCrawlData(7);
            XxlJobHelper.handleSuccess("删除 " + deleted + " 条");
        } catch (Exception e) {
            log.error("清理分时数据失败", e);
            XxlJobHelper.handleFail(e.getMessage());
        }
    }
}
