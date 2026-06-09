package com.stockmonitor.smsys.crawler.impl;

import com.stockmonitor.smsys.crawler.CrawlerSinaRealtimeService;
import com.stockmonitor.smsys.crawler.CrawlLogHelper;
import com.stockmonitor.smsys.entity.TStockQuote;
import com.stockmonitor.smsys.mapper.TStockQuoteMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 新浪财经实时行情爬虫 — 补充/备用数据源
 *
 * 数据源: http://hq.sinajs.cn/list=...
 *
 * 特点: Sina API 返回实时数据，比东方财富API更即时
 * 写入: t_stock_quote (全球行情页)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrawlerSinaRealtimeServiceImpl implements CrawlerSinaRealtimeService {

    private final TStockQuoteMapper stockQuoteMapper;
    private final CrawlLogHelper crawlLogHelper;

    private static final String JOB_NAME = "CrawlerSinaRealtime";
    private static final String SINA_URL = "http://hq.sinajs.cn/list=";

    /**
     * 新浪中国指数代码（s_前缀 = 指数）
     */
    private static final String INDEX_CODES =
            "s_sh000001,s_sz399001,s_sz399005,s_sz399006," +
            "s_sh000300,s_sh000016,s_sh000905,s_sh000688,s_sh000852";

    @Override
    public int crawl() {
        Long logId = crawlLogHelper.begin(JOB_NAME);
        int count = 0;
        try {
            Document doc = Jsoup.connect(SINA_URL + INDEX_CODES)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .header("Referer", "https://finance.sina.com.cn")
                    .timeout(15000)
                    .ignoreContentType(true)
                    .get();

            String body = doc.body().text();
            String[] lines = body.split(";");
            LocalDate today = LocalDate.now();

            for (String line : lines) {
                line = line.trim();
                if (line.isEmpty()) continue;

                try {
                    // 写入 t_stock_quote
                    TStockQuote quote = parseToStockQuote(line, today);
                    if (quote != null) {
                        upsertStockQuote(quote);
                        count++;
                    }
                } catch (Exception e) {
                    log.debug("[{}] 解析行失败: {}", JOB_NAME, e.getMessage());
                }
            }

            crawlLogHelper.success(logId, count);
            log.info("[{}] 爬取完成, 入库{}条(quote)", JOB_NAME, count);
        } catch (Exception e) {
            log.error("[{}] 爬取失败", JOB_NAME, e);
            crawlLogHelper.fail(logId, e.getMessage());
        }
        return count;
    }

    /**
     * 解析 → TStockQuote（供全球行情视图）
     */
    private TStockQuote parseToStockQuote(String line, LocalDate tradeDate) {
        int codeStart = line.indexOf("hq_str_");
        if (codeStart < 0) return null;
        codeStart += "hq_str_".length();
        int codeEnd = line.indexOf("=", codeStart);
        if (codeEnd < 0) return null;
        String code = line.substring(codeStart, codeEnd).trim();

        String data = extractData(line, codeEnd);
        if (data == null) return null;
        String[] f = data.split(",");
        if (f.length < 4) return null;

        try {
            TStockQuote q = new TStockQuote();
            q.setStockCode(code);
            q.setStockName(f[0].trim());
            q.setTradeDate(tradeDate);
            q.setLatestPrice(new BigDecimal(f[1]));
            if (f.length > 3 && !f[3].isEmpty()) q.setChangePercent(new BigDecimal(f[3]));
            if (f.length > 2 && !f[2].isEmpty()) q.setChangeAmount(new BigDecimal(f[2]));
            if (f.length > 4 && !f[4].isEmpty()) q.setVolume(new BigDecimal(f[4]));
            if (f.length > 5 && !f[5].isEmpty()) {
                q.setAmount(new BigDecimal(f[5]).multiply(new BigDecimal("10000")));
            }
            q.setMarket("ASIA");
            q.setSource("sina");
            return q;
        } catch (Exception e) {
            return null;
        }
    }

    private void upsertStockQuote(TStockQuote q) {
        try {
            LambdaQueryWrapper<TStockQuote> w = new LambdaQueryWrapper<>();
            w.eq(TStockQuote::getStockCode, q.getStockCode())
             .eq(TStockQuote::getTradeDate, q.getTradeDate());
            TStockQuote exist = stockQuoteMapper.selectOne(w);
            if (exist != null) {
                q.setId(exist.getId());
                stockQuoteMapper.updateById(q);
            } else {
                stockQuoteMapper.insert(q);
            }
        } catch (Exception e) {
            log.debug("[{}] upsert失败: {}", JOB_NAME, e.getMessage());
        }
    }

    private String extractData(String line, int codeEnd) {
        int s = line.indexOf("\"", codeEnd);
        int e = line.indexOf("\"", s + 1);
        if (s < 0 || e < 0) return null;
        return line.substring(s + 1, e);
    }
}
