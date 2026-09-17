package org.example.zhiku.service.Impl;

import org.example.zhiku.DTO.ConvDTO;
import org.example.zhiku.VO.ConvVO;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.exception.BusinessException;
import org.example.zhiku.dao.ConvMapper;
import org.example.zhiku.entity.Conversation;
import org.example.zhiku.service.ConvService;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ConvServiceImpl implements ConvService {
    @Autowired
    private ConvMapper convMapper;
    @Override
    public Boolean creConvService(Long userId, ConvDTO convDTO) {
        Conversation conversation = Conversation.builder()
                .userId(userId)
                .knowledgeBaseId(convDTO.getKnowledgeBaseId())
                .title(convDTO.getTitle())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        convMapper.insert(conversation);
        return true;
    }

    @Override
    public Boolean delConvService(Long userId, Long convId) {
        if (convMapper.selectByUserIdAndId(userId, convId) == null){
            throw new BusinessException(ErrorCode.CONVERSATION_ACCESS_DENIED);
        }
        convMapper.deleteById(convId);
        return true;
    }

    @Override
    public List<ConvVO> selConvByUserIdService(Long userId) {
        return convMapper.selectByUserId(userId).stream().map(conv -> {
            ConvVO vo = new ConvVO();
            BeanUtils.copyProperties(conv, vo);
            return vo;
        }).toList();
    }
}
