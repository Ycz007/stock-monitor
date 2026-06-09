package com.stockmonitor.smsys.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 证券新闻表 - 存储财经新闻资讯
 */
@Data
@TableName("t_security_news")
public class TSecurityNews {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;
    private String content;
    private String source;
    private LocalDate newsDate;
    private String newsType;
    private String stockCode;
    private String stockName;
    private String url;
    private LocalDateTime createTime;
}
