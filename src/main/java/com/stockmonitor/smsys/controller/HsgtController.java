package com.stockmonitor.smsys.controller;

import com.stockmonitor.smsys.common.Result;
import com.stockmonitor.smsys.crawler.CrawlerHsgtTrendService;
import com.stockmonitor.smsys.entity.THsgtTrend;
import com.stockmonitor.smsys.service.HsgtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 沪深港通控制层
 *
 * 请求路径: /api/hsgt
 */
@Slf4j
@RestController
@RequestMapping("/api/hsgt")
@RequiredArgsConstructor
public class HsgtController {

    private final HsgtService hsgtService;
    private final CrawlerHsgtTrendService crawlerHsgtTrendService;

    /**
     * 获取港股通当日成交总额和净买额（Dashboard 柱状图用）
     *
     * 如果数据为空，自动触发一次爬取
     */
    @GetMapping("/detail")
    public Result<List<THsgtTrend>> getDetail(
            @RequestParam(defaultValue = "false") boolean force) {
        if (force) { crawlerHsgtTrendService.crawl(); }
        List<THsgtTrend> list = hsgtService.todayDetail();

        if (list.isEmpty()) {
            try {
                log.info("港股通数据为空, 自动触发爬取...");
                crawlerHsgtTrendService.crawl();
                list = hsgtService.todayDetail();
            } catch (Exception e) {
                log.error("自动爬取港股通失败: {}", e.getMessage());
            }
        }

        return Result.ok(list);
    }

    /**
     * 获取港股通历史趋势（折线图用）
     *
     * 按日期聚合：每天汇总北向净流入和南向净流入
     *
     * @param days 查询天数（默认30）
     * @return [{date, northNet, southNet, balance}, ...]
     */
    @GetMapping("/history")
    public Result<List<Map<String, Object>>> history(
            @RequestParam(defaultValue = "30") int days,
            @RequestParam(defaultValue = "false") boolean force) {
        if (force) { crawlerHsgtTrendService.crawl(); }

        List<THsgtTrend> list = hsgtService.history(days);

        if (list.isEmpty()) {
            try {
                log.info("港股通历史数据为空, 自动触发爬取...");
                crawlerHsgtTrendService.crawl();
                list = hsgtService.history(days);
            } catch (Exception e) {
                log.error("自动爬取失败: {}", e.getMessage());
            }
        }

        // 按日期聚合: 每天 → {北向净流入, 南向净流入, 总额}
        Map<LocalDate, BigDecimal[]> dailyMap = new LinkedHashMap<>();
        for (THsgtTrend t : list) {
            dailyMap.computeIfAbsent(t.getTradeDate(), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            BigDecimal[] vals = dailyMap.get(t.getTradeDate());
            if ("N".equals(t.getDirection())) {
                vals[0] = vals[0].add(t.getNetInflow() != null ? t.getNetInflow() : BigDecimal.ZERO); // north
            } else {
                vals[1] = vals[1].add(t.getNetInflow() != null ? t.getNetInflow() : BigDecimal.ZERO); // south
            }
            vals[2] = vals[2].add(t.getBalance() != null ? t.getBalance() : BigDecimal.ZERO); // total balance
        }

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MM-dd");
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<LocalDate, BigDecimal[]> entry : dailyMap.entrySet()) {
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("date", entry.getKey().format(fmt));
            point.put("tradeDate", entry.getKey().toString());
            point.put("northNet", entry.getValue()[0]);  // 北向净流入
            point.put("southNet", entry.getValue()[1]);  // 南向净流入
            point.put("balance", entry.getValue()[2]);   // 成交总额
            result.add(point);
        }

        return Result.ok(result);
    }
}
