package com.stockmonitor.smsys.crawler;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Redis 分布式锁替代方案 - 基于 JVM 内存的简单实现
 *
 * 适用于单节点部署场景。多节点部署时请启用 Redis 依赖并替换为 RedisTemplate 实现。
 *
 * 启用 Redis 版本的步骤:
 * 1. pom.xml 取消 spring-boot-starter-data-redis 注释
 * 2. application.yml 配置 Redis 连接
 * 3. 将本类中的 ConcurrentHashMap 替换为 StringRedisTemplate.opsForValue().setIfAbsent()
 */
@Slf4j
@Component
public class DistLockService {

    /**
     * 锁持有者映射: lockKey -> 持有时间戳
     * 生产环境多节点部署时替换为 Redis SETNX
     */
    private final ConcurrentHashMap<String, Long> lockMap = new ConcurrentHashMap<>();

    /** 锁过期时间(毫秒)，防止死锁 */
    private static final long LOCK_EXPIRE_MS = 5 * 60 * 1000; // 5分钟

    /**
     * 尝试获取分布式锁
     *
     * @param lockKey 锁标识
     * @return true=获取成功  false=锁被占用
     */
    public boolean tryLock(String lockKey) {
        long now = System.currentTimeMillis();
        // 原子操作: 仅当 key 不存在时设置
        Long previous = lockMap.putIfAbsent(lockKey, now);
        if (previous == null) {
            log.debug("获取锁成功: {}", lockKey);
            return true;
        }
        // 检查锁是否过期
        if (now - previous > LOCK_EXPIRE_MS) {
            lockMap.put(lockKey, now);
            log.warn("锁已过期，强制获取: {}", lockKey);
            return true;
        }
        log.debug("锁被占用: {}", lockKey);
        return false;
    }

    /**
     * 释放分布式锁
     */
    public void unlock(String lockKey) {
        lockMap.remove(lockKey);
        log.debug("释放锁: {}", lockKey);
    }

    // ========== Redis 版本参考实现（启用 Redis 依赖后替换上方代码）==========
    /*
    @Autowired
    private StringRedisTemplate redisTemplate;

    public boolean tryLock(String lockKey) {
        Boolean success = redisTemplate.opsForValue()
                .setIfAbsent("crawl:lock:" + lockKey, "1", Duration.ofMinutes(5));
        return Boolean.TRUE.equals(success);
    }

    public void unlock(String lockKey) {
        redisTemplate.delete("crawl:lock:" + lockKey);
    }
    */
}
