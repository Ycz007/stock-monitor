package com.stockmonitor.smsys.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stockmonitor.smsys.common.PageResult;
import com.stockmonitor.smsys.common.Result;
import com.stockmonitor.smsys.crawler.CrawlerNewStockCalendarService;
import com.stockmonitor.smsys.entity.TNewStockCalendar;
import com.stockmonitor.smsys.service.NewStockService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 新股日历控制层
 *
 * 请求路径: /api/calendar
 */
@Slf4j
@RestController
@RequestMapping("/api/calendar")
@RequiredArgsConstructor
public class NewStockController {

    private final NewStockService newStockService;
    private final CrawlerNewStockCalendarService crawlerNewStockCalendarService;

    /**
     * 获取新股日历列表（分页，按上市日期倒序）
     *
     * 如果数据为空，自动触发一次爬取
     */
    @GetMapping("/newstock")
    public Result<PageResult<TNewStockCalendar>> listNewStock(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "false") boolean force) {
        if (force) { crawlerNewStockCalendarService.crawl(); }

        Page<TNewStockCalendar> result = newStockService.page(page, size);

        if (result.getTotal() == 0) {
            try {
                log.info("新股日历数据为空, 自动触发爬取...");
                crawlerNewStockCalendarService.crawl();
                result = newStockService.page(page, size);
            } catch (Exception e) {
                log.error("自动爬取新股日历失败: {}", e.getMessage());
            }
        }

        return Result.ok(PageResult.of(result));
    }
}
