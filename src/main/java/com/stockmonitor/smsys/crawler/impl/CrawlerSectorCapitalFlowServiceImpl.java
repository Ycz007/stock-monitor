package com.stockmonitor.smsys.crawler.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockmonitor.smsys.crawler.CrawlerSectorCapitalFlowService;
import com.stockmonitor.smsys.crawler.CrawlLogHelper;
import com.stockmonitor.smsys.entity.TSectorCapitalFlow;
import com.stockmonitor.smsys.mapper.TSectorCapitalFlowMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 板块资金流向爬虫 — 使用东方财富JSON API
 *
 * 数据源: https://push2delay.eastmoney.com/api/qt/clist/get
 *
 * 板块类型 fs=m:90+t:2 (行业板块), fs=m:90+t:3 (概念板块)
 *
 * 字段映射:
 *   f12 = 板块代码
 *   f14 = 板块名称
 *   f3  = 涨跌幅(%)
 *   f62 = 主力净流入(元) → 转为亿元
 *   f66 = 超大单净流入(元) → 转为亿元
 *   f69 = 大单净流入(元) → 转为亿元
 *   f72 = 中单净流入(元) → 转为亿元
 *   f75 = 小单净流入(元) → 转为亿元
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrawlerSectorCapitalFlowServiceImpl implements CrawlerSectorCapitalFlowService {

    private final TSectorCapitalFlowMapper sectorCapitalFlowMapper;
    private final CrawlLogHelper crawlLogHelper;

    private static final String JOB_NAME = "CrawlerSectorCapitalFlow";
    private static final String BASE_URL =
            "https://push2delay.eastmoney.com/api/qt/clist/get";
    private static final String FIELDS =
            "f2,f3,f4,f12,f14,f62,f66,f69,f72,f75,f78,f81,f84,f87,f184,f204,f205";

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public int crawl() {
        Long logId = crawlLogHelper.begin(JOB_NAME);
        int count = 0;
        try {
            LocalDate today = LocalDate.now();
            List<TSectorCapitalFlow> sectorList = new ArrayList<>();

            // 分页爬取全部板块数据（API 每页最多返回 100 条）
            int pn = 1;
            int pageSize = 100;
            while (true) {
                String url = BASE_URL +
                        "?pn=" + pn + "&pz=" + pageSize +
                        "&po=1&np=1&fltt=2&invt=2" +
                        "&fid=f3" +
                        "&fs=m:90+t:2" +
                        "&fields=" + FIELDS;

                String body = Jsoup.connect(url)
                        .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                        .header("Referer", "https://data.eastmoney.com/bkzj/hy.html")
                        .timeout(15000)
                        .ignoreContentType(true)
                        .get()
                        .body().text();

                JsonNode root = objectMapper.readTree(body);
                JsonNode data = root.get("data");
                if (data == null) {
                    log.warn("[{}] 第{}页 API返回无data字段", JOB_NAME, pn);
                    break;
                }

                JsonNode diff = data.get("diff");
                if (diff == null || !diff.isArray() || diff.size() == 0) {
                    break;
                }

                for (JsonNode item : diff) {
                    try {
                        TSectorCapitalFlow sector = parseSectorItem(item, today);
                        if (sector != null) {
                            sectorList.add(sector);
                        }
                    } catch (Exception e) {
                        log.debug("[{}] 解析板块项失败: {}", JOB_NAME, e.getMessage());
                    }
                }

                log.info("[{}] 第{}页爬取{}条, 累计{}条", JOB_NAME, pn, diff.size(), sectorList.size());

                int total = data.has("total") ? data.get("total").asInt() : 0;
                if (diff.size() < pageSize || sectorList.size() >= total) {
                    break;
                }
                pn++;

                // 页间短暂延迟，避免被反爬
                try { Thread.sleep(300); } catch (InterruptedException ignored) {}
            }

            if (sectorList.isEmpty()) {
                log.warn("[{}] 未获取到任何板块数据", JOB_NAME);
                crawlLogHelper.success(logId, 0);
                return 0;
            }

            // 按涨跌幅降序排列
            sectorList.sort(Comparator.comparing(TSectorCapitalFlow::getChangePercent,
                    Comparator.nullsLast(Comparator.reverseOrder())));

            // 清空全部旧数据，只保留最新一次爬取的结果
            LambdaQueryWrapper<TSectorCapitalFlow> delWrapper = new LambdaQueryWrapper<>();
            delWrapper.gt(TSectorCapitalFlow::getId, 0L);
            int deleted = sectorCapitalFlowMapper.delete(delWrapper);
            log.info("[{}] 清理旧数据{}条，写入{}条", JOB_NAME, deleted, sectorList.size());

            for (TSectorCapitalFlow s : sectorList) {
                sectorCapitalFlowMapper.insert(s);
                count++;
            }

            crawlLogHelper.success(logId, count);
            log.info("[{}] 爬取完成, 入库{}条 (涨{}跌{})", JOB_NAME, count,
                    sectorList.stream().filter(s -> s.getChangePercent() != null && s.getChangePercent().compareTo(BigDecimal.ZERO) >= 0).count(),
                    sectorList.stream().filter(s -> s.getChangePercent() != null && s.getChangePercent().compareTo(BigDecimal.ZERO) < 0).count());
        } catch (Exception e) {
            log.error("[{}] 爬取失败", JOB_NAME, e);
            crawlLogHelper.fail(logId, e.getMessage());
        }
        return count;
    }

    private TSectorCapitalFlow parseSectorItem(JsonNode item, LocalDate tradeDate) {
        TSectorCapitalFlow s = new TSectorCapitalFlow();
        s.setTradeDate(tradeDate);
        s.setSectorCode(safeText(item, "f12"));
        s.setSectorName(safeText(item, "f14"));
        s.setChangePercent(safeDecimal(item, "f3"));
        s.setMainNetInflow(toYi(item, "f62"));
        s.setSuperLargeNetInflow(toYi(item, "f66"));
        s.setLargeNetInflow(toYi(item, "f69"));
        s.setMediumNetInflow(toYi(item, "f72"));
        s.setSmallNetInflow(toYi(item, "f75"));

        if (s.getSectorName() == null || s.getSectorName().isEmpty()) return null;
        return s;
    }

    private String safeText(JsonNode node, String field) {
        JsonNode n = node.get(field);
        if (n == null || n.isNull()) return null;
        String s = n.asText().trim();
        return s.isEmpty() ? null : s;
    }

    private BigDecimal safeDecimal(JsonNode node, String field) {
        JsonNode n = node.get(field);
        if (n == null || n.isNull()) return null;
        String s = n.asText().trim();
        if (s.isEmpty() || "-".equals(s)) return null;
        try {
            return new BigDecimal(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 金额从元转为亿元，保留4位小数 */
    private BigDecimal toYi(JsonNode node, String field) {
        JsonNode n = node.get(field);
        if (n == null || n.isNull()) return null;
        String s = n.asText().trim();
        if (s.isEmpty() || "-".equals(s)) return null;
        try {
            BigDecimal yuan = new BigDecimal(s);
            return yuan.divide(new BigDecimal("100000000"), 4, java.math.RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
