package org.example.zhiku.mq.producer;

import jakarta.annotation.Resource;
import org.example.zhiku.common.DTO.DocMsgDTO;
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
public class DocumentProducer {
    @Resource
    private RabbitTemplate rabbitTemplate;
    @Value("${zhiku.rabbitmq.document-exchange-name}")
    private String DOCUMENT_EXCHANGE_NAME;
    public void send(DocMsgDTO message) throws ExecutionException, InterruptedException, TimeoutException {
        String confirmId = message.getEventId() != null
                ? String.valueOf(message.getEventId())
                : UUID.randomUUID().toString();
        CorrelationData correlationData = new CorrelationData(confirmId);
        rabbitTemplate.convertAndSend(DOCUMENT_EXCHANGE_NAME, "", message, correlationData);
        CorrelationData.Confirm confirm = correlationData.getFuture().get(3, TimeUnit.SECONDS);

        if (confirm == null || !confirm.ack()) {
            throw new BusinessException(ErrorCode.MQ_MESSAGE_SEND_FAILED);
        }
    }
}
