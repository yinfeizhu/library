package org.fly.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * WebSocket推送的通知消息
 */
@Data
@AllArgsConstructor
public class NotificationMessage {
    private String title;       // 通知标题（如：新借阅申请）
    private String content;     // 通知内容（如：用户张三申请借阅《百年孤独》）
    private String type;        // 消息类型（如：borrow_apply，用于前端样式区分）
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime time; // 推送时间
}