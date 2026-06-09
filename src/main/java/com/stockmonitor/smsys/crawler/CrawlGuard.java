package com.stockmonitor.smsys.crawler;

import com.stockmonitor.smsys.entity.TCrawlLog;
import com.stockmonitor.smsys.mapper.TCrawlLogMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 爬虫幂等性守卫 - 基于数据库 t_crawl_log 表
 *
 * 原理: 爬取开始前检查是否已有 status=0(运行中) 的记录，
 * 若有则说明该任务正在其他节点执行，跳过本次触发。
 *
 * 配合 XXL-Job 的 "阻塞处理策略=丢弃后续调度" 可实现双重保障。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CrawlGuard {

    private final TCrawlLogMapper crawlLogMapper;

    /**
     * 宽限时间阈值（分钟）：超过此时间仍在"运行中"的记录视为僵尸，允许覆盖
     */
    private static final int ZOMBIE_THRESHOLD_MINUTES = 30;

    /**
     * 尝试获取执行权。
     *
     * @param jobName 任务名称
     * @return true=可以执行  false=已有运行中实例，跳过
     */
    public boolean tryAcquire(String jobName) {
        // 查询该任务最近一条"运行中"的记录
        LambdaQueryWrapper<TCrawlLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TCrawlLog::getJobName, jobName)
               .eq(TCrawlLog::getStatus, 0)  // 运行中
               .orderByDesc(TCrawlLog::getId)
               .last("LIMIT 1");
        TCrawlLog running = crawlLogMapper.selectOne(wrapper);

        if (running == null) {
            return true; // 无运行中记录，可以执行
        }

        // 存在运行中记录，检查是否是僵尸记录（超过阈值时间未完成）
        LocalDateTime threshold = LocalDateTime.now().minusMinutes(ZOMBIE_THRESHOLD_MINUTES);
        if (running.getStartTime().isBefore(threshold)) {
            log.warn("[{}] 发现僵尸运行记录(logId={}, startTime={})，强制覆盖",
                    jobName, running.getId(), running.getStartTime());
            // 标记僵尸记录为失败
            TCrawlLog update = new TCrawlLog();
            update.setId(running.getId());
            update.setStatus(2);
            update.setEndTime(LocalDateTime.now());
            update.setErrorMsg("僵尸记录: 超过" + ZOMBIE_THRESHOLD_MINUTES + "分钟未完成，被后续任务覆盖");
            crawlLogMapper.updateById(update);
            return true;
        }

        log.warn("[{}] 已有运行中实例(logId={}, startTime={})，本次跳过",
                jobName, running.getId(), running.getStartTime());
        return false;
    }
}
