package org.example.zhiku.mq.producer;

import jakarta.annotation.Resource;
import org.example.zhiku.DTO.DocMsgDTO;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class DocumentProducer {
    @Resource
    private RabbitTemplate rabbitTemplate;
    @Value("${zhiku.rabbitmq.document-exchange-name}")
    private String DOCUMENT_EXCHANGE_NAME;
    public void send(DocMsgDTO message){
        rabbitTemplate.convertAndSend(DOCUMENT_EXCHANGE_NAME, "", message);
    }
}
