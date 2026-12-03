package org.example.zhiku.mq.consumer;


import lombok.extern.slf4j.Slf4j;
import org.example.zhiku.DTO.DeleteMsgDTO;
import org.example.zhiku.common.enums.EventType;
import org.example.zhiku.common.exception.UnrecoverableException;
import org.example.zhiku.service.DocService;
import org.example.zhiku.service.KBaseService;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class DeleteConsumer {
    @Autowired
    private KBaseService kBaseService;
    @Autowired
    private DocService docService;

    @RabbitListener(queues = "${zhiku.rabbitmq.delete-queue-name}")
    public void receive(DeleteMsgDTO message){
        try {
            String eventType = message.getEventType();
            if (EventType.DOCUMENT_DELETE.getType().equals(eventType)) {
                if (message.getDocumentId() == null) {
                    log.error("DOCUMENT_DELETE 消息缺少 documentId, eventId={}", message.getEventId());
                    throw new AmqpRejectAndDontRequeueException("DOCUMENT_DELETE missing documentId");
                }
                docService.cleanupDoc(message.getDocumentId());
                return;
            }
            if (EventType.KNOWLEDGE_BASE_DELETE.getType().equals(eventType)
                    || (eventType == null && message.getKBaseId() != null)) {
                if (message.getKBaseId() == null) {
                    log.error("KNOWLEDGE_BASE_DELETE 消息缺少 kBaseId, eventId={}", message.getEventId());
                    throw new AmqpRejectAndDontRequeueException("KNOWLEDGE_BASE_DELETE missing kBaseId");
                }
                kBaseService.CleanupDeletedKBase(message.getKBaseId());
                return;
            }
            log.error("未知删除事件类型: {}", eventType);
            throw new AmqpRejectAndDontRequeueException("unknown delete eventType: " + eventType);
        } catch (AmqpRejectAndDontRequeueException e) {
            throw e;
        } catch (UnrecoverableException e) {
            log.error("删除消费遇到不可恢复错误，转入死信, eventId={}, type={}",
                    message.getEventId(), message.getEventType(), e);
            throw new AmqpRejectAndDontRequeueException("unrecoverable delete failure", e);
        }
    }
}
