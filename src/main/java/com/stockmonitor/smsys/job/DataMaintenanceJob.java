package com.stockmonitor.smsys.job;

import com.stockmonitor.smsys.service.StockQuoteService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 数据维护定时任务 — 清理历史分时数据
 * Spring @Scheduled 兜底执行（脱离 XXL-Job 管理台也能跑）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataMaintenanceJob {

    private final StockQuoteService stockQuoteService;

    /** 分时数据保留天数 */
    private static final int CRAWL_DATA_RETAIN_DAYS = 7;
    /** 个股日K数据保留天数 */
    private static final int STOCK_QUOTE_RETAIN_DAYS = 30;

    /**
     * 每天凌晨 2:00 清理 7 天前的分时数据
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void cleanOldCrawlData() {
        log.info(">>> 定时任务: 清理{}天前的分时数据", CRAWL_DATA_RETAIN_DAYS);
        try {
            int deleted = stockQuoteService.cleanOldCrawlData(CRAWL_DATA_RETAIN_DAYS);
            log.info("<<< 清理完成, 删除{}条", deleted);
        } catch (Exception e) {
            log.error("清理分时数据失败", e);
        }
    }

    /**
     * 每天凌晨 3:00 清理 30 天前的个股日K快照数据
     */
    @Scheduled(cron = "0 0 3 * * ?")
    public void cleanOldStockQuote() {
        log.info(">>> 定时任务: 清理{}天前的个股日K数据", STOCK_QUOTE_RETAIN_DAYS);
        try {
            int deleted = stockQuoteService.cleanOldStockQuote(STOCK_QUOTE_RETAIN_DAYS);
            log.info("<<< 清理完成, 删除{}条", deleted);
        } catch (Exception e) {
            log.error("清理个股日K数据失败", e);
        }
    }
}
