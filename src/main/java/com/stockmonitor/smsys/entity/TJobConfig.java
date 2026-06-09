package com.stockmonitor.smsys.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 任务配置表 - 定时任务调度配置
 */
@Data
@TableName("t_job_config")
public class TJobConfig {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String jobName;
    private String jobGroup;
    private String cronExpression;
    private String targetUrl;
    private Integer status;
    private String description;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
