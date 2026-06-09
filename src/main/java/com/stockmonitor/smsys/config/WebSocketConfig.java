package com.stockmonitor.smsys.config;

import com.stockmonitor.smsys.websocket.NewsWebSocketHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * WebSocket 配置 - 证券快讯增量推送
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final NewsWebSocketHandler newsHandler;

    public WebSocketConfig(NewsWebSocketHandler newsHandler) {
        this.newsHandler = newsHandler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(newsHandler, "/ws/news")
                .setAllowedOriginPatterns("*");
    }
}
