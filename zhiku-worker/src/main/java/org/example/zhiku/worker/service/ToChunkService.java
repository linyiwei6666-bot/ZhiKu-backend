package org.example.zhiku.worker.service;

import org.example.zhiku.common.DTO.DocMsgDTO;

public interface ToChunkService {
    Boolean toChunk(DocMsgDTO message);
}
