package org.example.zhiku.mq.consumer;


import lombok.extern.slf4j.Slf4j;
import org.example.zhiku.DTO.DocMsgDTO;
import org.example.zhiku.common.exception.UnrecoverableException;
import org.example.zhiku.service.DocService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class DocumentConsumer {
    @Autowired
    private DocService docService;
    @RabbitListener(queues = "${zhiku.rabbitmq.document-queue-name}")
    public void receive(DocMsgDTO message){
        try {
            docService.ToChunkService(message);
        } catch (UnrecoverableException e) {
            // 不可恢复错误已在服务内标记 FAILED，这里正常确认，避免重新入队把状态改回 PARSING
            log.error("文档解析不可恢复失败，已确认消息, documentId={}", message.getDocumentId(), e);
        }
    }
}
