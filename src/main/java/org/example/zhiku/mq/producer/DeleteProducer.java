package org.example.zhiku.mq.producer;

import jakarta.annotation.Resource;
import org.example.zhiku.DTO.DeleteMsgDTO;
import org.example.zhiku.DTO.DocMsgDTO;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.exception.BusinessException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
public class DeleteProducer {
    @Resource
    private RabbitTemplate rabbitTemplate;
    @Value("${zhiku.rabbitmq.delete-exchange-name}")
    private String DELETE_EXCHANGE_NAME;
    public void send(DeleteMsgDTO message) throws ExecutionException, InterruptedException, TimeoutException {
        CorrelationData correlationData = new CorrelationData(String.valueOf(message.getEventId()));
        rabbitTemplate.convertAndSend(DELETE_EXCHANGE_NAME, "", message, correlationData);
        CorrelationData.Confirm confirm = correlationData.getFuture().get(3, TimeUnit.SECONDS);

        //rabbitTemplate.convertAndSend(DELETE_EXCHANGE_NAME, "", message);

        if (confirm == null || !confirm.ack()) {
            // 当成失败，增加重试次数并推迟 nextRetryAt
            throw new BusinessException(ErrorCode.MQ_MESSAGE_SEND_FAILED);
        }
    }
}
