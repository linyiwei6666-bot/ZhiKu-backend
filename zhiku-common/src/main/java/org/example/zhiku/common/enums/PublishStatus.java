package org.example.zhiku.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum PublishStatus {
    PENDING("PENDING"),   //已写入事件表，还没发出去，或上次发送失败，需要重试
    SENT("SENT"),         //已经收到 RabbitMQ 的发布确认
    FAILED("FAILED");     //超过最大重试次数，停止投递，需人工或补偿处理
    private final String status;
}
