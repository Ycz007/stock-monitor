package com.stockmonitor.smsys.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 新股日历表 - 新股申购/上市信息
 */
@Data
@TableName("t_new_stock_calendar")
public class TNewStockCalendar {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String stockCode;
    private String stockName;
    private LocalDate ipoDate;
    private LocalDate listingDate;
    private BigDecimal issuePrice;
    private BigDecimal issuePe;
    private String industry;
    private String market;
    private Integer status;
    private LocalDateTime createTime;
}
