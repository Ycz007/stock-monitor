package com.stockmonitor.smsys.crawler;

import cn.hutool.core.util.ReflectUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.stockmonitor.smsys.entity.TSystemConfig;
import com.stockmonitor.smsys.mapper.TSystemConfigMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 通用表格爬虫引擎 — 配置驱动，新增爬虫只需在 t_system_config 添加配置
 *
 * 设计理念:
 *   - 读取 t_system_config 中以 "crawl.rule." 开头的配置项
 *   - 解析 JSON 格式的爬取规则
 *   - 按规则执行 Jsoup 爬取 → 字段映射 → MyBatis-Plus 入库
 *   - 新增数据源无需修改 Java 代码，只改配置
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GenericTableCrawler {

    private final TSystemConfigMapper systemConfigMapper;
    private final CrawlLogHelper crawlLogHelper;
    private final ApplicationContext applicationContext;

    private static final String RULE_PREFIX = "crawl.rule.";

    /** Mapper 缓存: tableName -> BaseMapper */
    private final Map<String, BaseMapper<?>> mapperCache = new ConcurrentHashMap<>();

    /**
     * 加载并执行所有已启用的通用爬虫规则
     *
     * @return 成功执行的规则数
     */
    public int crawlAll() {
        LambdaQueryWrapper<TSystemConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.likeRight(TSystemConfig::getConfigKey, RULE_PREFIX);
        List<TSystemConfig> rules = systemConfigMapper.selectList(wrapper);

        if (rules.isEmpty()) {
            log.info("[GenericCrawler] 未找到爬虫规则配置");
            return 0;
        }

        int successCount = 0;
        for (TSystemConfig ruleConfig : rules) {
            try {
                int count = executeRule(ruleConfig);
                if (count >= 0) successCount++;
            } catch (Exception e) {
                log.error("[GenericCrawler] 规则执行失败: key={}", ruleConfig.getConfigKey(), e);
            }
        }
        log.info("[GenericCrawler] 执行完成: {}/{} 规则成功", successCount, rules.size());
        return successCount;
    }

    /**
     * 执行单条爬取规则
     */
    public int executeRule(TSystemConfig ruleConfig) {
        CrawlRuleConfig rule;
        try {
            rule = JSONUtil.toBean(ruleConfig.getConfigValue(), CrawlRuleConfig.class);
        } catch (Exception e) {
            log.error("[GenericCrawler] 规则JSON解析失败: key={}", ruleConfig.getConfigKey(), e);
            return -1;
        }

        Long logId = crawlLogHelper.begin("Generic-" + ruleConfig.getConfigKey());
        int count = 0;
        try {
            Document doc = Jsoup.connect(rule.getUrl())
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .timeout(30000)
                    .get();

            Elements rows = doc.select(rule.getTableSelector());
            if (rows.isEmpty()) {
                log.warn("[GenericCrawler] 未匹配到数据行: selector={}, url={}",
                        rule.getTableSelector(), rule.getUrl());
                crawlLogHelper.success(logId, 0);
                return 0;
            }

            BaseMapper<?> mapper = getMapper(rule.getTargetTable());
            if (mapper == null) {
                log.error("[GenericCrawler] 未找到表对应的Mapper: {}", rule.getTargetTable());
                crawlLogHelper.fail(logId, "Mapper not found: " + rule.getTargetTable());
                return -1;
            }

            for (Element row : rows) {
                try {
                    Object entity = mapRowToEntity(row, rule);
                    if (entity != null) {
                        try {
                            @SuppressWarnings("unchecked")
                            BaseMapper<Object> rawMapper = (BaseMapper<Object>) mapper;
                            rawMapper.insert(entity);
                            count++;
                        } catch (Exception e) {
                            log.debug("[GenericCrawler] 插入失败(可能重复): {}", e.getMessage());
                        }
                    }
                } catch (Exception e) {
                    log.debug("[GenericCrawler] 行解析失败: {}", e.getMessage());
                }
            }

            crawlLogHelper.success(logId, count);
            log.info("[GenericCrawler] {} 完成: 入库{}条", ruleConfig.getConfigKey(), count);
        } catch (Exception e) {
            log.error("[GenericCrawler] {} 执行异常", ruleConfig.getConfigKey(), e);
            crawlLogHelper.fail(logId, e.getMessage());
        }
        return count;
    }

    /**
     * 将 HTML 行元素映射为实体对象
     */
    private Object mapRowToEntity(Element row, CrawlRuleConfig rule) {
        // 根据 targetTable 推断实体类，如 "t_china_index" -> TChinaIndex
        String entityClassName = tableNameToEntityClass(rule.getTargetTable());
        Class<?> entityClass;
        try {
            entityClass = Class.forName(entityClassName);
        } catch (ClassNotFoundException e) {
            log.error("[GenericCrawler] 实体类不存在: {}", entityClassName);
            return null;
        }

        Object entity;
        try {
            entity = entityClass.getDeclaredConstructor().newInstance();
        } catch (Exception e) {
            return null;
        }

        // 设置通用字段
        try {
            ReflectUtil.setFieldValue(entity, "tradeDate", LocalDate.now());
        } catch (Exception ignored) { }

        for (CrawlRuleConfig.FieldMapping fm : rule.getFieldMappings()) {
            try {
                Element cell = row.selectFirst(fm.getSelector());
                if (cell == null) continue;
                String rawText = cell.text().trim();

                // 正则提取
                if (fm.getRegex() != null && !fm.getRegex().isEmpty()) {
                    Matcher m = Pattern.compile(fm.getRegex()).matcher(rawText);
                    rawText = m.find() ? m.group() : rawText;
                }

                Object value = convertType(rawText, fm.getType());
                if (value != null) {
                    ReflectUtil.setFieldValue(entity, fm.getField(), value);
                }
            } catch (Exception e) {
                log.debug("[GenericCrawler] 字段映射失败: field={}, selector={}",
                        fm.getField(), fm.getSelector());
            }
        }

        // 设置 createTime
        try {
            ReflectUtil.setFieldValue(entity, "createTime", LocalDateTime.now());
        } catch (Exception ignored) { }

        return entity;
    }

    /**
     * 表名 → 实体类全限定名
     * t_china_index → com.stockmonitor.smsys.entity.TChinaIndex
     */
    private String tableNameToEntityClass(String tableName) {
        String basePackage = "com.stockmonitor.smsys.entity.";
        // t_china_index → TChinaIndex
        String className = tableName;
        if (className.startsWith("t_")) className = className.substring(2);
        String[] parts = className.split("_");
        StringBuilder sb = new StringBuilder("T");
        for (String part : parts) {
            if (!part.isEmpty()) {
                sb.append(Character.toUpperCase(part.charAt(0)));
                sb.append(part.substring(1));
            }
        }
        return basePackage + sb;
    }

    /**
     * 根据表名获取对应的 MyBatis-Plus Mapper
     */
    private BaseMapper<?> getMapper(String tableName) {
        return mapperCache.computeIfAbsent(tableName, key -> {
            String className = tableNameToEntityClass(key);
            // mapperName: TChinaIndexMapper
            String mapperName = className.substring(className.lastIndexOf('.') + 1) + "Mapper";
            String mapperBeanName = Character.toLowerCase(mapperName.charAt(0)) + mapperName.substring(1);
            try {
                return (BaseMapper<?>) applicationContext.getBean(mapperBeanName);
            } catch (Exception e) {
                log.warn("[GenericCrawler] Mapper bean未找到: {}", mapperBeanName);
                return null;
            }
        });
    }

    /**
     * 类型转换
     */
    private Object convertType(String text, String type) {
        if (text.isEmpty()) return null;
        try {
            switch (type.toLowerCase()) {
                case "decimal": return new BigDecimal(text.replace(",", "").replace("%", ""));
                case "int": return Integer.parseInt(text.replace(",", ""));
                case "date": return LocalDate.parse(text);
                case "string":
                default: return text;
            }
        } catch (Exception e) {
            return text; // 转换失败时返回原始文本
        }
    }
}
