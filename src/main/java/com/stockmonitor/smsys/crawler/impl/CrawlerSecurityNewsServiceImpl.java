package com.stockmonitor.smsys.crawler.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockmonitor.smsys.crawler.CrawlerSecurityNewsService;
import com.stockmonitor.smsys.crawler.CrawlLogHelper;
import com.stockmonitor.smsys.entity.TSecurityNews;
import com.stockmonitor.smsys.mapper.TSecurityNewsMapper;
import com.stockmonitor.smsys.websocket.NewsPushService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * 证券快讯爬虫 — 使用新浪财经滚动新闻API
 *
 * 数据源: https://feed.mix.sina.com.cn/api/roll/get
 *
 * 参数:
 *   pageid=153   — 财经频道
 *   lid=2509     — 7x24小时滚动
 *   num=50       — 每页条数
 *
 * 返回关键字段:
 *   title   — 标题
 *   ctime   — 发布时间(Unix秒)
 *   url     — 原文链接
 *   docid   — 文档ID
 *   mediaid — 媒体ID(0=原创)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrawlerSecurityNewsServiceImpl implements CrawlerSecurityNewsService {

    private final TSecurityNewsMapper securityNewsMapper;
    private final CrawlLogHelper crawlLogHelper;
    private final NewsPushService newsPushService;

    private static final String JOB_NAME = "CrawlerSecurityNews";
    private static final String API_URL =
            "https://feed.mix.sina.com.cn/api/roll/get" +
            "?pageid=153" +
            "&lid=2509" +
            "&k=" +
            "&num=50" +
            "&page=1" +
            "&callback=";

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public int crawl() {
        Long logId = crawlLogHelper.begin(JOB_NAME);
        int count = 0;
        try {
            String body = Jsoup.connect(API_URL)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
                    .header("Referer", "https://finance.sina.com.cn/")
                    .timeout(15000)
                    .ignoreContentType(true)
                    .get()
                    .body().text();

            if (body.isEmpty() || !body.startsWith("{")) {
                log.warn("[{}] API返回异常", JOB_NAME);
                crawlLogHelper.success(logId, 0);
                return 0;
            }

            JsonNode root = objectMapper.readTree(body);
            JsonNode result = root.get("result");
            if (result == null) {
                log.warn("[{}] API返回无result字段", JOB_NAME);
                crawlLogHelper.success(logId, 0);
                return 0;
            }

            JsonNode dataArr = result.get("data");
            if (dataArr == null || !dataArr.isArray()) {
                log.warn("[{}] API返回无data数组", JOB_NAME);
                crawlLogHelper.success(logId, 0);
                return 0;
            }

            for (JsonNode item : dataArr) {
                try {
                    TSecurityNews news = parseNewsItem(item);
                    if (news != null) {
                        try {
                            securityNewsMapper.insert(news);
                            count++;
                        } catch (Exception e) {
                            // 已存在则跳过
                        }
                    }
                } catch (Exception e) {
                    log.debug("[{}] 解析快讯条目失败: {}", JOB_NAME, e.getMessage());
                }
            }

            crawlLogHelper.success(logId, count);
            if (count > 0) {
                newsPushService.checkAndPush();
            }
            log.info("[{}] 爬取完成, 入库{}条", JOB_NAME, count);
        } catch (Exception e) {
            log.error("[{}] 爬取失败", JOB_NAME, e);
            crawlLogHelper.fail(logId, e.getMessage());
        }
        return count;
    }

    private TSecurityNews parseNewsItem(JsonNode item) {
        String title = safeText(item, "title");
        if (title == null || title.isEmpty()) return null;

        TSecurityNews news = new TSecurityNews();
        news.setTitle(title);

        // 来源
        String mediaName = safeText(item, "media_name");
        if (mediaName != null && !mediaName.isEmpty()) {
            news.setSource(mediaName);
        } else {
            // 根据mediaid判断
            String mediaid = safeText(item, "mediaid");
            news.setSource(mediaid != null && !"0".equals(mediaid) ? "合作媒体" : "新浪财经");
        }

        // 链接
        String url = safeText(item, "url");
        if (url != null) {
            news.setUrl(url);
        }

        // 类型
        String level = safeText(item, "level");
        if ("1".equals(level)) {
            news.setNewsType("tip");  // 重要快讯
        } else {
            news.setNewsType("info");
        }

        // 时间：ctime 是 Unix 秒时间戳
        String ctime = safeText(item, "ctime");
        if (ctime != null) {
            try {
                long ts = Long.parseLong(ctime);
                Instant instant = Instant.ofEpochSecond(ts);
                LocalDate date = instant.atZone(ZoneId.of("Asia/Shanghai")).toLocalDate();
                news.setNewsDate(date);
            } catch (Exception e) {
                news.setNewsDate(LocalDate.now());
            }
        } else {
            news.setNewsDate(LocalDate.now());
        }

        // 内容（概要）
        String summary = safeText(item, "intro");
        if (summary != null) {
            news.setContent(summary);
        }

        return news;
    }

    private String safeText(JsonNode node, String field) {
        JsonNode n = node.get(field);
        if (n == null || n.isNull()) return null;
        String s = n.asText().trim();
        return s.isEmpty() ? null : s;
    }
}
