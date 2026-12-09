package org.example.zhiku.service.Impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.zhiku.common.enums.DocumentStatus;
import org.example.zhiku.common.enums.EventType;
import org.example.zhiku.common.enums.PublishStatus;
import org.example.zhiku.common.dao.DocMapper;
import org.example.zhiku.common.dao.KBaseMapper;
import org.example.zhiku.common.dao.OutboxMapper;
import org.example.zhiku.common.entity.Document;
import org.example.zhiku.common.entity.OutboxEvent;
import org.example.zhiku.service.ChunkService;
import org.example.zhiku.common.service.FileStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocServiceImplTest {

    @Mock private ChunkService chunkService;
    @Mock private DocMapper docMapper;
    @Mock private KBaseMapper kBaseMapper;
    @Mock private OutboxMapper outboxMapper;
    @Mock private PlatformTransactionManager transactionManager;
    @Mock private FileStorageService fileStorageService;

    @InjectMocks
    private DocServiceImpl docService;

    //配置
    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(docService, "maxFileSize", 52428800L);
        ReflectionTestUtils.setField(docService, "objectMapper", new ObjectMapper());
        org.mockito.Mockito.lenient().when(transactionManager.getTransaction(any(TransactionDefinition.class)))
                .thenReturn(new SimpleTransactionStatus());
    }

    @Test
    void delDocService_marksDeletingAndWritesOutbox() {
        //创建测试数据
        Document document = Document.builder()
                .id(11L)
                .userId(1L)
                .knowledgeBaseId(2L)
                .status(DocumentStatus.COMPLETED.getCode())
                .build();
        //打桩
        when(docMapper.selectByIdAndUserId(11L, 1L)).thenReturn(document);
        when(docMapper.markDeletingIfActive(eq(11L), eq(1L), eq(DocumentStatus.DELETING.getCode()), any()))
                .thenReturn(1);
        //测试
        assertTrue(docService.DelDocService(1L, 11L));

        //检查副作用
        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxMapper).insert(captor.capture());
        OutboxEvent event = captor.getValue();
        assertEquals(EventType.DOCUMENT_DELETE.getType(), event.getEventType());
        assertEquals(11L, event.getBusinessId());
        assertEquals(PublishStatus.PENDING.getStatus(), event.getPublishStatus());
        verify(chunkService, never()).delChunkByDocIdService(anyLong());
    }

    @Test
    void delDocService_alreadyDeleting_isIdempotent() {
        Document document = Document.builder()
                .id(11L)
                .userId(1L)
                .status(DocumentStatus.DELETING.getCode())
                .build();
        when(docMapper.selectByIdAndUserId(11L, 1L)).thenReturn(document);

        assertTrue(docService.DelDocService(1L, 11L));
        verify(outboxMapper, never()).insert(any(OutboxEvent.class));
        verify(docMapper, never()).markDeletingIfActive(anyLong(), anyLong(), any(), any());
    }
}
