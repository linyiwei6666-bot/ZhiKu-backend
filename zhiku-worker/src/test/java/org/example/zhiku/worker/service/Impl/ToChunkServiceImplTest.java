package org.example.zhiku.worker.service.Impl;

import org.example.zhiku.common.DTO.DocMsgDTO;
import org.example.zhiku.common.enums.DocumentStatus;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.exception.BusinessException;
import org.example.zhiku.common.dao.DocMapper;
import org.example.zhiku.common.entity.Document;
import org.example.zhiku.worker.mq.producter.ChunkProducer;
import org.example.zhiku.common.service.FileStorageService;
import org.example.zhiku.common.utils.FileUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ToChunkServiceImplTest {

    @Mock private DocMapper docMapper;
    @Mock private FileUtil fileUtil;
    @Mock private ChunkProducer chunkProducer;
    @Mock private FileStorageService fileStorageService;

    @InjectMocks
    private ToChunkServiceImpl toChunkService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(toChunkService, "CHUNK_SIZE", 600);
        ReflectionTestUtils.setField(toChunkService, "OVERLAP", 80);
        // 默认文档未被删除：条件更新命中 1 行
        lenient().when(docMapper.updateStatusIfNotDeleting(anyLong(), any(), any())).thenReturn(1);
        lenient().when(docMapper.updateEmbeddingIfNotDeleting(anyLong(), any(), any(), any())).thenReturn(1);
    }

    @Test
    void toChunkService_emptyText_marksFailedAndDoesNotThrow() throws Exception {
        String objectKey = "upload/1/2/empty.txt";
        Document document = Document.builder()
                .id(21L)
                .knowledgeBaseId(2L)
                .fileType("txt")
                .ossUrl(objectKey)
                .status(DocumentStatus.PENDING.getCode())
                .build();
        when(docMapper.selectById(21L)).thenReturn(document);
        when(fileStorageService.open(any())).thenReturn(new ByteArrayInputStream(new byte[0]));
        when(fileUtil.readTxt(any())).thenReturn("   ");

        assertDoesNotThrow(() -> toChunkService.toChunk(DocMsgDTO.builder()
                .documentId(21L)
                .kBaseId(2L)
                .fileType("txt")
                .filePath(objectKey)
                .build()));

        verify(docMapper).markFailedIfProcessing(
                eq(21L), eq(DocumentStatus.FAILED.getCode()), eq("文档内容为空"), any());
        verify(docMapper, never()).updateById(any(Document.class));
        verify(chunkProducer, never()).send(any());
    }

    @Test
    void toChunkService_missingFile_marksFailedAndDoesNotThrow() {
        String objectKey = "upload/1/2/missing.txt";
        Document document = Document.builder()
                .id(22L)
                .fileType("txt")
                .ossUrl(objectKey)
                .status(DocumentStatus.PENDING.getCode())
                .build();
        when(docMapper.selectById(22L)).thenReturn(document);
        when(fileStorageService.open(objectKey))
                .thenThrow(new BusinessException(ErrorCode.STORAGE_FILE_NOT_FOUND));

        assertDoesNotThrow(() -> toChunkService.toChunk(DocMsgDTO.builder()
                .documentId(22L)
                .fileType("txt")
                .filePath(objectKey)
                .build()));

        verify(docMapper).markFailedIfProcessing(
                eq(22L), eq(DocumentStatus.FAILED.getCode()), eq("文件不存在"), any());
        verify(docMapper, never()).updateById(any(Document.class));
    }

    @Test
    void toChunkService_scannedPdf_marksFailedAndDoesNotSendChunks() throws Exception {
        String objectKey = "upload/1/2/scanned.pdf";
        // 模拟实测：231 页、约 44.5MB 的扫描 PDF，只抽出 527 字符、58 个非空白字
        String sparseText = "A".repeat(58) + " ".repeat(469);
        Document document = Document.builder()
                .id(24L)
                .knowledgeBaseId(2L)
                .fileType("pdf")
                .fileSize(44_500_000L)
                .ossUrl(objectKey)
                .status(DocumentStatus.PENDING.getCode())
                .build();
        when(docMapper.selectById(24L)).thenReturn(document);
        when(fileStorageService.open(any())).thenReturn(new ByteArrayInputStream(new byte[0]));
        when(fileUtil.extractPdf(any())).thenReturn(new FileUtil.PdfExtractResult(sparseText, 231));

        assertDoesNotThrow(() -> toChunkService.toChunk(DocMsgDTO.builder()
                .documentId(24L)
                .kBaseId(2L)
                .fileType("pdf")
                .filePath(objectKey)
                .build()));

        verify(docMapper).markFailedIfProcessing(
                eq(24L),
                eq(DocumentStatus.FAILED.getCode()),
                eq("该文件可能是扫描件或图片型 PDF，当前只读取文字层、未做 OCR，几乎未抽出正文。请先转成可复制文字的 PDF，或 OCR 后再上传。"),
                any());
        verify(docMapper, never()).updateById(any(Document.class));
        verify(chunkProducer, never()).send(any());
    }

    @Test
    void toChunkService_normalPdf_stillSendsChunks() throws Exception {
        String objectKey = "upload/1/2/normal.pdf";
        String body = "这是可复制文字的正文内容，用于验证正常 PDF 仍会进入切分。".repeat(20);
        Document document = Document.builder()
                .id(25L)
                .knowledgeBaseId(2L)
                .fileType("pdf")
                .fileSize(120_000L)
                .ossUrl(objectKey)
                .status(DocumentStatus.PENDING.getCode())
                .build();
        when(docMapper.selectById(25L)).thenReturn(document);
        when(fileStorageService.open(any())).thenReturn(new ByteArrayInputStream(new byte[0]));
        when(fileUtil.extractPdf(any())).thenReturn(new FileUtil.PdfExtractResult(body, 8));

        assertDoesNotThrow(() -> toChunkService.toChunk(DocMsgDTO.builder()
                .documentId(25L)
                .kBaseId(2L)
                .fileType("pdf")
                .filePath(objectKey)
                .build()));

        verify(chunkProducer, org.mockito.Mockito.atLeastOnce()).send(any());
        verify(docMapper).updateStatusIfNotDeleting(eq(25L), eq(DocumentStatus.PARSING.getCode()), any());
        verify(docMapper).updateEmbeddingIfNotDeleting(eq(25L), eq(DocumentStatus.EMBEDDING.getCode()), any(), any());
        verify(docMapper, never()).markFailedIfProcessing(anyLong(), any(), any(), any());
        verify(docMapper, never()).updateById(any(Document.class));
    }

    @Test
    void toChunkService_deletedDuringParsing_doesNotOverwriteAndStops() {
        String objectKey = "upload/1/2/race.txt";
        Document document = Document.builder()
                .id(26L)
                .fileType("txt")
                .ossUrl(objectKey)
                .status(DocumentStatus.PENDING.getCode())
                .build();
        when(docMapper.selectById(26L)).thenReturn(document);
        // 读到文档后、写 PARSING 前，删除流程把状态改成了 DELETING：条件更新命中 0 行
        when(docMapper.updateStatusIfNotDeleting(eq(26L), eq(DocumentStatus.PARSING.getCode()), any())).thenReturn(0);

        assertTrue(toChunkService.toChunk(DocMsgDTO.builder()
                .documentId(26L)
                .fileType("txt")
                .filePath(objectKey)
                .build()));

        verify(fileStorageService, never()).open(any());
        verify(chunkProducer, never()).send(any());
        verify(docMapper, never()).markFailedIfProcessing(anyLong(), any(), any(), any());
    }

    @Test
    void toChunkService_deletedBeforeEmbedding_doesNotSendChunks() throws Exception {
        String objectKey = "upload/1/2/race2.txt";
        Document document = Document.builder()
                .id(27L)
                .fileType("txt")
                .ossUrl(objectKey)
                .status(DocumentStatus.PENDING.getCode())
                .build();
        when(docMapper.selectById(27L)).thenReturn(document);
        when(fileStorageService.open(any())).thenReturn(new ByteArrayInputStream(new byte[0]));
        when(fileUtil.readTxt(any())).thenReturn("解析过程中被删除的文档正文");
        // 解析完成后、写 EMBEDDING 前，删除流程把状态改成了 DELETING
        when(docMapper.updateEmbeddingIfNotDeleting(eq(27L), eq(DocumentStatus.EMBEDDING.getCode()), any(), any()))
                .thenReturn(0);

        assertTrue(toChunkService.toChunk(DocMsgDTO.builder()
                .documentId(27L)
                .fileType("txt")
                .filePath(objectKey)
                .build()));

        verify(chunkProducer, never()).send(any());
    }

    @Test
    void toChunkService_deletingDocument_skips() {
        Document document = Document.builder()
                .id(23L)
                .status(DocumentStatus.DELETING.getCode())
                .build();
        when(docMapper.selectById(23L)).thenReturn(document);

        assertTrue(toChunkService.toChunk(DocMsgDTO.builder().documentId(23L).build()));
        verify(docMapper, never()).updateById(any(Document.class));
        verify(docMapper, never()).updateStatusIfNotDeleting(anyLong(), any(), any());
    }
}
