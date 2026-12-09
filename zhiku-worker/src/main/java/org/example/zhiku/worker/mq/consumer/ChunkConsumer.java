package org.example.zhiku.worker.mq.consumer;

import lombok.extern.slf4j.Slf4j;
import org.example.zhiku.common.DTO.ChunkMsgDTO;
import org.example.zhiku.worker.service.ChunkService;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class ChunkConsumer {
    @Autowired
    private ChunkService chunkService;
    @RabbitListener(queues = "${zhiku.rabbitmq.chunk-queue-name}")
    public void receive(ChunkMsgDTO chunkMsgDTO){
        try {
            chunkService.creChunkService(chunkMsgDTO);
        } catch (IllegalArgumentException e) {
            // 业务性、不可恢复的错误：记录日志，不再重试
            log.error("跳过无效消息: {}", chunkMsgDTO, e);
            // 不要再往外抛，让它正常 ack 掉，避免 requeue
            throw new AmqpRejectAndDontRequeueException("invalid message, drop it", e);
        } catch (Exception e) {
            // 其他异常（比如数据库连接超时）可以考虑重新抛出走重试/DLQ逻辑
            throw e;
        }
    }
}
