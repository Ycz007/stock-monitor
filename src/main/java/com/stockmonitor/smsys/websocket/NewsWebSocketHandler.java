package com.stockmonitor.smsys.websocket;

import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 证券快讯 WebSocket 处理器
 *
 * 连接地址: ws://localhost:8080/ws/news
 * 消息格式: {"type":"news","data":{...}}  — 新快讯推送
 *           {"type":"ping"}              — 心跳请求
 */
@Slf4j
@Component
public class NewsWebSocketHandler extends TextWebSocketHandler {

    /** 所有在线会话 */
    private static final Map<String, WebSocketSession> SESSIONS = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        SESSIONS.put(session.getId(), session);
        log.info("[WebSocket] 客户端连接: id={}, 当前在线={}", session.getId(), SESSIONS.size());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        String payload = message.getPayload();
        if ("ping".equals(payload)) {
            try {
                session.sendMessage(new TextMessage("{\"type\":\"pong\"}"));
            } catch (IOException ignored) { }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        SESSIONS.remove(session.getId());
        log.info("[WebSocket] 客户端断开: id={}, 当前在线={}", session.getId(), SESSIONS.size());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        SESSIONS.remove(session.getId());
        log.error("[WebSocket] 传输异常: id={}", session.getId(), exception);
    }

    /**
     * 向所有客户端广播消息
     */
    public int broadcast(String json) {
        int count = 0;
        TextMessage msg = new TextMessage(json);
        for (WebSocketSession session : SESSIONS.values()) {
            if (session.isOpen()) {
                try {
                    synchronized (session) {
                        session.sendMessage(msg);
                    }
                    count++;
                } catch (IOException e) {
                    log.debug("[WebSocket] 发送失败: id={}", session.getId());
                    SESSIONS.remove(session.getId());
                }
            }
        }
        return count;
    }

    /**
     * 广播新快讯消息
     */
    public int broadcastNews(Object newsItem) {
        Map<String, Object> msg = new HashMap<>();
        msg.put("type", "news");
        msg.put("data", newsItem);
        String json = JSONUtil.toJsonStr(msg);
        return broadcast(json);
    }

    public int getOnlineCount() {
        return SESSIONS.size();
    }
}
