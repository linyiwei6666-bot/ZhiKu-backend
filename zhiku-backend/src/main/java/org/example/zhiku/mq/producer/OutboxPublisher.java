package org.example.zhiku.mq.producer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.example.zhiku.DTO.DeleteMsgDTO;
import org.example.zhiku.common.DTO.DocMsgDTO;
import org.example.zhiku.common.enums.EventType;
import org.example.zhiku.common.enums.PublishStatus;
import org.example.zhiku.common.dao.OutboxMapper;
import org.example.zhiku.common.entity.OutboxEvent;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
public class OutboxPublisher {
    @Autowired
    private OutboxMapper outboxMapper;

    @Autowired
    private DeleteProducer deleteProducer;

    @Autowired
    private DocumentProducer documentProducer;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RedissonClient redissonClient;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Value("${zhiku.outbox.max-retry:8}")
    private int maxRetry;

    @Value("${zhiku.outbox.batch-size:20}")
    private int batchSize;

    private static final String PUBLISH_LOCK = "zhiku:outbox:publisher";

    @Scheduled(fixedDelay = 2000)
    public void publishPendingEvents() {
        RLock lock = redissonClient.getLock(PUBLISH_LOCK);
        try {
            if (!lock.tryLock()) {
                return;
            }
            try {
                //开启事务
                TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
                transactionTemplate.executeWithoutResult(status -> publishLockedBatch());
            } finally {
                if (lock.isHeldByCurrentThread()) {
                    lock.unlock();
                }
            }
        } catch (Exception e) {
            log.error("outbox 投递任务失败", e);
        }
    }

    //取出事件
    private void publishLockedBatch() {
        List<OutboxEvent> outboxEventList = outboxMapper.selectByPubStatusAndTime(LocalDateTime.now(), batchSize);
        if (outboxEventList == null || outboxEventList.isEmpty()) {
            return;
        }
        outboxEventList.forEach(this::publishOne);
    }

    //处理单条事件
    private void publishOne(OutboxEvent event) {
        try {
            routeAndSend(event);
            outboxMapper.updateById(OutboxEvent.builder()
                    .eventId(event.getEventId())
                    .publishStatus(PublishStatus.SENT.getStatus())
                    .updatedAt(LocalDateTime.now())
                    .build());
        } catch (Exception e) {
            int nextRetry = (event.getPublishRetryCount() == null ? 0 : event.getPublishRetryCount()) + 1;
            OutboxEvent.OutboxEventBuilder update = OutboxEvent.builder()
                    .eventId(event.getEventId())
                    .publishRetryCount(nextRetry)
                    .updatedAt(LocalDateTime.now());
            if (nextRetry >= maxRetry) {
                update.publishStatus(PublishStatus.FAILED.getStatus());
                log.error("outbox 事件超过最大重试次数，标记 FAILED, eventId={}, type={}",
                        event.getEventId(), event.getEventType(), e);
            } else {
                long delaySeconds = Math.min(300, 5L * (1L << Math.min(nextRetry - 1, 6)));
                update.nextRetryAt(LocalDateTime.now().plusSeconds(delaySeconds));
                log.warn("outbox 投递失败，将在 {} 秒后重试, eventId={}, retry={}",
                        delaySeconds, event.getEventId(), nextRetry, e);
            }
            outboxMapper.updateById(update.build());
        }
    }

    //发送事件
    private void routeAndSend(OutboxEvent event) throws Exception {
        String type = event.getEventType();
        if (EventType.DOCUMENT_PARSE.getType().equals(type)) {
            DocMsgDTO message = readParsePayload(event);
            documentProducer.send(message);
            return;
        }
        if (EventType.DOCUMENT_DELETE.getType().equals(type)
                || EventType.KNOWLEDGE_BASE_DELETE.getType().equals(type)) {
            deleteProducer.send(DeleteMsgDTO.builder()
                    .eventId(event.getEventId())
                    .eventType(type)
                    .kBaseId(EventType.KNOWLEDGE_BASE_DELETE.getType().equals(type) ? event.getBusinessId() : null)
                    .documentId(EventType.DOCUMENT_DELETE.getType().equals(type) ? event.getBusinessId() : null)
                    .build());
            return;
        }
        throw new IllegalStateException("未知的 outbox 事件类型: " + type);
    }

    //反序列化
    private DocMsgDTO readParsePayload(OutboxEvent event) throws JsonProcessingException {
        DocMsgDTO message;
        if (event.getPayload() != null && !event.getPayload().isBlank()) {
            message = objectMapper.readValue(event.getPayload(), DocMsgDTO.class);
        } else {
            message = new DocMsgDTO();
        }
        if (message.getDocumentId() == null) {
            message.setDocumentId(event.getBusinessId());
        }
        message.setEventId(event.getEventId());
        message.setEventType(EventType.DOCUMENT_PARSE.getType());
        return message;
    }
}
