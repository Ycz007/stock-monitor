package com.stockmonitor.smsys.crawler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.stereotype.Component;

/**
 * 爬虫AOP切面 — 自动记录每次爬取耗时和异常
 *
 * 切点: crawler 包下所有 Service 的 crawl() 方法
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class CrawlLogAspect {

    private final CrawlLogHelper crawlLogHelper;

    @Pointcut("execution(* com.stockmonitor.smsys.crawler.impl.Crawler*ServiceImpl.crawl(..))")
    public void crawlMethod() {}

    @Around("crawlMethod()")
    public Object aroundCrawl(ProceedingJoinPoint joinPoint) throws Throwable {
        String className = joinPoint.getTarget().getClass().getSimpleName();
        long start = System.currentTimeMillis();

        try {
            Object result = joinPoint.proceed();
            long cost = System.currentTimeMillis() - start;
            log.info("[AOP] {} 执行完成, 耗时{}ms, 结果={}", className, cost, result);
            return result;
        } catch (Throwable e) {
            long cost = System.currentTimeMillis() - start;
            log.error("[AOP] {} 执行异常, 耗时{}ms, error={}", className, cost, e.getMessage());
            throw e;
        }
    }
}
