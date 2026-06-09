package com.stockmonitor.smsys.controller;

import com.stockmonitor.smsys.common.Result;
import com.stockmonitor.smsys.crawler.CrawlerSectorCapitalFlowService;
import com.stockmonitor.smsys.entity.TSectorCapitalFlow;
import com.stockmonitor.smsys.service.SectorFlowService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 板块资金流控制层
 *
 * 请求路径: /api/sector
 */
@Slf4j
@RestController
@RequestMapping("/api/sector")
@RequiredArgsConstructor
public class SectorFlowController {

    private final SectorFlowService sectorFlowService;
    private final CrawlerSectorCapitalFlowService crawlerSectorCapitalFlowService;

    /**
     * 获取板块资金流 Top5 涨幅 + Top5 跌幅
     *
     * 如果数据为空，自动触发一次爬取
     */
    @GetMapping("/flow")
    public Result<Map<String, List<TSectorCapitalFlow>>> getFlow(
            @RequestParam(defaultValue = "false") boolean force) {
        if (force) { crawlerSectorCapitalFlowService.crawl(); }
        Map<String, List<TSectorCapitalFlow>> data = sectorFlowService.todayTop();

        List<TSectorCapitalFlow> topUp = data.get("topUp");
        List<TSectorCapitalFlow> topDown = data.get("topDown");
        if ((topUp == null || topUp.isEmpty()) && (topDown == null || topDown.isEmpty())) {
            try {
                log.info("板块资金流数据为空, 自动触发爬取...");
                crawlerSectorCapitalFlowService.crawl();
                data = sectorFlowService.todayTop();
            } catch (Exception e) {
                log.error("自动爬取板块资金流失败: {}", e.getMessage());
            }
        }

        return Result.ok(data);
    }

    /**
     * 获取全部板块资金流明细（用于完整数据表）
     */
    @GetMapping("/all")
    public Result<List<TSectorCapitalFlow>> getAll(
            @RequestParam(defaultValue = "false") boolean force) {
        if (force) { crawlerSectorCapitalFlowService.crawl(); }
        List<TSectorCapitalFlow> list = sectorFlowService.listAll();
        if (list.isEmpty()) {
            try {
                log.info("板块资金流数据为空, 自动触发爬取...");
                crawlerSectorCapitalFlowService.crawl();
                list = sectorFlowService.listAll();
            } catch (Exception e) {
                log.error("自动爬取板块资金流失败: {}", e.getMessage());
            }
        }
        return Result.ok(list);
    }
}
