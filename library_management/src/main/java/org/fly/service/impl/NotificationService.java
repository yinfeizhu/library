package org.fly.service.impl;

import org.fly.entity.BorrowRecord;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import java.util.List;

/**
 * WebSocket消息发布服务
 */
@Service
public class NotificationService {

    // SimpMessagingTemplate是Spring提供的STOMP消息发送工具
    private final SimpMessagingTemplate messagingTemplate;

    // 构造注入
    public NotificationService(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    /**
     * 向管理员主题发布通知
     * 主题：/topic/admin/borrowQueue（所有管理员客户端订阅借阅队列主题）
     */
    public void sendAdminBorrowQueue(List<BorrowRecord> borrowQueue) {
        // convertAndSend：将对象转换为JSON并发送到指定主题
        messagingTemplate.convertAndSend("/topic/admin/borrowQueue", borrowQueue);
    }

    /**
     * 向管理员主题发布通知
     * 主题：/topic/admin/returnQueue（所有管理员客户端订阅借阅队列主题）
     */
    public void sendAdminReturnQueue(List<BorrowRecord> returnQueue) {
        // convertAndSend：将对象转换为JSON并发送到指定主题
        messagingTemplate.convertAndSend("/topic/admin/returnQueue", returnQueue);
    }


}