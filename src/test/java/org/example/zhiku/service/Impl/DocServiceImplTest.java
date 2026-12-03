package org.example.zhiku.service.Impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.zhiku.DTO.DocMsgDTO;
import org.example.zhiku.common.enums.DocumentStatus;
import org.example.zhiku.common.enums.EventType;
import org.example.zhiku.common.enums.PublishStatus;
import org.example.zhiku.dao.DocMapper;
import org.example.zhiku.dao.KBaseMapper;
import org.example.zhiku.dao.OutboxMapper;
import org.example.zhiku.entity.Document;
import org.example.zhiku.entity.OutboxEvent;
import org.example.zhiku.mq.producer.ChunkProducer;
import org.example.zhiku.service.ChunkService;
import org.example.zhiku.utils.FileUtil;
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

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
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
    @Mock private FileUtil fileUtil;
    @Mock private ChunkProducer chunkProducer;
    @Mock private PlatformTransactionManager transactionManager;

    @InjectMocks
    private DocServiceImpl docService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(docService, "CHUNK_SIZE", 600);
        ReflectionTestUtils.setField(docService, "OVERLAP", 80);
        ReflectionTestUtils.setField(docService, "maxFileSize", 52428800L);
        ReflectionTestUtils.setField(docService, "objectMapper", new ObjectMapper());
        org.mockito.Mockito.lenient().when(transactionManager.getTransaction(any(TransactionDefinition.class)))
                .thenReturn(new SimpleTransactionStatus());
    }

    @Test
    void delDocService_marksDeletingAndWritesOutbox() {
        Document document = Document.builder()
                .id(11L)
                .userId(1L)
                .knowledgeBaseId(2L)
                .status(DocumentStatus.COMPLETED.getCode())
                .build();
        when(docMapper.selectByIdAndUserId(11L, 1L)).thenReturn(document);
        when(docMapper.markDeletingIfActive(eq(11L), eq(1L), eq(DocumentStatus.DELETING.getCode()), any()))
                .thenReturn(1);

        assertTrue(docService.DelDocService(1L, 11L));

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

    @Test
    void toChunkService_emptyText_marksFailedAndDoesNotThrow() throws Exception {
        Path temp = Files.createTempFile("zhiku-empty", ".txt");
        Files.writeString(temp, "   ");
        try {
            Document document = Document.builder()
                    .id(21L)
                    .knowledgeBaseId(2L)
                    .fileType("txt")
                    .ossUrl(temp.toString())
                    .status(DocumentStatus.PENDING.getCode())
                    .build();
            when(docMapper.selectById(21L)).thenReturn(document);
            when(fileUtil.readTxt(any())).thenReturn("   ");

            assertDoesNotThrow(() -> docService.ToChunkService(DocMsgDTO.builder()
                    .documentId(21L)
                    .kBaseId(2L)
                    .fileType("txt")
                    .filePath(temp.toString())
                    .build()));

            ArgumentCaptor<Document> captor = ArgumentCaptor.forClass(Document.class);
            verify(docMapper, org.mockito.Mockito.atLeastOnce()).updateById(captor.capture());
            Document updated = captor.getAllValues().get(captor.getAllValues().size() - 1);
            assertEquals(DocumentStatus.FAILED.getCode(), updated.getStatus());
            verify(chunkProducer, never()).send(any());
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    @Test
    void toChunkService_missingFile_marksFailedAndDoesNotThrow() {
        Document document = Document.builder()
                .id(22L)
                .fileType("txt")
                .ossUrl("C:\\not-exists\\missing.txt")
                .status(DocumentStatus.PENDING.getCode())
                .build();
        when(docMapper.selectById(22L)).thenReturn(document);

        assertDoesNotThrow(() -> docService.ToChunkService(DocMsgDTO.builder()
                .documentId(22L)
                .fileType("txt")
                .filePath("C:\\not-exists\\missing.txt")
                .build()));

        ArgumentCaptor<Document> captor = ArgumentCaptor.forClass(Document.class);
        verify(docMapper, org.mockito.Mockito.atLeastOnce()).updateById(captor.capture());
        assertEquals(DocumentStatus.FAILED.getCode(), captor.getValue().getStatus());
    }

    @Test
    void toChunkService_scannedPdf_marksFailedAndDoesNotSendChunks() throws Exception {
        Path temp = Files.createTempFile("zhiku-scan", ".pdf");
        Files.writeString(temp, "placeholder");
        try {
            // 模拟实测：231 页、约 44.5MB 的扫描 PDF，只抽出 527 字符、58 个非空白字
            String sparseText = "A".repeat(58) + " ".repeat(469);
            Document document = Document.builder()
                    .id(24L)
                    .knowledgeBaseId(2L)
                    .fileType("pdf")
                    .fileSize(44_500_000L)
                    .ossUrl(temp.toString())
                    .status(DocumentStatus.PENDING.getCode())
                    .build();
            when(docMapper.selectById(24L)).thenReturn(document);
            when(fileUtil.extractPdf(any())).thenReturn(new FileUtil.PdfExtractResult(sparseText, 231));

            assertDoesNotThrow(() -> docService.ToChunkService(DocMsgDTO.builder()
                    .documentId(24L)
                    .kBaseId(2L)
                    .fileType("pdf")
                    .filePath(temp.toString())
                    .build()));

            ArgumentCaptor<Document> captor = ArgumentCaptor.forClass(Document.class);
            verify(docMapper, org.mockito.Mockito.atLeastOnce()).updateById(captor.capture());
            Document updated = captor.getAllValues().get(captor.getAllValues().size() - 1);
            assertEquals(DocumentStatus.FAILED.getCode(), updated.getStatus());
            assertEquals(
                    "该文件可能是扫描件或图片型 PDF，当前只读取文字层、未做 OCR，几乎未抽出正文。请先转成可复制文字的 PDF，或 OCR 后再上传。",
                    updated.getErrorMessage());
            verify(chunkProducer, never()).send(any());
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    @Test
    void toChunkService_normalPdf_stillSendsChunks() throws Exception {
        Path temp = Files.createTempFile("zhiku-text-pdf", ".pdf");
        Files.writeString(temp, "placeholder");
        try {
            String body = "这是可复制文字的正文内容，用于验证正常 PDF 仍会进入切分。".repeat(20);
            Document document = Document.builder()
                    .id(25L)
                    .knowledgeBaseId(2L)
                    .fileType("pdf")
                    .fileSize(120_000L)
                    .ossUrl(temp.toString())
                    .status(DocumentStatus.PENDING.getCode())
                    .build();
            when(docMapper.selectById(25L)).thenReturn(document);
            when(fileUtil.extractPdf(any())).thenReturn(new FileUtil.PdfExtractResult(body, 8));

            assertDoesNotThrow(() -> docService.ToChunkService(DocMsgDTO.builder()
                    .documentId(25L)
                    .kBaseId(2L)
                    .fileType("pdf")
                    .filePath(temp.toString())
                    .build()));

            verify(chunkProducer, org.mockito.Mockito.atLeastOnce()).send(any());
            ArgumentCaptor<Document> captor = ArgumentCaptor.forClass(Document.class);
            verify(docMapper, org.mockito.Mockito.atLeastOnce()).updateById(captor.capture());
            boolean markedFailed = captor.getAllValues().stream()
                    .anyMatch(item -> DocumentStatus.FAILED.getCode().equals(item.getStatus()));
            org.junit.jupiter.api.Assertions.assertFalse(markedFailed);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    @Test
    void toChunkService_deletingDocument_skips() {
        Document document = Document.builder()
                .id(23L)
                .status(DocumentStatus.DELETING.getCode())
                .build();
        when(docMapper.selectById(23L)).thenReturn(document);

        assertTrue(docService.ToChunkService(DocMsgDTO.builder().documentId(23L).build()));
        verify(docMapper, never()).updateById(any(Document.class));
    }
}
