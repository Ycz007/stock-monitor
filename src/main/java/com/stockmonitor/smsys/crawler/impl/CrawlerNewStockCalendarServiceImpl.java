package com.stockmonitor.smsys.crawler.impl;

import com.stockmonitor.smsys.crawler.CrawlerNewStockCalendarService;
import com.stockmonitor.smsys.crawler.CrawlLogHelper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.stockmonitor.smsys.entity.TNewStockCalendar;
import com.stockmonitor.smsys.mapper.TNewStockCalendarMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 新股日历爬虫 — 解析新浪财经新股发行页面（服务端渲染HTML）
 *
 * 数据源: https://vip.stock.finance.sina.com.cn/corp/go.php/vRPD_NewStockIssue/page/1.phtml
 *
 * 表头: 证券代码 | 申购代码 | 证券简称 | 上网发行日期 | 上市日期 | 发行数量 | 上网发行数量 | 发行价格 | 市盈率 | ...
 *       col[0]   col[1]    col[2]    col[3]        col[4]   col[5]    col[6]       col[7]   col[8]
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrawlerNewStockCalendarServiceImpl implements CrawlerNewStockCalendarService {

    private final TNewStockCalendarMapper newStockCalendarMapper;
    private final CrawlLogHelper crawlLogHelper;

    private static final String JOB_NAME = "CrawlerNewStockCalendar";
    private static final String TARGET_URL =
            "https://vip.stock.finance.sina.com.cn/corp/go.php/vRPD_NewStockIssue/page/1.phtml";
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final Pattern CODE_PATTERN = Pattern.compile("\\d{6}");

    @Override
    public int crawl() {
        Long logId = crawlLogHelper.begin(JOB_NAME);
        int count = 0;
        try {
            Document doc = Jsoup.connect(TARGET_URL)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .timeout(30000)
                    .get();

            Element targetTable = doc.selectFirst("table#NewStockTable");
            if (targetTable == null) {
                log.warn("[{}] 未找到 id=NewStockTable 的表格", JOB_NAME);
                crawlLogHelper.success(logId, 0);
                return 0;
            }

            Elements rows = targetTable.select("tr");
            List<TNewStockCalendar> stockList = new ArrayList<>();

            for (int i = 1; i < rows.size(); i++) {
                try {
                    TNewStockCalendar stock = parseRow(rows.get(i));
                    if (stock != null) {
                        stockList.add(stock);
                    }
                } catch (Exception e) {
                    log.debug("[{}] 解析新股行失败: {}", JOB_NAME, e.getMessage());
                }
            }

            // 按上市日期排序
            stockList.sort(Comparator.comparing(TNewStockCalendar::getListingDate,
                    Comparator.nullsLast(Comparator.reverseOrder())));

            // 全量删除旧数据，重新插入（保证数据一致，无重复）
            LambdaQueryWrapper<TNewStockCalendar> delWrapper = new LambdaQueryWrapper<>();
            delWrapper.gt(TNewStockCalendar::getId, 0L);
            int deleted = newStockCalendarMapper.delete(delWrapper);
            log.info("[{}] 清理旧数据{}条，写入{}条", JOB_NAME, deleted, stockList.size());

            for (TNewStockCalendar stock : stockList) {
                newStockCalendarMapper.insert(stock);
                count++;
            }

            crawlLogHelper.success(logId, count);
            log.info("[{}] 爬取完成, 入库{}条", JOB_NAME, count);
        } catch (Exception e) {
            log.error("[{}] 爬取失败", JOB_NAME, e);
            crawlLogHelper.fail(logId, e.getMessage());
        }
        return count;
    }

    /**
     * 解析一行，按列索引取值
     *
     * col[0]=证券代码  col[1]=申购代码  col[2]=证券简称<a>
     * col[3]=上网发行日期(ipoDate)  col[4]=上市日期(listingDate)
     * col[7]=发行价格(issuePrice)    col[8]=市盈率(issuePe)
     */
    private TNewStockCalendar parseRow(Element row) {
        Elements cells = row.select("td");
        if (cells.size() < 3) return null;

        // --- col[0] 证券代码 ---
        String stockCode = extractText(cells, 0);
        if (stockCode == null || stockCode.isEmpty()) return null;
        // 只保留6位数字
        Matcher m = CODE_PATTERN.matcher(stockCode);
        if (!m.find()) return null;
        stockCode = m.group();

        // --- col[2] 证券简称 ---
        String stockName = extractLinkText(cells, 2);
        if (stockName == null || stockName.isEmpty()) return null;

        TNewStockCalendar stock = new TNewStockCalendar();
        stock.setStockCode(stockCode);
        stock.setStockName(stockName.trim());

        // 市场判断
        if (stockCode.startsWith("6") || stockCode.startsWith("68")) {
            stock.setMarket("SH");
        } else if (stockCode.startsWith("0") || stockCode.startsWith("3")) {
            stock.setMarket("SZ");
        } else if (stockCode.startsWith("9")) {
            stock.setMarket("BJ");
        }

        // --- col[3] 上网发行日期 → ipoDate ---
        stock.setIpoDate(parseDate(cells, 3));

        // --- col[4] 上市日期 → listingDate ---
        stock.setListingDate(parseDate(cells, 4));

        // --- col[7] 发行价格 ---
        stock.setIssuePrice(parseDecimal(cells, 7));

        // --- col[8] 市盈率 ---
        stock.setIssuePe(parseDecimal(cells, 8));

        // 状态判断
        if (stock.getListingDate() != null && !stock.getListingDate().isAfter(LocalDate.now())) {
            stock.setStatus(2);
        } else {
            stock.setStatus(1);
        }

        return stock;
    }

    private String extractText(Elements cells, int index) {
        if (index >= cells.size()) return null;
        return cells.get(index).text().trim();
    }

    private String extractLinkText(Elements cells, int index) {
        if (index >= cells.size()) return null;
        Element a = cells.get(index).selectFirst("a");
        if (a != null) return a.text().trim();
        return cells.get(index).text().trim();
    }

    private LocalDate parseDate(Elements cells, int index) {
        String text = extractText(cells, index);
        if (text == null || text.isEmpty() || " ".equals(text)) return null;
        try {
            return LocalDate.parse(text, DATE_FMT);
        } catch (Exception e) {
            return null;
        }
    }

    private BigDecimal parseDecimal(Elements cells, int index) {
        String text = extractText(cells, index);
        if (text == null || text.isEmpty()) return null;
        try {
            BigDecimal val = new BigDecimal(text);
            if (val.compareTo(BigDecimal.ZERO) <= 0) return null;
            return val;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
