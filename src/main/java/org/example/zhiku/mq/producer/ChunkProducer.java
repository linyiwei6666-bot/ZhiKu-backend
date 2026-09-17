package org.example.zhiku.mq.producer;

import jakarta.annotation.Resource;
import org.example.zhiku.DTO.ChunkMsgDTO;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ChunkProducer {
    @Resource
    private RabbitTemplate rabbitTemplate;
    @Value("${zhiku.rabbitmq.chunk-exchange-name}")
    private String CHUNK_EXCHANGE_NAME;
    public void send(ChunkMsgDTO chunkMsgDTO){
        rabbitTemplate.convertAndSend(CHUNK_EXCHANGE_NAME, "", chunkMsgDTO);
    }
}
