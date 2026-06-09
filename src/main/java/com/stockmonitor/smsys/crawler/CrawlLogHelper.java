package com.stockmonitor.smsys.crawler;

import com.stockmonitor.smsys.entity.TCrawlLog;
import com.stockmonitor.smsys.mapper.TCrawlLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 爬虫日志记录工具 - 手动记录每次爬取任务的开始/成功/失败
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CrawlLogHelper {

    private final TCrawlLogMapper crawlLogMapper;

    /**
     * 开始爬取，写入一条运行中记录，返回日志ID
     */
    public Long begin(String jobName) {
        TCrawlLog record = new TCrawlLog();
        record.setJobName(jobName);
        record.setStartTime(LocalDateTime.now());
        record.setStatus(0); // 运行中
        record.setRecordCount(0);
        crawlLogMapper.insert(record);
        log.info("[{}] 爬取开始, logId={}", jobName, record.getId());
        return record.getId();
    }

    /**
     * 爬取成功，更新状态和记录数
     */
    public void success(Long logId, int recordCount) {
        TCrawlLog record = new TCrawlLog();
        record.setId(logId);
        record.setEndTime(LocalDateTime.now());
        record.setStatus(1); // 成功
        record.setRecordCount(recordCount);
        crawlLogMapper.updateById(record);
        log.info("logId={} 爬取成功, recordCount={}", logId, recordCount);
    }

    /**
     * 爬取失败，记录异常信息
     */
    public void fail(Long logId, String errorMsg) {
        TCrawlLog record = new TCrawlLog();
        record.setId(logId);
        record.setEndTime(LocalDateTime.now());
        record.setStatus(2); // 失败
        // 截断过长错误信息以适配数据库字段长度
        String truncated = errorMsg != null && errorMsg.length() > 2000
                ? errorMsg.substring(0, 1997) + "..."
                : errorMsg;
        record.setErrorMsg(truncated);
        crawlLogMapper.updateById(record);
        log.error("logId={} 爬取失败, error={}", logId, truncated);
    }
}
