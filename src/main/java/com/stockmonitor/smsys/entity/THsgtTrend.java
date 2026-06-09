package com.stockmonitor.smsys.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 沪深港通趋势表 - 北向/南向资金流向
 */
@Data
@TableName("t_hsgt_trend")
public class THsgtTrend {

    @TableId(type = IdType.AUTO)
    private Long id;

    private LocalDate tradeDate;
    private String direction;
    private String market;
    private BigDecimal netInflow;
    private BigDecimal balance;
    private LocalDateTime createTime;
}
