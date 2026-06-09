package com.stockmonitor.smsys.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stockmonitor.smsys.common.PageResult;
import com.stockmonitor.smsys.common.Result;
import com.stockmonitor.smsys.crawler.CrawlerSecurityNewsService;
import com.stockmonitor.smsys.crawler.NewsArticleFetcher;
import com.stockmonitor.smsys.entity.TSecurityNews;
import com.stockmonitor.smsys.service.SecurityNewsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 证券快讯控制层
 *
 * 请求路径: /api/news
 */
@Slf4j
@RestController
@RequestMapping("/api/news")
@RequiredArgsConstructor
public class SecurityNewsController {

    private final SecurityNewsService securityNewsService;
    private final CrawlerSecurityNewsService crawlerSecurityNewsService;
    private final NewsArticleFetcher articleFetcher;

    /**
     * 获取证券快讯列表（分页，最新消息在顶部）
     *
     * 如果数据为空，自动触发一次爬取
     */
    @GetMapping("/express")
    public Result<PageResult<TSecurityNews>> listExpress(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {

        Page<TSecurityNews> result = securityNewsService.page(page, size);

        if (result.getTotal() == 0) {
            try {
                log.info("证券快讯数据为空, 自动触发爬取...");
                crawlerSecurityNewsService.crawl();
                result = securityNewsService.page(page, size);
            } catch (Exception e) {
                log.error("自动爬取证券快讯失败: {}", e.getMessage());
            }
        }

        return Result.ok(PageResult.of(result));
    }

    /**
     * 获取单条快讯详情
     */
    @GetMapping("/{id}")
    public Result<TSecurityNews> getDetail(@PathVariable Long id) {
        TSecurityNews news = securityNewsService.getById(id);
        if (news == null) {
            return Result.fail(404, "快讯不存在");
        }
        return Result.ok(news);
    }

    /**
     * 抓取新闻原文全文（从新闻URL获取完整文章）
     *
     * 从 t_security_news.url 加载文章详情页，提取正文内容
     * 返回格式: {title, source, date, paragraphs[], totalChars}
     */
    @GetMapping("/{id}/article")
    public Result<Map<String, Object>> getArticle(@PathVariable Long id) {
        TSecurityNews news = securityNewsService.getById(id);
        if (news == null) {
            return Result.fail(404, "快讯不存在");
        }
        String url = news.getUrl();
        if (url == null || url.isEmpty()) {
            // 无 URL，返回数据库中的内容
            Map<String, Object> fallback = new java.util.LinkedHashMap<>();
            fallback.put("title", news.getTitle());
            fallback.put("source", news.getSource());
            fallback.put("date", news.getNewsDate() != null ? news.getNewsDate().toString() : null);
            fallback.put("paragraphs", news.getContent() != null
                    ? java.util.Arrays.asList(news.getContent()) : java.util.Collections.emptyList());
            fallback.put("totalChars", news.getContent() != null ? news.getContent().length() : 0);
            return Result.ok(fallback);
        }

        Map<String, Object> article = articleFetcher.fetch(url, news.getTitle());
        if (article == null) {
            return Result.fail(500, "抓取原文失败，请稍后重试或点击原文链接查看");
        }
        return Result.ok(article);
    }

    /**
     * 标记快讯已读
     */
    @PostMapping("/read/{id}")
    public Result<Void> markRead(@PathVariable Long id) {
        boolean success = securityNewsService.markRead(id);
        if (success) {
            return Result.ok();
        }
        return Result.fail(404, "快讯不存在");
    }
}
