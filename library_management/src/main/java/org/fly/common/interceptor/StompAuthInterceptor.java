package org.fly.common.interceptor;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.fly.utils.JwtUtils;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class StompAuthInterceptor implements ChannelInterceptor {


    @Override
    public Message<?> preSend(@NonNull Message<?> message,@NonNull MessageChannel channel) {
        // 1. 解析 STOMP 消息头
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        
        // 2. 仅处理 CONNECT 帧，判断websocket类型是否为连接，只在连接建立时认证解析token
        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            // 3. 从 STOMP 头部获取 token
            String token = accessor.getFirstNativeHeader("token");
            if (token == null || token.isEmpty()) {
                throw new IllegalArgumentException("未提供认证 token");
            }
            try {
                // 4. 验证并解析 token
                Claims claims = JwtUtils.parseToken(token);
                String userName = claims.getSubject();
                log.info("WebSocket 认证成功{}：", userName);
            } catch (JwtException e) {
                throw new IllegalArgumentException("无效的 token：" + e.getMessage());
            }
        }
        return message;
    }
}