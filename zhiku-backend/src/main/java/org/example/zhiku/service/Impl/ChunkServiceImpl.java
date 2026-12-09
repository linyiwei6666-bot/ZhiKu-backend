package org.example.zhiku.service.Impl;

import org.example.zhiku.common.dao.DocChunkMapper;
import org.example.zhiku.service.ChunkService;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

@Service
public class ChunkServiceImpl implements ChunkService {
    private final DocChunkMapper docChunkMapper;
    private final VectorStore vectorStore;

    public ChunkServiceImpl(VectorStore vectorStore, DocChunkMapper docChunkMapper) {
        this.vectorStore = vectorStore;
        this.docChunkMapper = docChunkMapper;
    }

    @Override
    public Boolean delChunkByDocIdService(Long documentId) {
        // 字符串形式
        vectorStore.delete(String.format("documentId == '%d'", documentId));
        docChunkMapper.delByDocId(documentId);
        return true;
    }
}
