package org.example.zhiku.worker.mq.recoverer;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.zhiku.common.dao.DocMapper;
import org.example.zhiku.common.enums.DocumentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.support.ListenerExecutionFailedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocumentFailureRecovererTest {

    @Mock private DocMapper docMapper;

    private DocumentFailureRecoverer recoverer;

    @BeforeEach
    void setUp() {
        recoverer = new DocumentFailureRecoverer(docMapper, new ObjectMapper());
        ReflectionTestUtils.setField(recoverer, "documentQueueName", "document.queue");
        ReflectionTestUtils.setField(recoverer, "chunkQueueName", "chunk.queue");
    }

    private Message message(String queue, String body) {
        MessageProperties props = new MessageProperties();
        props.setConsumerQueue(queue);
        return new Message(body.getBytes(StandardCharsets.UTF_8), props);
    }

    @Test
    void chunkQueue_retriesExhausted_marksProcessingDocumentFailed_andRejectsToDlq() {
        when(docMapper.markFailedIfProcessing(eq(8L), eq(DocumentStatus.FAILED.getCode()), any(), any()))
                .thenReturn(1);

        assertThrows(ListenerExecutionFailedException.class, () -> recoverer.recover(
                message("chunk.queue", "{\"documentId\":8,\"chunkIndex\":0,\"content\":\"hi\"}"),
                new RuntimeException("embedding failed")));

        verify(docMapper).markFailedIfProcessing(eq(8L), eq(DocumentStatus.FAILED.getCode()), any(), any());
    }

    @Test
    void documentQueue_retriesExhausted_marksProcessingDocumentFailed() {
        assertThrows(ListenerExecutionFailedException.class, () -> recoverer.recover(
                message("document.queue", "{\"eventId\":1,\"documentId\":9}"),
                new RuntimeException("parse failed")));

        verify(docMapper).markFailedIfProcessing(eq(9L), eq(DocumentStatus.FAILED.getCode()), any(), any());
    }

    @Test
    void deleteQueue_doesNotTouchDocumentStatus() {
        assertThrows(ListenerExecutionFailedException.class, () -> recoverer.recover(
                message("delete.queue", "{\"documentId\":10}"),
                new RuntimeException("delete failed")));

        verify(docMapper, never()).markFailedIfProcessing(anyLong(), any(), any(), any());
    }

    @Test
    void invalidBody_stillRejectsToDlq() {
        assertThrows(ListenerExecutionFailedException.class, () -> recoverer.recover(
                message("chunk.queue", "not-json"),
                new RuntimeException("bad")));

        verify(docMapper, never()).markFailedIfProcessing(anyLong(), any(), any(), any());
    }
}