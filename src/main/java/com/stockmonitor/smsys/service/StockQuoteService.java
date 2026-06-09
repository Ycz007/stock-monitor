package com.stockmonitor.smsys.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stockmonitor.smsys.entity.TCrawlData;
import com.stockmonitor.smsys.entity.TStockQuote;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface StockQuoteService {

    /**
     * 分页查询最新行情（每日快照）
     */
    Page<TStockQuote> pageLatest(int page, int size);

    /**
     * 按市场分类查询最新行情
     */
    List<TStockQuote> listByMarket(String market);

    /**
     * 查询全部最新行情
     */
    List<TStockQuote> listLatest();

    /**
     * 按股票代码查询最新行情
     */
    TStockQuote getByCode(String code);

    /**
     * 查询当日分时数据（从 t_crawl_data，精确到分钟）
     */
    List<TCrawlData> getKline(String code, int days);

    /**
     * 查询日K线历史（从 t_stock_quote，适合30天查询）
     */
    List<TStockQuote> getDailyKline(String code, int days);

    /**
     * 从分时表聚合日K线（适合≤7天，OHLC 由分钟数据计算，准确）
     * @return [{tradeDate, open, high, low, close, volume, changePercent, stockName}]
     */
    List<Map<String, Object>> getDailyKlineFromCrawl(String code, int days);

    /**
     * 清除 N 天前的分时数据
     * @param days 保留天数
     * @return 删除条数
     */
    int cleanOldCrawlData(int days);

    /**
     * 清除 N 天前的个股日K快照数据
     * @param days 保留天数
     * @return 删除条数
     */
    int cleanOldStockQuote(int days);
}
