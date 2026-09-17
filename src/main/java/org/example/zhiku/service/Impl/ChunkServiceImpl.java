package org.example.zhiku.service.Impl;

import org.example.zhiku.DTO.ChunkMsgDTO;
import org.example.zhiku.dao.DocChunkMapper;
import org.example.zhiku.dao.DocMapper;
import org.example.zhiku.dao.KBaseMapper;
import org.example.zhiku.entity.DocumentChunk;
import org.example.zhiku.service.ChunkService;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ChunkServiceImpl implements ChunkService {
    @Autowired private DocMapper docMapper;
    @Autowired private DocChunkMapper docChunkMapper;

    private final VectorStore vectorStore;

    public ChunkServiceImpl(VectorStore vectorStore) { this.vectorStore = vectorStore; }

    @Override
    public Boolean creChunkService(ChunkMsgDTO chunkMsgDTO) {
        // 原错误代码：没有检查 documentId + chunkIndex 是否已经处理。
        // 为什么改：RabbitMQ 消费失败后可能重投，同一消息可能再次执行。
        // 改完后：已经写入 MySQL 的 chunk 会直接跳过，减少重复 embedding。
        DocumentChunk existing = docChunkMapper.selectByDocumentIdAndChunkIndex(
                chunkMsgDTO.getDocumentId(), chunkMsgDTO.getChunkIndex());
        if (existing != null) return true;

        org.example.zhiku.entity.Document documentEntity = docMapper.selectById(chunkMsgDTO.getDocumentId());
        if (documentEntity == null) throw new IllegalArgumentException("document not found: " + chunkMsgDTO.getDocumentId());

        String vectorId = UUID.randomUUID().toString();
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("userId", documentEntity.getUserId());
        metadata.put("kBaseId", chunkMsgDTO.getKBaseId());
        metadata.put("documentId", chunkMsgDTO.getDocumentId());
        metadata.put("vectorId", vectorId);
        metadata.put("chunkIndex", chunkMsgDTO.getChunkIndex());

        vectorStore.add(List.of(new Document(chunkMsgDTO.getContent(), metadata)));

        DocumentChunk documentChunk = DocumentChunk.builder()
                .documentId(chunkMsgDTO.getDocumentId())
                .chunkIndex(chunkMsgDTO.getChunkIndex())
                .content(chunkMsgDTO.getContent())
                .vectorId(vectorId)
                .createdAt(LocalDateTime.now())
                .build();
        docChunkMapper.insert(documentChunk);

        long processedCount = docMapper.countChunks(chunkMsgDTO.getDocumentId());
        Integer expectedCount = documentEntity.getChunkCount();

        // 原错误代码：docMapper.updateById(new org.example.zhiku.entity.Document("COMPLETED"));
        // 为什么改：原代码每完成一个 chunk 就把整个文档标记为 COMPLETED。
        // 改完后：只有实际完成数量达到 chunkCount，文档才显示 COMPLETED。
        if (expectedCount != null && processedCount >= expectedCount) {
            docMapper.updateById(org.example.zhiku.entity.Document.builder()
                    .id(chunkMsgDTO.getDocumentId()).status("COMPLETED").updatedAt(LocalDateTime.now()).build());
        }
        return true;
    }

    @Override
    public Boolean delChunkByDocIdService(Long documentId) {
        // 字符串形式
        vectorStore.delete(String.format("documentId == '%d'", documentId));
        docChunkMapper.delByDocId(documentId);
        return true;

    }
}
