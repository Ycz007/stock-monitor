package com.stockmonitor.smsys.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stockmonitor.smsys.entity.TSectorCapitalFlow;
import com.stockmonitor.smsys.mapper.TSectorCapitalFlowMapper;
import com.stockmonitor.smsys.service.SectorFlowService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SectorFlowServiceImpl implements SectorFlowService {

    private final TSectorCapitalFlowMapper sectorCapitalFlowMapper;

    @Override
    public Map<String, List<TSectorCapitalFlow>> todayTop() {
        // 先找最近有数据的交易日（周末/节假日回退）
        LocalDate tradeDate = findLatestTradeDate();
        if (tradeDate == null) {
            Map<String, List<TSectorCapitalFlow>> result = new HashMap<>();
            result.put("topUp", Collections.emptyList());
            result.put("topDown", Collections.emptyList());
            return result;
        }

        // 涨幅前5
        Page<TSectorCapitalFlow> upPage = new Page<>(1, 10);
        LambdaQueryWrapper<TSectorCapitalFlow> upWrapper = new LambdaQueryWrapper<>();
        upWrapper.eq(TSectorCapitalFlow::getTradeDate, tradeDate)
                 .ge(TSectorCapitalFlow::getChangePercent, BigDecimal.ZERO)
                 .orderByDesc(TSectorCapitalFlow::getChangePercent);
        List<TSectorCapitalFlow> topUp = sectorCapitalFlowMapper.selectPage(upPage, upWrapper).getRecords();

        // 跌幅前5
        Page<TSectorCapitalFlow> downPage = new Page<>(1, 10);
        LambdaQueryWrapper<TSectorCapitalFlow> downWrapper = new LambdaQueryWrapper<>();
        downWrapper.eq(TSectorCapitalFlow::getTradeDate, tradeDate)
                   .lt(TSectorCapitalFlow::getChangePercent, BigDecimal.ZERO)
                   .orderByAsc(TSectorCapitalFlow::getChangePercent);
        List<TSectorCapitalFlow> topDown = sectorCapitalFlowMapper.selectPage(downPage, downWrapper).getRecords();

        Map<String, List<TSectorCapitalFlow>> result = new HashMap<>();
        result.put("topUp", topUp);
        result.put("topDown", topDown);
        return result;
    }

    /**
     * 查全部板块明细（不做涨跌幅过滤，供完整数据表使用）
     */
    public List<TSectorCapitalFlow> listAll() {
        LocalDate tradeDate = findLatestTradeDate();
        if (tradeDate == null) return Collections.emptyList();

        LambdaQueryWrapper<TSectorCapitalFlow> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TSectorCapitalFlow::getTradeDate, tradeDate)
               .orderByDesc(TSectorCapitalFlow::getChangePercent);
        return sectorCapitalFlowMapper.selectList(wrapper);
    }

    /**
     * 找最近有数据的交易日
     */
    private LocalDate findLatestTradeDate() {
        Page<TSectorCapitalFlow> page = new Page<>(1, 1);
        LambdaQueryWrapper<TSectorCapitalFlow> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(TSectorCapitalFlow::getTradeDate);
        Page<TSectorCapitalFlow> result = sectorCapitalFlowMapper.selectPage(page, wrapper);
        if (result.getRecords().isEmpty()) return null;
        return result.getRecords().get(0).getTradeDate();
    }
}
