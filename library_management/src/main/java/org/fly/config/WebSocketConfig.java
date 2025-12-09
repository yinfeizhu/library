package org.fly.config;

import org.fly.common.interceptor.StompAuthInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker // 启用WebSocket消息代理
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    // 配置消息代理
    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // 1. 启用内存消息代理，前缀为/topic的消息会被代理转发（发布/订阅模式）
        config.enableSimpleBroker("/topic")
                .setHeartbeatValue(new long[]{30000, 30000})// 心跳间隔
                .setTaskScheduler(heartBeatScheduler());// 心跳任务调度器
        // 2. 客户端发送消息到服务器的前缀（可选，用于区分应用内消息）
        config.setApplicationDestinationPrefixes("/app");
    }

    //  注册STOMP端点
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // 3. 注册WebSocket端点，客户端通过 ws://localhost:8080/ws 连接
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*") // 允许跨域（生产环境建议限制域名）
                .withSockJS(); // 启用SockJS降级方案（兼容旧浏览器）
    }

    // 注册 STOMP 消息拦截器（核心：用于认证）
    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new StompAuthInterceptor());
    }

    // 创建心跳用的TaskScheduler
    @Bean
    public TaskScheduler heartBeatScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);// 线程池大小
        scheduler.setThreadNamePrefix("ws-heartbeat-");// 线程名称前缀
        scheduler.initialize();// 初始化
        return scheduler;// 返回
    }

}