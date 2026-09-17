package org.example.zhiku.service;


import org.example.zhiku.DTO.ChunkMsgDTO;

public interface ChunkService {
    Boolean creChunkService(ChunkMsgDTO chunkMsgDTO);
    Boolean delChunkByDocIdService(Long documentId);
}
