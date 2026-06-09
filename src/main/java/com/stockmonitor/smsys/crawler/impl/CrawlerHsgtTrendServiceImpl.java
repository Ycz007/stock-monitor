package com.stockmonitor.smsys.crawler.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockmonitor.smsys.crawler.CrawlerHsgtTrendService;
import com.stockmonitor.smsys.crawler.CrawlLogHelper;
import com.stockmonitor.smsys.entity.THsgtTrend;
import com.stockmonitor.smsys.mapper.THsgtTrendMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 港股通趋势爬虫 — 使用东方财富JSON API
 *
 * 数据源: https://push2.eastmoney.com/api/qt/kamt.kline/get
 *
 * 返回结构:
 *   hk2sh: 南向-沪 (港股通→上海)
 *   sh2hk: 北向-沪 (上海→港股通)
 *   hk2sz: 南向-深 (港股通→深圳)
 *   sz2hk: 北向-深 (深圳→港股通)
 *
 * 每条: "日期,?,余额/总额,净流入"
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrawlerHsgtTrendServiceImpl implements CrawlerHsgtTrendService {

    private final THsgtTrendMapper hsgtTrendMapper;
    private final CrawlLogHelper crawlLogHelper;

    private static final String JOB_NAME = "CrawlerHsgtTrend";
    /** lmt=30 — 取最近30个交易日的数据 */
    private static final String API_URL =
            "https://push2delay.eastmoney.com/api/qt/kamt.kline/get" +
            "?fields1=f1,f2,f3,f4" +
            "&fields2=f51,f52,f53,f54,f55,f56" +
            "&klt=101&lmt=30";

    private static final BigDecimal WAN_TO_YI = new BigDecimal("10000");

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public int crawl() {
        Long logId = crawlLogHelper.begin(JOB_NAME);
        int count = 0;
        try {
            String body = Jsoup.connect(API_URL)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
                    .header("Referer", "https://data.eastmoney.com/")
                    .timeout(15000)
                    .ignoreContentType(true)
                    .get()
                    .body().text();

            JsonNode root = objectMapper.readTree(body);
            JsonNode data = root.get("data");
            if (data == null) {
                log.warn("[{}] API返回无data字段", JOB_NAME);
                crawlLogHelper.success(logId, 0);
                return 0;
            }

            List<THsgtTrend> allList = new ArrayList<>();

            // 北向-沪 (sh2hk): 外资流入沪市
            allList.addAll(parseAll(data, "sh2hk", "N", "SH"));
            // 北向-深 (sz2hk): 外资流入深市
            allList.addAll(parseAll(data, "sz2hk", "N", "SZ"));
            // 南向-沪 (hk2sh): 内资流入港股(沪)
            allList.addAll(parseAll(data, "hk2sh", "S", "SH"));
            // 南向-深 (hk2sz): 内资流入港股(深)
            allList.addAll(parseAll(data, "hk2sz", "S", "SZ"));

            if (allList.isEmpty()) {
                log.warn("[{}] 未获取到港股通数据", JOB_NAME);
                crawlLogHelper.success(logId, 0);
                return 0;
            }

            // 全量删除旧数据，重新插入（保证数据一致，无重复）
            LambdaQueryWrapper<THsgtTrend> delWrapper = new LambdaQueryWrapper<>();
            delWrapper.gt(THsgtTrend::getId, 0L);
            int deleted = hsgtTrendMapper.delete(delWrapper);
            log.info("[{}] 清理旧数据{}条，写入{}条", JOB_NAME, deleted, allList.size());

            for (THsgtTrend t : allList) {
                hsgtTrendMapper.insert(t);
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
     * 解析 API 返回的全部历史数据
     *
     * API 返回格式: "日期, 当日资金余额(万元), 当日成交总额(万元), 当日净买额(万元)"
     *   f[0]=日期, f[1]=余额(万元), f[2]=成交总额(万元), f[3]=净买额(万元)
     *
     * 注意: API 数据单位为万元，需除以 10000 转为亿元存储
     */
    private List<THsgtTrend> parseAll(JsonNode data, String key,
                                      String direction, String market) {
        List<THsgtTrend> list = new ArrayList<>();
        JsonNode arr = data.get(key);
        if (arr == null || !arr.isArray() || arr.size() == 0) return list;

        for (JsonNode item : arr) {
            String line = item.asText();
            String[] f = line.split(",");
            if (f.length < 4) continue;

            LocalDate tradeDate;
            try {
                tradeDate = LocalDate.parse(f[0].trim());
            } catch (Exception e) {
                continue;
            }

            THsgtTrend t = new THsgtTrend();
            t.setTradeDate(tradeDate);
            t.setDirection(direction);
            t.setMarket(market);

            // f[1] = 资金余额(万元) → 亿元
            try {
                BigDecimal bal = new BigDecimal(f[1].trim());
                t.setBalance(bal.divide(WAN_TO_YI, 4, RoundingMode.HALF_UP));
            } catch (Exception ignored) {}

            // f[3] = 净买额(万元) → 亿元
            try {
                BigDecimal net = new BigDecimal(f[3].trim());
                t.setNetInflow(net.divide(WAN_TO_YI, 4, RoundingMode.HALF_UP));
            } catch (Exception ignored) {}

            list.add(t);
        }
        return list;
    }
}
