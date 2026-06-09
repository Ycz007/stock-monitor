package com.stockmonitor.smsys.websocket;

import com.stockmonitor.smsys.entity.TSecurityNews;
import com.stockmonitor.smsys.mapper.TSecurityNewsMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 证券快讯推送服务
 *
 * 原理: 基于 t_security_news 表 id 自增特性，
 *       记录上一次推送的最大 id，定时/爬取后查询 id > lastMaxId 的新记录并推送。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NewsPushService {

    private final TSecurityNewsMapper securityNewsMapper;
    private final NewsWebSocketHandler webSocketHandler;

    /** 已推送的最大ID（应用重启后首次推送最近10条） */
    private final AtomicLong lastPushedMaxId = new AtomicLong(0);

    /**
     * 检查并推送新快讯。爬虫每次入库后调用此方法。
     *
     * @return 本次推送条数
     */
    public int checkAndPush() {
        int onlineCount = webSocketHandler.getOnlineCount();
        if (onlineCount == 0) {
            // 无在线客户端时仅更新游标，避免重复推送
            TSecurityNews latest = selectLatest();
            if (latest != null) lastPushedMaxId.set(latest.getId());
            return 0;
        }

        long sinceId = lastPushedMaxId.get();
        if (sinceId == 0) {
            // 首次连接：推送最近10条，不标记为"新消息"
            TSecurityNews latest = selectLatest();
            if (latest != null) {
                lastPushedMaxId.set(latest.getId());
            }
            return 0;
        }

        // 查询大于上次推送ID的新记录
        LambdaQueryWrapper<TSecurityNews> wrapper = new LambdaQueryWrapper<>();
        wrapper.gt(TSecurityNews::getId, sinceId)
               .orderByAsc(TSecurityNews::getId);
        List<TSecurityNews> newItems = securityNewsMapper.selectList(wrapper);

        if (newItems.isEmpty()) return 0;

        int count = 0;
        long newMaxId = sinceId;
        for (TSecurityNews news : newItems) {
            int sent = webSocketHandler.broadcastNews(news);
            count += sent;
            newMaxId = Math.max(newMaxId, news.getId());
        }
        lastPushedMaxId.set(newMaxId);
        log.info("[NewsPush] 推送 {} 条新快讯到 {} 个在线客户端", newItems.size(), onlineCount);
        return count;
    }

    private TSecurityNews selectLatest() {
        LambdaQueryWrapper<TSecurityNews> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(TSecurityNews::getId).last("LIMIT 1");
        return securityNewsMapper.selectOne(wrapper);
    }
}
