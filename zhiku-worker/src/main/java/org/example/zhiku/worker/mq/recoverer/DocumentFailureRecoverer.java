package org.example.zhiku.worker.mq.recoverer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.example.zhiku.common.dao.DocMapper;
import org.example.zhiku.common.enums.DocumentStatus;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 监听器重试耗尽后的兜底处理（Spring Boot 4.1 会把容器中的 MessageRecoverer Bean 装进监听器重试拦截器）。
 * document.queue / chunk.queue 的消息最终失败时，把仍在处理中的文档标为 FAILED，再按默认行为拒绝消息转入死信队列。
 * delete.queue 不处理文档状态。
 */
@Slf4j
@Component
public class DocumentFailureRecoverer implements MessageRecoverer {

    private static final String FAILURE_MESSAGE = "文档处理多次重试仍失败，已转入死信队列";

    private final DocMapper docMapper;
    private final ObjectMapper objectMapper;
    private final RejectAndDontRequeueRecoverer delegate = new RejectAndDontRequeueRecoverer();

    @Value("${zhiku.rabbitmq.document-queue-name}")
    private String documentQueueName;
    @Value("${zhiku.rabbitmq.chunk-queue-name}")
    private String chunkQueueName;

    public DocumentFailureRecoverer(DocMapper docMapper, ObjectMapper objectMapper) {
        this.docMapper = docMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    public void recover(Message message, Throwable cause) {
        try {
            markDocumentFailed(message, cause);
        } catch (Exception e) {
            log.error("重试耗尽后标记文档 FAILED 失败", e);
        }
        // 保持原有行为：拒绝且不重新入队，由死信交换机转入 DLQ
        delegate.recover(message, cause);
    }

    private void markDocumentFailed(Message message, Throwable cause) throws Exception {
        if (message == null || message.getMessageProperties() == null) {
            return;
        }
        String queue = message.getMessageProperties().getConsumerQueue();
        if (!documentQueueName.equals(queue) && !chunkQueueName.equals(queue)) {
            return;
        }
        JsonNode root = objectMapper.readTree(message.getBody());
        JsonNode documentIdNode = root == null ? null : root.get("documentId");
        if (documentIdNode == null || !documentIdNode.canConvertToLong() || documentIdNode.isNull()) {
            log.warn("重试耗尽的消息没有 documentId，跳过标记 FAILED, queue={}", queue);
            return;
        }
        Long documentId = documentIdNode.asLong();
        int rows = docMapper.markFailedIfProcessing(
                documentId, DocumentStatus.FAILED.getCode(), FAILURE_MESSAGE, LocalDateTime.now());
        if (rows > 0) {
            log.error("消息重试耗尽，文档已标记 FAILED, queue={}, documentId={}", queue, documentId, cause);
        } else {
            log.warn("消息重试耗尽，但文档不在处理中（可能已删除或已完成），不改状态, queue={}, documentId={}",
                    queue, documentId);
        }
    }
}