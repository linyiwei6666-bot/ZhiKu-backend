package org.example.zhiku.worker.mq.producter;

import org.example.zhiku.common.DTO.ChunkMsgDTO;
import org.example.zhiku.common.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;

@ExtendWith(MockitoExtension.class)
class ChunkProducerTest {

    @Mock private RabbitTemplate rabbitTemplate;

    private ChunkProducer chunkProducer;

    @BeforeEach
    void setUp() {
        chunkProducer = new ChunkProducer();
        ReflectionTestUtils.setField(chunkProducer, "rabbitTemplate", rabbitTemplate);
        ReflectionTestUtils.setField(chunkProducer, "CHUNK_EXCHANGE_NAME", "chunk.exchange");
    }

    private void stubConfirm(boolean ack) {
        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(3);
            correlationData.getFuture().complete(new CorrelationData.Confirm(ack, ack ? null : "nack"));
            return null;
        }).when(rabbitTemplate).convertAndSend(eq("chunk.exchange"), eq(""), any(ChunkMsgDTO.class), any(CorrelationData.class));
    }

    @Test
    void send_brokerAck_succeeds() {
        stubConfirm(true);
        assertDoesNotThrow(() -> chunkProducer.send(ChunkMsgDTO.builder().documentId(1L).chunkIndex(0).build()));
    }

    @Test
    void send_brokerNack_throwsSendFailed() {
        stubConfirm(false);
        assertThrows(BusinessException.class,
                () -> chunkProducer.send(ChunkMsgDTO.builder().documentId(1L).chunkIndex(0).build()));
    }
}