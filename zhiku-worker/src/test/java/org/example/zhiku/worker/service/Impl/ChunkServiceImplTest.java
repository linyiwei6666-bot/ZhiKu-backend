package org.example.zhiku.worker.service.Impl;

import org.example.zhiku.common.DTO.ChunkMsgDTO;
import org.example.zhiku.common.enums.DocumentStatus;
import org.example.zhiku.common.dao.DocChunkMapper;
import org.example.zhiku.common.dao.DocMapper;
import org.example.zhiku.common.entity.Document;
import org.example.zhiku.common.entity.DocumentChunk;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.dao.DuplicateKeyException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChunkServiceImplTest {

    @Mock private DocMapper docMapper;
    @Mock private DocChunkMapper docChunkMapper;
    @Mock private VectorStore vectorStore;

    @InjectMocks
    private ChunkServiceImpl chunkService;

    @Test
    void creChunkService_insertsMysqlBeforeVector() {
        Document document = Document.builder()
                .id(8L)
                .userId(1L)
                .status(DocumentStatus.EMBEDDING.getCode())
                .chunkCount(2)
                .build();
        when(docMapper.selectById(8L)).thenReturn(document);
        when(docChunkMapper.selectByDocumentIdAndChunkIndex(8L, 0)).thenReturn(null);
        when(docMapper.countChunks(8L)).thenReturn(1L);

        assertTrue(chunkService.creChunkService(ChunkMsgDTO.builder()
                .documentId(8L)
                .kBaseId(3L)
                .chunkIndex(0)
                .content("hello")
                .build()));

        InOrder inOrder = inOrder(docChunkMapper, vectorStore);
        inOrder.verify(docChunkMapper).insert(any(DocumentChunk.class));
        inOrder.verify(vectorStore).add(any(List.class));
    }

    @Test
    void creChunkService_existingChunk_isIdempotent() {
        Document document = Document.builder()
                .id(8L)
                .userId(1L)
                .status(DocumentStatus.EMBEDDING.getCode())
                .chunkCount(1)
                .build();
        DocumentChunk existing = DocumentChunk.builder()
                .documentId(8L)
                .chunkIndex(0)
                .vectorId("vec-1")
                .content("hello")
                .build();
        when(docMapper.selectById(8L)).thenReturn(document);
        when(docChunkMapper.selectByDocumentIdAndChunkIndex(8L, 0)).thenReturn(existing);
        when(docMapper.countChunks(8L)).thenReturn(1L);

        assertTrue(chunkService.creChunkService(ChunkMsgDTO.builder()
                .documentId(8L)
                .kBaseId(3L)
                .chunkIndex(0)
                .content("hello")
                .build()));

        verify(docChunkMapper, never()).insert(any(DocumentChunk.class));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<org.springframework.ai.document.Document>> captor = ArgumentCaptor.forClass(List.class);
        verify(vectorStore).add(captor.capture());
        assertEquals("vec-1", captor.getValue().get(0).getId());
    }

    @Test
    void creChunkService_duplicateKey_treatedAsSuccess() {
        Document document = Document.builder()
                .id(8L)
                .userId(1L)
                .status(DocumentStatus.EMBEDDING.getCode())
                .chunkCount(1)
                .build();
        DocumentChunk existing = DocumentChunk.builder()
                .documentId(8L)
                .chunkIndex(0)
                .vectorId("vec-dup")
                .build();
        when(docMapper.selectById(8L)).thenReturn(document);
        when(docChunkMapper.selectByDocumentIdAndChunkIndex(8L, 0))
                .thenReturn(null)
                .thenReturn(existing);
        when(docChunkMapper.insert(any(DocumentChunk.class))).thenThrow(new DuplicateKeyException("dup"));
        when(docMapper.countChunks(8L)).thenReturn(1L);

        assertDoesNotThrow(() -> chunkService.creChunkService(ChunkMsgDTO.builder()
                .documentId(8L)
                .kBaseId(3L)
                .chunkIndex(0)
                .content("hello")
                .build()));

        verify(docChunkMapper, times(1)).insert(any(DocumentChunk.class));
        verify(vectorStore, times(1)).add(any());
    }

    @Test
    void creChunkService_deletingDocument_skipsWrite() {
        Document document = Document.builder()
                .id(8L)
                .status(DocumentStatus.DELETING.getCode())
                .build();
        when(docMapper.selectById(8L)).thenReturn(document);

        assertTrue(chunkService.creChunkService(ChunkMsgDTO.builder()
                .documentId(8L)
                .chunkIndex(0)
                .content("hello")
                .build()));
        verify(docChunkMapper, never()).insert(any(DocumentChunk.class));
        verify(vectorStore, never()).add(any());
    }
}
