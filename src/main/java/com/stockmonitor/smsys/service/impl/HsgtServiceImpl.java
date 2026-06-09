package com.stockmonitor.smsys.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stockmonitor.smsys.entity.THsgtTrend;
import com.stockmonitor.smsys.mapper.THsgtTrendMapper;
import com.stockmonitor.smsys.service.HsgtService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class HsgtServiceImpl implements HsgtService {

    private final THsgtTrendMapper hsgtTrendMapper;

    @Override
    public List<THsgtTrend> todayDetail() {
        LocalDate tradeDate = findLatestTradeDate();
        if (tradeDate == null) return Collections.emptyList();

        LambdaQueryWrapper<THsgtTrend> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(THsgtTrend::getTradeDate, tradeDate)
               .orderByAsc(THsgtTrend::getDirection)
               .orderByAsc(THsgtTrend::getMarket);
        return hsgtTrendMapper.selectList(wrapper);
    }

    @Override
    public List<THsgtTrend> history(int days) {
        LocalDate tradeDate = findLatestTradeDate();
        if (tradeDate == null) return Collections.emptyList();

        LocalDate startDate = tradeDate.minusDays(days);
        LambdaQueryWrapper<THsgtTrend> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(THsgtTrend::getTradeDate, startDate)
               .orderByAsc(THsgtTrend::getTradeDate)
               .orderByAsc(THsgtTrend::getDirection)
               .orderByAsc(THsgtTrend::getMarket);
        return hsgtTrendMapper.selectList(wrapper);
    }

    /**
     * 找最近有数据的交易日（周末/节假日回退）
     */
    private LocalDate findLatestTradeDate() {
        Page<THsgtTrend> page = new Page<>(1, 1);
        LambdaQueryWrapper<THsgtTrend> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(THsgtTrend::getTradeDate);
        Page<THsgtTrend> result = hsgtTrendMapper.selectPage(page, wrapper);
        if (result.getRecords().isEmpty()) return null;
        return result.getRecords().get(0).getTradeDate();
    }
}
