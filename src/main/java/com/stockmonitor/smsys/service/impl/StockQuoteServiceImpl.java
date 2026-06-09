package com.stockmonitor.smsys.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stockmonitor.smsys.entity.TCrawlData;
import com.stockmonitor.smsys.entity.TStockQuote;
import com.stockmonitor.smsys.mapper.TCrawlDataMapper;
import com.stockmonitor.smsys.mapper.TStockQuoteMapper;
import com.stockmonitor.smsys.service.StockQuoteService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class StockQuoteServiceImpl implements StockQuoteService {

    private final TStockQuoteMapper stockQuoteMapper;
    private final TCrawlDataMapper crawlDataMapper;

    @Override
    public Page<TStockQuote> pageLatest(int page, int size) {
        Page<TStockQuote> p = new Page<>(page, size);
        LambdaQueryWrapper<TStockQuote> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(TStockQuote::getUpdateTime);
        return stockQuoteMapper.selectPage(p, wrapper);
    }

    @Override
    public List<TStockQuote> listByMarket(String market) {
        // 只取每个股票最新交易日的数据
        LambdaQueryWrapper<TStockQuote> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TStockQuote::getMarket, market)
               .apply("trade_date = (SELECT MAX(t2.trade_date) FROM t_stock_quote t2 WHERE t2.stock_code = t_stock_quote.stock_code)")
               .orderByDesc(TStockQuote::getUpdateTime);
        return stockQuoteMapper.selectList(wrapper);
    }

    @Override
    public List<TStockQuote> listLatest() {
        // 只取每个股票最新交易日的数据
        LambdaQueryWrapper<TStockQuote> wrapper = new LambdaQueryWrapper<>();
        wrapper.apply("trade_date = (SELECT MAX(t2.trade_date) FROM t_stock_quote t2 WHERE t2.stock_code = t_stock_quote.stock_code)")
               .orderByDesc(TStockQuote::getUpdateTime);
        return stockQuoteMapper.selectList(wrapper);
    }

    @Override
    public TStockQuote getByCode(String code) {
        Page<TStockQuote> page = new Page<>(1, 1);
        LambdaQueryWrapper<TStockQuote> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TStockQuote::getStockCode, code)
               .orderByDesc(TStockQuote::getUpdateTime);
        Page<TStockQuote> result = stockQuoteMapper.selectPage(page, wrapper);
        if (result.getRecords().isEmpty()) return null;
        return result.getRecords().get(0);
    }

    @Override
    public List<TCrawlData> getKline(String code, int days) {
        LambdaQueryWrapper<TCrawlData> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TCrawlData::getStockCode, code);
        if (days <= 1) {
            // 当日分时：只要今天
            wrapper.eq(TCrawlData::getTradeDate, LocalDate.now());
        } else {
            // 多日聚合：取近N天
            wrapper.ge(TCrawlData::getTradeDate, LocalDate.now().minusDays(days));
        }
        wrapper.orderByAsc(TCrawlData::getTradeDate)
               .orderByAsc(TCrawlData::getTradeTime);
        return crawlDataMapper.selectList(wrapper);
    }

    @Override
    public List<TStockQuote> getDailyKline(String code, int days) {
        LocalDate startDate = LocalDate.now().minusDays(days);
        LambdaQueryWrapper<TStockQuote> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TStockQuote::getStockCode, code)
               .ge(TStockQuote::getTradeDate, startDate)
               .orderByAsc(TStockQuote::getTradeDate);
        return stockQuoteMapper.selectList(wrapper);
    }

    // ==================== 7天内聚合日K（从分时表） ====================

    @Override
    public List<Map<String, Object>> getDailyKlineFromCrawl(String code, int days) {
        List<TCrawlData> rawList = getKline(code, days);
        if (rawList.isEmpty()) return Collections.emptyList();

        // 按 tradeDate 分组
        Map<LocalDate, List<TCrawlData>> grouped = new LinkedHashMap<>();
        for (TCrawlData d : rawList) {
            grouped.computeIfAbsent(d.getTradeDate(), k -> new ArrayList<>()).add(d);
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<LocalDate, List<TCrawlData>> entry : grouped.entrySet()) {
            LocalDate tradeDate = entry.getKey();
            List<TCrawlData> points = entry.getValue();
            if (points.isEmpty()) continue;

            // 按 tradeTime 排序
            points.sort(Comparator.comparing(TCrawlData::getTradeTime, Comparator.nullsLast(Comparator.naturalOrder())));

            TCrawlData first = points.get(0);
            TCrawlData last = points.get(points.size() - 1);

            BigDecimal open = first.getCurrentPrice();
            BigDecimal close = last.getCurrentPrice();
            BigDecimal high = points.stream()
                    .map(TCrawlData::getCurrentPrice)
                    .filter(Objects::nonNull)
                    .max(BigDecimal::compareTo).orElse(close);
            BigDecimal low = points.stream()
                    .map(TCrawlData::getCurrentPrice)
                    .filter(Objects::nonNull)
                    .min(BigDecimal::compareTo).orElse(close);

            // 成交量取当日最大
            BigDecimal maxVolume = points.stream()
                    .map(TCrawlData::getVolume)
                    .filter(Objects::nonNull)
                    .max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);

            // 涨跌幅用收盘 vs 昨收
            BigDecimal pct = BigDecimal.ZERO;
            if (last.getPrevClose() != null && last.getPrevClose().compareTo(BigDecimal.ZERO) > 0) {
                pct = close.subtract(last.getPrevClose())
                        .divide(last.getPrevClose(), 6, RoundingMode.HALF_UP)
                        .multiply(new BigDecimal("100"))
                        .setScale(2, RoundingMode.HALF_UP);
            }

            Map<String, Object> point = new LinkedHashMap<>();
            point.put("tradeDate", tradeDate.toString());
            point.put("stockName", last.getStockName());
            point.put("open", open);
            point.put("high", high);
            point.put("low", low);
            point.put("close", close);
            point.put("volume", maxVolume);
            point.put("changePercent", pct);
            result.add(point);
        }
        return result;
    }

    // ==================== 数据清理 ====================

    @Override
    public int cleanOldCrawlData(int days) {
        LocalDate threshold = LocalDate.now().minusDays(days);
        LambdaQueryWrapper<TCrawlData> wrapper = new LambdaQueryWrapper<>();
        wrapper.lt(TCrawlData::getTradeDate, threshold);
        long count = crawlDataMapper.selectCount(wrapper);
        if (count > 0) {
            crawlDataMapper.delete(wrapper);
            log.info("[清理] 删除{}天前的分时数据, 共{}条", days, count);
        }
        return (int) count;
    }

    @Override
    public int cleanOldStockQuote(int days) {
        LocalDate threshold = LocalDate.now().minusDays(days);
        LambdaQueryWrapper<TStockQuote> wrapper = new LambdaQueryWrapper<>();
        wrapper.lt(TStockQuote::getTradeDate, threshold);
        long count = stockQuoteMapper.selectCount(wrapper);
        if (count > 0) {
            stockQuoteMapper.delete(wrapper);
            log.info("[清理] 删除{}天前的个股日K数据, 共{}条", days, count);
        }
        return (int) count;
    }
}
