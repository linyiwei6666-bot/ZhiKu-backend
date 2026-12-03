package org.example.zhiku.service;

import org.example.zhiku.DTO.DocMsgDTO;
import org.example.zhiku.VO.ReadDocVO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface DocService {
    List<ReadDocVO> ReadDocService(Long userId, Long kBaseId);
    Boolean CreDocService(Long userId, Long kBaseId, MultipartFile multipartFile);
    Boolean DelDocService(Long userId, Long id);
    Boolean cleanupDoc(Long Id);
    Boolean ToChunkService(DocMsgDTO docMsgDTO);
}
