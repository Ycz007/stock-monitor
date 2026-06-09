package com.stockmonitor.smsys.service;

import com.stockmonitor.smsys.entity.TSectorCapitalFlow;

import java.util.List;
import java.util.Map;

/**
 * 板块资金流查询服务接口
 */
public interface SectorFlowService {

    /**
     * 查询当日/最近交易日板块资金流，分别返回涨幅Top5和跌幅Top5
     */
    Map<String, List<TSectorCapitalFlow>> todayTop();

    /**
     * 查询全部板块明细（按涨跌幅排序）
     */
    List<TSectorCapitalFlow> listAll();
}
