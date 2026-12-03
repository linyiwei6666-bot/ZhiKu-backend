package org.example.zhiku.service.Impl;

import org.example.zhiku.DTO.ConvDTO;
import org.example.zhiku.VO.ConvVO;
import org.example.zhiku.common.enums.DeleteStatus;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.exception.BusinessException;
import org.example.zhiku.dao.ConvMapper;
import org.example.zhiku.dao.KBaseMapper;
import org.example.zhiku.dao.MsgMapper;
import org.example.zhiku.entity.Conversation;
import org.example.zhiku.entity.KnowledgeBase;
import org.example.zhiku.service.ConvService;
import org.example.zhiku.service.MsgService;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ConvServiceImpl implements ConvService {
    @Autowired
    private ConvMapper convMapper;
    @Autowired
    private MsgMapper msgMapper;
    @Autowired
    private KBaseMapper kBaseMapper;
    @Override
    public Boolean creConvService(Long userId, ConvDTO convDTO) {
        KnowledgeBase kb = kBaseMapper.selectByIdAndUserId(convDTO.getKnowledgeBaseId(), userId);
        if (kb == null) {
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_ACCESS_DENIED);
        }
        Conversation conversation = Conversation.builder()
                .userId(userId)
                .knowledgeBaseId(convDTO.getKnowledgeBaseId())
                .title(convDTO.getTitle())
                .deleteStatus(DeleteStatus.ACTIVE.getCode())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        convMapper.insert(conversation);
        return true;
    }

    @Override
    @Transactional
    public Boolean delConvService(Long userId, Long convId) {
        if (convMapper.selectByUserIdAndId(userId, convId) == null){
            throw new BusinessException(ErrorCode.CONVERSATION_ACCESS_DENIED);
        }
        msgMapper.delByConvId(convId);

        convMapper.deleteById(convId);
        return true;
    }

    @Override
    @Transactional
    public Boolean cleanUpConvService(Long convId) {
        msgMapper.delByConvId(convId);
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
