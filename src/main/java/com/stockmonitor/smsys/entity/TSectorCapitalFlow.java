package com.stockmonitor.smsys.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 板块资金流向表 - 行业板块资金净流入流出
 */
@Data
@TableName("t_sector_capital_flow")
public class TSectorCapitalFlow {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String sectorCode;
    private String sectorName;
    private LocalDate tradeDate;
    private BigDecimal mainNetInflow;
    private BigDecimal superLargeNetInflow;
    private BigDecimal largeNetInflow;
    private BigDecimal mediumNetInflow;
    private BigDecimal smallNetInflow;
    private BigDecimal changePercent;
    private LocalDateTime createTime;
}
