package com.stockmonitor.smsys.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 爬取日志表 - 记录每次爬虫任务的执行情况
 */
@Data
@TableName("t_crawl_log")
public class TCrawlLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String jobName;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer status;
    private Integer recordCount;
    private String errorMsg;
    private LocalDateTime createTime;
}
