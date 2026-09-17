package org.example.zhiku.service;

import org.example.zhiku.DTO.MsgDTO;
import org.example.zhiku.VO.MsgVO;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.document.Document;

import java.util.List;

public interface MsgService {
    List<MsgVO> msgListService(Long userId, Long convId);
    String chatService(Long userId, Long convId, MsgDTO msgDTO);
    Boolean creAssistantMsgService(Long convId, MsgDTO msgDTO, List<Document> documents, ChatResponse result);
    Boolean creUserMsgService(Long convId, MsgDTO msgDTO);
}
