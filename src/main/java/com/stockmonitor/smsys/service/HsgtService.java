package com.stockmonitor.smsys.service;

import com.stockmonitor.smsys.entity.THsgtTrend;

import java.util.List;

/**
 * 沪深港通查询服务接口
 */
public interface HsgtService {

    /**
     * 查询当日港股通成交总额和净买额
     */
    List<THsgtTrend> todayDetail();

    /**
     * 查询历史每日净流入汇总（按天聚合北向+南向）
     * @param days 查询天数
     * @return 按日期升序的每日汇总
     */
    List<THsgtTrend> history(int days);
}
