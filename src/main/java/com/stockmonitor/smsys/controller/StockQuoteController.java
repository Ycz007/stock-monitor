package com.stockmonitor.smsys.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stockmonitor.smsys.common.PageResult;
import com.stockmonitor.smsys.common.Result;
import com.stockmonitor.smsys.crawler.CrawlerStockQuoteService;
import com.stockmonitor.smsys.entity.TCrawlData;
import com.stockmonitor.smsys.entity.TStockQuote;
import com.stockmonitor.smsys.service.StockQuoteService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 股票行情控制层 — 查看最新行情
 *
 * 请求路径: /api/stock/quote
 */
@Slf4j
@RestController
@RequestMapping("/api/stock/quote")
@RequiredArgsConstructor
public class StockQuoteController {

    private final StockQuoteService stockQuoteService;
    private final CrawlerStockQuoteService crawlerStockQuoteService;

    /**
     * 查看最新行情（实时爬取）
     *
     * 点击"查看最新"按钮 → 触发爬虫获取实时数据 → 返回最新行情列表
     *
     * @param market 可选：按市场筛选（ASIA/EUROPE/AMERICA/OCEANIA）
     * @param page   页码
     * @param size   每页条数
     */
    @GetMapping("/latest")
    public Result<PageResult<TStockQuote>> latest(
            @RequestParam(required = false) String market,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {

        // 触发实时爬取
        try {
            int count = crawlerStockQuoteService.crawl();
            log.info("实时爬取完成, 入库{}条", count);
        } catch (Exception e) {
            log.error("实时爬取失败: {}", e.getMessage());
            // 爬取失败不影响查询，返回已有数据
        }

        // 查询最新行情
        Page<TStockQuote> result;
        if (market != null && !market.isEmpty()) {
            // 按市场筛选不分页，全量返回
            List<TStockQuote> list = stockQuoteService.listByMarket(market.toUpperCase());
            result = new Page<>(page, size);
            result.setRecords(list);
            result.setTotal(list.size());
        } else {
            result = stockQuoteService.pageLatest(page, size);
        }

        return Result.ok(PageResult.of(result));
    }

    /**
     * 查询最新行情（数据为空时自动触发一次爬取）
     */
    @GetMapping("/list")
    public Result<List<TStockQuote>> list(
            @RequestParam(required = false) String market,
            @RequestParam(defaultValue = "false") boolean force) {

        if (force) { crawlerStockQuoteService.crawl(); }

        List<TStockQuote> list;
        if (market != null && !market.isEmpty()) {
            list = stockQuoteService.listByMarket(market.toUpperCase());
        } else {
            list = stockQuoteService.listLatest();
        }

        if (list.isEmpty()) {
            try {
                log.info("行情列表为空, 自动触发爬取...");
                crawlerStockQuoteService.crawl();
                if (market != null && !market.isEmpty()) {
                    list = stockQuoteService.listByMarket(market.toUpperCase());
                } else {
                    list = stockQuoteService.listLatest();
                }
            } catch (Exception e) {
                log.error("自动爬取行情失败: {}", e.getMessage());
            }
        }

        return Result.ok(list);
    }

    /**
     * 手动触发一次爬取
     */
    @PostMapping("/crawl")
    public Result<Map<String, Object>> crawl() {
        long start = System.currentTimeMillis();
        int count = crawlerStockQuoteService.crawl();
        long cost = System.currentTimeMillis() - start;

        Map<String, Object> data = new HashMap<>();
        data.put("count", count);
        data.put("costMs", cost);
        return Result.ok(data);
    }

    /**
     * 查询单个股票/指数最新行情
     *
     * @param code 股票代码，如 s_sh000001 / sh600519 / gb_aapl
     */
    @GetMapping("/{code}")
    public Result<TStockQuote> getByCode(@PathVariable String code) {
        TStockQuote quote = stockQuoteService.getByCode(code);
        if (quote == null) {
            // 自动触发爬取
            try {
                log.info("未找到行情数据, 自动触发爬取: code={}", code);
                crawlerStockQuoteService.crawl();
                quote = stockQuoteService.getByCode(code);
            } catch (Exception e) {
                log.error("自动爬取失败: {}", e.getMessage());
            }
            if (quote == null) {
                return Result.fail("未找到该股票/指数行情: " + code);
            }
        }
        return Result.ok(quote);
    }

    /**
     * 查询K线数据
     *
     * days=1:  当日分时数据（从 t_crawl_data，精确到分钟）
     * days≤7:  短期日K（从 t_crawl_data 聚合，OHLC 由分钟数据计算，更准确）
     * days>7:  长期日K（从 t_stock_quote 每日快照）
     *
     * @param code 股票代码
     * @param days 查询天数（默认30）
     * @return K线数据列表，按时间升序
     */
    @GetMapping("/{code}/kline")
    public Result<List<Map<String, Object>>> kline(
            @PathVariable String code,
            @RequestParam(defaultValue = "30") int days) {

        if (days <= 1) {
            // 当日分时 → t_crawl_data（精确到分钟）
            return Result.ok(buildIntradayKline(code));
        } else if (days <= 7) {
            // 7天内日K → t_crawl_data 聚合（OHLC 更准确）
            return Result.ok(buildDailyKlineFromCrawl(code, days));
        } else {
            // 30天日K → t_stock_quote
            return Result.ok(buildDailyKline(code, days));
        }
    }

    /**
     * 当日分时K线 — 从 t_crawl_data 读取原始时间点
     */
    private List<Map<String, Object>> buildIntradayKline(String code) {
        List<TCrawlData> rawList = stockQuoteService.getKline(code, 1);

        if (rawList.isEmpty()) {
            try {
                log.info("当日分时数据为空, 自动触发爬取: code={}", code);
                crawlerStockQuoteService.crawl();
                rawList = stockQuoteService.getKline(code, 1);
            } catch (Exception e) {
                log.error("自动爬取失败: {}", e.getMessage());
            }
        }

        List<Map<String, Object>> result = new ArrayList<>();
        DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("HH:mm");

        for (TCrawlData d : rawList) {
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("date", d.getTradeTime() != null ? d.getTradeTime().format(timeFmt) : "");
            point.put("tradeDate", d.getTradeDate() != null ? d.getTradeDate().toString() : "");
            point.put("open", d.getCurrentPrice());
            point.put("close", d.getCurrentPrice());
            point.put("high", d.getCurrentPrice());
            point.put("low", d.getCurrentPrice());
            point.put("volume", d.getVolume() != null ? d.getVolume() : BigDecimal.ZERO);
            point.put("pct", d.getChangePercent() != null ? d.getChangePercent() : BigDecimal.ZERO);
            result.add(point);
        }
        return result;
    }

    /**
     * 日K线 — 从 t_stock_quote 读取每日快照（适合30天）
     */
    private List<Map<String, Object>> buildDailyKline(String code, int days) {
        List<TStockQuote> list = stockQuoteService.getDailyKline(code, days);

        if (list.isEmpty()) {
            try {
                log.info("日K线数据为空, 自动触发爬取: code={}, days={}", code, days);
                crawlerStockQuoteService.crawl();
                list = stockQuoteService.getDailyKline(code, days);
            } catch (Exception e) {
                log.error("自动爬取失败: {}", e.getMessage());
            }
        }

        List<Map<String, Object>> result = new ArrayList<>();
        DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("MM-dd");

        for (TStockQuote q : list) {
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("date", q.getTradeDate() != null ? q.getTradeDate().format(dateFmt) : "");
            point.put("tradeDate", q.getTradeDate() != null ? q.getTradeDate().toString() : "");
            point.put("open", q.getOpenPrice() != null ? q.getOpenPrice() : q.getLatestPrice());
            point.put("close", q.getLatestPrice());
            point.put("high", q.getHighPrice() != null ? q.getHighPrice() : q.getLatestPrice());
            point.put("low", q.getLowPrice() != null ? q.getLowPrice() : q.getLatestPrice());
            point.put("volume", q.getVolume() != null ? q.getVolume() : BigDecimal.ZERO);
            point.put("pct", q.getChangePercent() != null ? q.getChangePercent() : BigDecimal.ZERO);
            result.add(point);
        }
        return result;
    }

    /**
     * 7天内日K — 从 t_crawl_data 分钟数据聚合（OHLC 准确）
     */
    private List<Map<String, Object>> buildDailyKlineFromCrawl(String code, int days) {
        List<Map<String, Object>> aggregated = stockQuoteService.getDailyKlineFromCrawl(code, days);

        if (aggregated.isEmpty()) {
            try {
                log.info("聚合日K为空, 自动触发爬取: code={}, days={}", code, days);
                crawlerStockQuoteService.crawl();
                aggregated = stockQuoteService.getDailyKlineFromCrawl(code, days);
            } catch (Exception e) {
                log.error("自动爬取失败: {}", e.getMessage());
            }
        }

        // 统一前端输出格式
        DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("MM-dd");
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> agg : aggregated) {
            Map<String, Object> point = new LinkedHashMap<>();
            String tradeDate = (String) agg.get("tradeDate");
            point.put("date", tradeDate != null ? LocalDate.parse(tradeDate).format(dateFmt) : "");
            point.put("tradeDate", tradeDate != null ? tradeDate : "");
            point.put("open", agg.get("open"));
            point.put("close", agg.get("close"));
            point.put("high", agg.get("high"));
            point.put("low", agg.get("low"));
            point.put("volume", agg.getOrDefault("volume", BigDecimal.ZERO));
            point.put("pct", agg.getOrDefault("changePercent", BigDecimal.ZERO));
            result.add(point);
        }
        return result;
    }
}
