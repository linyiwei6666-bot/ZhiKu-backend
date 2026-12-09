package org.example.zhiku.worker.mq.producter;

import jakarta.annotation.Resource;
import org.example.zhiku.common.DTO.ChunkMsgDTO;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.exception.BusinessException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
public class ChunkProducer {
    @Resource
    private RabbitTemplate rabbitTemplate;
    @Value("${zhiku.rabbitmq.chunk-exchange-name}")
    private String CHUNK_EXCHANGE_NAME;
    public void send(ChunkMsgDTO chunkMsgDTO){
        // 发送后等待 broker 的 publisher confirm，确认失败则抛出让解析消息重试，避免文档一直停在 EMBEDDING 且缺切片
        CorrelationData correlationData = new CorrelationData(UUID.randomUUID().toString());
        rabbitTemplate.convertAndSend(CHUNK_EXCHANGE_NAME, "", chunkMsgDTO, correlationData);
        CorrelationData.Confirm confirm;
        try {
            confirm = correlationData.getFuture().get(3, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.MQ_MESSAGE_SEND_FAILED);
        } catch (ExecutionException | TimeoutException e) {
            throw new BusinessException(ErrorCode.MQ_MESSAGE_SEND_FAILED);
        }

        if (confirm == null || !confirm.ack()) {
            throw new BusinessException(ErrorCode.MQ_MESSAGE_SEND_FAILED);
        }
        // mandatory=true 时，消息到达交换机但没有路由到队列会被退回
        if (correlationData.getReturned() != null) {
            throw new BusinessException(ErrorCode.MQ_MESSAGE_SEND_FAILED);
        }
    }
}