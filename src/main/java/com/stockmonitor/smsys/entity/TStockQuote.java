package com.stockmonitor.smsys.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 股票行情表 - 存储个股实时行情快照，用于页面展示
 */
@Data
@TableName("t_stock_quote")
public class TStockQuote {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 股票代码，如 sh600519 */
    private String stockCode;

    /** 股票名称，如 贵州茅台 */
    private String stockName;

    /** 交易日期 */
    private LocalDate tradeDate;

    /** 最新价（当前价） */
    private BigDecimal latestPrice;

    /** 涨跌额 */
    private BigDecimal changeAmount;

    /** 涨跌幅（百分比） */
    private BigDecimal changePercent;

    /** 今开盘 */
    private BigDecimal openPrice;

    /** 最高价 */
    private BigDecimal highPrice;

    /** 最低价 */
    private BigDecimal lowPrice;

    /** 昨收盘 */
    private BigDecimal prevClose;

    /** 成交量（手） */
    private BigDecimal volume;

    /** 成交额（元） */
    private BigDecimal amount;

    /** 换手率（百分比） */
    private BigDecimal turnoverRate;

    /** 振幅（百分比） */
    private BigDecimal amplitude;

    /**
     * 股市市场分类
     * ASIA    — 亚洲（沪深A股、港股、日股、韩股）
     * EUROPE  — 欧洲（英股、德股、法股）
     * AMERICA — 美洲（美股、加股）
     * OCEANIA — 澳洲（澳股、新西兰）
     */
    private String market;

    /** 数据来源，如 sina / eastmoney */
    private String source;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
