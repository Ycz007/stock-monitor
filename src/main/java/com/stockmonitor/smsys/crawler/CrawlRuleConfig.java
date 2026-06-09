package com.stockmonitor.smsys.crawler;

import lombok.Data;
import java.util.List;

/**
 * 通用爬虫规则配置模型 — 存储在 t_system_config.config_value (JSON格式)
 *
 * 示例 JSON:
 * {
 *   "url": "https://example.com/data",
 *   "method": "GET",
 *   "tableSelector": "table.data-table tbody tr",
 *   "targetTable": "t_china_index",
 *   "fieldMappings": [
 *     {"selector": "td:nth-child(1) a", "field": "indexName", "type": "string"},
 *     {"selector": "td:nth-child(2)",   "field": "closePrice", "type": "decimal"}
 *   ]
 * }
 */
@Data
public class CrawlRuleConfig {

    /** 目标URL */
    private String url;

    /** 请求方法 GET / POST */
    private String method = "GET";

    /** CSS选择器 — 定位数据行 */
    private String tableSelector;

    /** 目标数据库表名 */
    private String targetTable;

    /** 字段映射列表 */
    private List<FieldMapping> fieldMappings;

    @Data
    public static class FieldMapping {
        /** CSS选择器（相对于行元素） */
        private String selector;
        /** 目标实体类字段名（驼峰） */
        private String field;
        /** 数据类型: string / decimal / int / date */
        private String type = "string";
        /** 正则提取（可选），如 "\\d+\\.?\\d*" */
        private String regex;
    }
}
