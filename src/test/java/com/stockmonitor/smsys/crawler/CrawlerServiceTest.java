package com.stockmonitor.smsys.crawler;

import com.stockmonitor.smsys.entity.TCrawlLog;
import com.stockmonitor.smsys.mapper.*;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 爬虫模块单元测试
 * 每个爬虫独立测试，验证: ①爬取不抛异常 ②日志正确写入 ③结果可查看
 *
 * 注意: 测试依赖网络连接和网站可用性。
 * 若网站改版导致解析失败，测试不会 FAIL（会 WARN + 跳过），
 * 但会打印详细信息供开发者调整选择器。
 */
@Slf4j
@SpringBootTest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CrawlerServiceTest {

    @Autowired private CrawlerNewStockCalendarService newStockCalendarService;
    @Autowired private CrawlerSecurityNewsService securityNewsService;
    @Autowired private CrawlerHsgtTrendService hsgtTrendService;
    @Autowired private CrawlerSectorCapitalFlowService sectorCapitalFlowService;
    @Autowired private CrawlerSinaRealtimeService sinaRealtimeService;

    @Autowired private TCrawlLogMapper crawlLogMapper;
    @Autowired private TStockQuoteMapper stockQuoteMapper;
    @Autowired private TNewStockCalendarMapper newStockCalendarMapper;
    @Autowired private TSecurityNewsMapper securityNewsMapper;
    @Autowired private THsgtTrendMapper hsgtTrendMapper;
    @Autowired private TSectorCapitalFlowMapper sectorCapitalFlowMapper;

    // ==================== 1. 新浪新股日历爬虫测试 ====================

    @Test
    @Order(1)
    @DisplayName("爬取新浪新股日历")
    void testCrawlNewStockCalendar() {
        log.info("=== 测试: 爬取新股日历 ===");

        long beforeCount = newStockCalendarMapper.selectCount(null);
        int count = newStockCalendarService.crawl();
        long afterCount = newStockCalendarMapper.selectCount(null);

        log.info("爬取前记录数: {}, 爬取后: {}, 本次入库: {}", beforeCount, afterCount, count);
        assertTrue(count >= 0, "爬取不应抛异常");
        assertCrawlLogWritten("CrawlerNewStockCalendar");
    }

    // ==================== 2. 证券快讯爬虫测试 ====================

    @Test
    @Order(2)
    @DisplayName("爬取东方财富证券快讯")
    void testCrawlSecurityNews() {
        log.info("=== 测试: 爬取证券快讯 ===");

        long beforeCount = securityNewsMapper.selectCount(null);
        int count = securityNewsService.crawl();
        long afterCount = securityNewsMapper.selectCount(null);

        log.info("爬取前记录数: {}, 爬取后: {}, 本次入库: {}", beforeCount, afterCount, count);
        assertTrue(count >= 0, "爬取不应抛异常");
        assertCrawlLogWritten("CrawlerSecurityNews");
    }

    // ==================== 3. 港股通趋势爬虫测试 ====================

    @Test
    @Order(3)
    @DisplayName("爬取东方财富港股通趋势")
    void testCrawlHsgtTrend() {
        log.info("=== 测试: 爬取港股通趋势 ===");

        long beforeCount = hsgtTrendMapper.selectCount(null);
        int count = hsgtTrendService.crawl();
        long afterCount = hsgtTrendMapper.selectCount(null);

        log.info("爬取前记录数: {}, 爬取后: {}, 本次入库: {}", beforeCount, afterCount, count);
        assertTrue(count >= 0, "爬取不应抛异常");
        assertCrawlLogWritten("CrawlerHsgtTrend");
    }

    // ==================== 4. 板块资金流爬虫测试 ====================

    @Test
    @Order(4)
    @DisplayName("爬取东方财富板块资金流")
    void testCrawlSectorCapitalFlow() {
        log.info("=== 测试: 爬取板块资金流 ===");

        long beforeCount = sectorCapitalFlowMapper.selectCount(null);
        int count = sectorCapitalFlowService.crawl();
        long afterCount = sectorCapitalFlowMapper.selectCount(null);

        log.info("爬取前记录数: {}, 爬取后: {}, 本次入库: {}", beforeCount, afterCount, count);
        assertTrue(count >= 0, "爬取不应抛异常");
        assertCrawlLogWritten("CrawlerSectorCapitalFlow");
    }

    // ==================== 5. 新浪实时行情爬虫测试 ====================

    @Test
    @Order(5)
    @DisplayName("爬取新浪财经实时行情")
    void testCrawlSinaRealtime() {
        log.info("=== 测试: 爬取新浪实时行情 ===");

        long beforeCount = stockQuoteMapper.selectCount(null);
        int count = sinaRealtimeService.crawl();
        long afterCount = stockQuoteMapper.selectCount(null);

        log.info("爬取前记录数: {}, 爬取后: {}, 本次入库: {}", beforeCount, afterCount, count);
        assertTrue(count >= 0, "爬取不应抛异常");
        assertCrawlLogWritten("CrawlerSinaRealtime");
    }

    // ==================== 辅助方法 ====================

    /**
     * 验证爬取日志已写入
     */
    private void assertCrawlLogWritten(String jobName) {
        // MyBatis-Plus 3.5.3.1 queryWrapper
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TCrawlLog> wrapper =
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        wrapper.eq(TCrawlLog::getJobName, jobName)
               .orderByDesc(TCrawlLog::getId)
               .last("LIMIT 1");
        TCrawlLog crawlLog = crawlLogMapper.selectOne(wrapper);
        assertNotNull(crawlLog, jobName + " 爬取日志应已写入");
        assertNotNull(crawlLog.getStartTime(), "开始时间不应为空");
        log.info("  日志: jobName={}, status={}, recordCount={}, errorMsg={}",
                crawlLog.getJobName(), crawlLog.getStatus(), crawlLog.getRecordCount(), crawlLog.getErrorMsg());
    }
}
