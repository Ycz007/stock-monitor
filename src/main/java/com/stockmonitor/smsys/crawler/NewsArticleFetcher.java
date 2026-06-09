package com.stockmonitor.smsys.crawler;

import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Component;

import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 新闻原文抓取器 — 从新闻URL抓取完整文章内容
 *
 * 支持站点: 新浪财经(article > artibody), 东方财富(newsContent)
 *
 * 返回结构化数据: {title, source, date, paragraphs}
 */
@Slf4j
@Component
public class NewsArticleFetcher {

    private static final String UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    /**
     * 从 URL 抓取文章全文
     *
     * @param url  新闻原文链接
     * @param fallbackTitle  兜底标题（列表中的标题）
     * @return 结构化文章 {title, source, date, paragraphs[], images[], contentBlocks[]}
     *         抓取失败返回 null
     */
    public Map<String, Object> fetch(String url, String fallbackTitle) {
        try {
            Document doc = Jsoup.connect(url)
                    .userAgent(UA)
                    .header("Referer", "https://finance.sina.com.cn/")
                    .timeout(20000)
                    .get();

            Map<String, Object> article = new LinkedHashMap<>();

            // — 标题 —
            String title = extractTitle(doc);
            article.put("title", title != null ? title : fallbackTitle);

            // — 来源 —
            String source = extractSource(doc);
            article.put("source", source != null ? source : "本站");

            // — 日期 —
            String date = extractDate(doc);
            article.put("date", date);

            // — 正文段落 + 图片 —
            Element artibody = doc.selectFirst("#artibody");
            if (artibody == null) {
                log.warn("[ArticleFetcher] 未找到 artibody: {}", url);
                return null;
            }
            // 移除非内容元素（注意：不移除 .img_wrapper，要保留图片容器）
            artibody.select("script, style, .ad, .advertisement, " +
                    ".article-ad, .recommend, .share, .statement, .editor, " +
                    "iframe, noscript, video, .feed-card-content, " +
                    ".app-kaihu, .article-tag, #sina_keyword_ad_area2").remove();

            // 按 HTML 原始顺序遍历子元素，生成 contentBlocks
            List<Map<String, Object>> contentBlocks = new ArrayList<>();
            int totalChars = 0;
            int totalImages = 0;

            Elements children = artibody.children();
            for (Element child : children) {
                // 处理图片容器（div.img_wrapper, div.pictxt, figure 等）
                Elements imgs = child.select("img");
                if (!imgs.isEmpty() && !child.tagName().equals("p")) {
                    for (Element img : imgs) {
                        String imgUrl = extractImageUrl(img);
                        if (imgUrl != null) {
                            Map<String, Object> imgBlock = new LinkedHashMap<>();
                            imgBlock.put("type", "image");
                            imgBlock.put("url", imgUrl);
                            contentBlocks.add(imgBlock);
                            totalImages++;
                        }
                    }
                    continue;
                }

                // 处理段落
                if (child.tagName().equals("p")) {
                    String text = child.text().trim();
                    // 跳过图片说明（短文本紧跟图片后面）
                    if (text.isEmpty()) {
                        // 可能是只有 <br> 的空行
                        continue;
                    }
                    if (text.startsWith("点击进入") || text.startsWith("相关阅读")
                            || text.startsWith("海量资讯") || text.contains("sinaads")
                            || text.startsWith("责任编辑") || text.startsWith("编辑："))
                        continue;
                    // 太短且不含句号的：可能是图片 caption
                    if (text.length() < 15 && !text.contains("。") && !text.contains("，")) {
                        // 检查前一个是不是图片，如果是就当 caption 跳过
                        if (!contentBlocks.isEmpty() && "image".equals(contentBlocks.get(contentBlocks.size() - 1).get("type"))) {
                            continue;
                        }
                    }
                    if (text.length() >= 10) {
                        Map<String, Object> textBlock = new LinkedHashMap<>();
                        textBlock.put("type", "text");
                        textBlock.put("content", text);
                        contentBlocks.add(textBlock);
                        totalChars += text.length();
                    }
                }
            }

            // 如果没提取到任何内容块，尝试整体文本提取
            if (contentBlocks.isEmpty()) {
                String allText = artibody.text().trim().replaceAll("\\s+", "");
                if (allText.length() > 50) {
                    String[] rawParts = allText.split("(?<=[。！？])");
                    for (String part : rawParts) {
                        String t = part.trim();
                        if (!t.isEmpty() && t.length() >= 10) {
                            Map<String, Object> textBlock = new LinkedHashMap<>();
                            textBlock.put("type", "text");
                            textBlock.put("content", t);
                            contentBlocks.add(textBlock);
                            totalChars += t.length();
                        }
                    }
                }
            }

            article.put("contentBlocks", contentBlocks);
            article.put("totalChars", totalChars);
            article.put("totalImages", totalImages);

            log.debug("[ArticleFetcher] 抓取成功: {} -> {}块({}字 + {}图)",
                    url, contentBlocks.size(), totalChars, totalImages);

            return contentBlocks.isEmpty() ? null : article;
        } catch (Exception e) {
            log.warn("[ArticleFetcher] 抓取文章失败: url={}, err={}", url, e.getMessage());
            return null;
        }
    }

    // ========== 图片提取 ==========

    /**
     * 从 img 元素提取有效的图片 URL
     * 优先 data-src（懒加载原图），其次 src，补充协议头，过滤 icon/装饰图
     */
    private String extractImageUrl(Element img) {
        String url = img.attr("data-src");
        if (url.isEmpty()) url = img.attr("src");
        if (url.isEmpty()) return null;
        if (url.startsWith("//")) url = "https:" + url;
        // 过滤明显非内容图
        if (url.contains("_thumb_") || url.contains("icon") || url.contains("logo")
                || url.contains("sinaads") || url.endsWith(".gif") && url.length() < 80)
            return null;
        return url;
    }

    // ========== 标题提取 ==========

    private String extractTitle(Document doc) {
        // 新浪: <h1 class="main-title"> 或 <title>
        Element h1 = doc.selectFirst("h1.main-title, h1.article-title, .article h1, .main-content h1");
        if (h1 != null) return h1.text().trim();

        Element title = doc.selectFirst("title");
        if (title != null) {
            String t = title.text().trim();
            // 清理 "标题_新浪财经_新浪网"
            if (t.contains("_")) t = t.substring(0, t.indexOf("_"));
            if (t.contains("-")) t = t.substring(0, t.lastIndexOf("-"));
            return t.trim();
        }
        return null;
    }

    // ========== 来源/日期提取 ==========

    private String extractSource(Document doc) {
        // 新浪: <a class="source ent-source">媒体名</a>
        Element sourceEl = doc.selectFirst("a.source, .ent-source");
        if (sourceEl != null) {
            String s = sourceEl.text().trim();
            if (!s.isEmpty() && !s.matches("\\d{4}年.*")) return s;
        }
        // 从 meta 取
        Element metaSource = doc.selectFirst("meta[name=\"source\"]");
        if (metaSource != null) {
            String s = metaSource.attr("content").trim();
            if (!s.isEmpty()) return s;
        }
        return null;
    }

    private String extractDate(Document doc) {
        // 新浪: <span class="date">2026年06月06日 21:40</span>
        Element dateEl = doc.selectFirst(
                "span.date, .article-date, .date-source .date, .info-date, .time");
        if (dateEl != null) {
            String d = dateEl.text().trim();
            if (!d.isEmpty()) return d;
        }
        Element meta = doc.selectFirst("meta[name=\"publishdate\"]");
        if (meta != null) return meta.attr("content").trim();
        return null;
    }

}
