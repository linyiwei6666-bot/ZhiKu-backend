package org.example.zhiku.service.Impl;

import org.example.zhiku.DTO.ChunkMsgDTO;
import org.example.zhiku.common.enums.DocumentStatus;
import org.example.zhiku.dao.DocChunkMapper;
import org.example.zhiku.dao.DocMapper;
import org.example.zhiku.entity.DocumentChunk;
import org.example.zhiku.service.ChunkService;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ChunkServiceImpl implements ChunkService {
    private final DocMapper docMapper;
    private final DocChunkMapper docChunkMapper;
    private final VectorStore vectorStore;

    public ChunkServiceImpl(VectorStore vectorStore, DocMapper docMapper, DocChunkMapper docChunkMapper) {
        this.vectorStore = vectorStore;
        this.docMapper = docMapper;
        this.docChunkMapper = docChunkMapper;
    }

    @Override
    public Boolean creChunkService(ChunkMsgDTO chunkMsgDTO) {
        org.example.zhiku.entity.Document documentEntity = docMapper.selectById(chunkMsgDTO.getDocumentId());
        if (documentEntity == null) return true;
        if (DocumentStatus.DELETING.getCode().equals(documentEntity.getStatus())
                || DocumentStatus.DELETED.getCode().equals(documentEntity.getStatus())) {
            return true;
        }

        DocumentChunk existing = docChunkMapper.selectByDocumentIdAndChunkIndex(
                chunkMsgDTO.getDocumentId(), chunkMsgDTO.getChunkIndex());
        if (existing != null) {
            upsertVector(existing.getVectorId(), chunkMsgDTO, documentEntity);
            markCompletedIfReady(chunkMsgDTO.getDocumentId(), documentEntity.getChunkCount());
            return true;
        }

        String vectorId = UUID.randomUUID().toString();
        DocumentChunk documentChunk = DocumentChunk.builder()
                .documentId(chunkMsgDTO.getDocumentId())
                .chunkIndex(chunkMsgDTO.getChunkIndex())
                .content(chunkMsgDTO.getContent())
                .vectorId(vectorId)
                .createdAt(LocalDateTime.now())
                .build();
        try {
            docChunkMapper.insert(documentChunk);
        } catch (DuplicateKeyException e) {
            DocumentChunk conflict = docChunkMapper.selectByDocumentIdAndChunkIndex(
                    chunkMsgDTO.getDocumentId(), chunkMsgDTO.getChunkIndex());
            if (conflict == null) {
                throw e;
            }
            upsertVector(conflict.getVectorId(), chunkMsgDTO, documentEntity);
            markCompletedIfReady(chunkMsgDTO.getDocumentId(), documentEntity.getChunkCount());
            return true;
        }

        upsertVector(vectorId, chunkMsgDTO, documentEntity);
        markCompletedIfReady(chunkMsgDTO.getDocumentId(), documentEntity.getChunkCount());
        return true;
    }

    @Override
    public Boolean delChunkByDocIdService(Long documentId) {
        // 字符串形式
        vectorStore.delete(String.format("documentId == '%d'", documentId));
        docChunkMapper.delByDocId(documentId);
        return true;

    }

    private void upsertVector(String vectorId, ChunkMsgDTO chunkMsgDTO,
                              org.example.zhiku.entity.Document documentEntity) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("userId", documentEntity.getUserId());
        metadata.put("kBaseId", chunkMsgDTO.getKBaseId());
        metadata.put("documentId", chunkMsgDTO.getDocumentId());
        metadata.put("vectorId", vectorId);
        metadata.put("chunkIndex", chunkMsgDTO.getChunkIndex());
        // 使用已有 vectorId 作为向量点 ID，重复消费时由 Qdrant upsert，避免再生成一条新向量
        vectorStore.add(List.of(new Document(vectorId, chunkMsgDTO.getContent(), metadata)));
    }

    private void markCompletedIfReady(Long documentId, Integer expectedCount) {
        long processedCount = docMapper.countChunks(documentId);
        if (expectedCount != null && processedCount >= expectedCount) {
            org.example.zhiku.entity.Document latest = docMapper.selectById(documentId);
            if (latest == null
                    || DocumentStatus.DELETING.getCode().equals(latest.getStatus())
                    || DocumentStatus.DELETED.getCode().equals(latest.getStatus())) {
                return;
            }
            docMapper.updateById(org.example.zhiku.entity.Document.builder()
                    .id(documentId).status(DocumentStatus.COMPLETED.getCode()).updatedAt(LocalDateTime.now()).build());
        }
    }
}
