package com.stockmonitor.smsys.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统配置表 - 系统参数键值对配置
 */
@Data
@TableName("t_system_config")
public class TSystemConfig {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String configKey;
    private String configValue;
    private String configType;
    private String description;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
