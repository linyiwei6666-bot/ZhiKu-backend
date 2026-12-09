package org.example.zhiku.service.Impl;

import org.example.zhiku.common.dao.DocChunkMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.vectorstore.VectorStore;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ChunkServiceImplTest {

    @Mock private DocChunkMapper docChunkMapper;
    @Mock private VectorStore vectorStore;

    @InjectMocks
    private ChunkServiceImpl chunkService;

    @Test
    void delChunkByDocIdService_deletesVectorThenMysql() {
        assertTrue(chunkService.delChunkByDocIdService(8L));
        verify(vectorStore).delete("documentId == '8'");
        verify(docChunkMapper).delByDocId(8L);
    }
}
