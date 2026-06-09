package com.stockmonitor.smsys.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stockmonitor.smsys.entity.TNewStockCalendar;
import com.stockmonitor.smsys.mapper.TNewStockCalendarMapper;
import com.stockmonitor.smsys.service.NewStockService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NewStockServiceImpl implements NewStockService {

    private final TNewStockCalendarMapper newStockCalendarMapper;

    @Override
    public Page<TNewStockCalendar> page(int pageNum, int pageSize) {
        Page<TNewStockCalendar> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<TNewStockCalendar> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(TNewStockCalendar::getListingDate);
        return newStockCalendarMapper.selectPage(page, wrapper);
    }
}
