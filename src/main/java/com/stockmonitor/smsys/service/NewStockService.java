package com.stockmonitor.smsys.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stockmonitor.smsys.entity.TNewStockCalendar;

/**
 * 新股日历查询服务接口
 */
public interface NewStockService {

    /**
     * 分页查询新股日历，按上市日期倒序
     */
    Page<TNewStockCalendar> page(int pageNum, int pageSize);
}
