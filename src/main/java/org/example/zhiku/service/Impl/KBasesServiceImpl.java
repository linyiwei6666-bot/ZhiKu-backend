package org.example.zhiku.service.Impl;

import org.example.zhiku.DTO.KBaseDTO;
import org.example.zhiku.VO.KBaseVO;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.exception.BusinessException;
import org.example.zhiku.dao.DocMapper;
import org.example.zhiku.dao.KBaseMapper;
import org.example.zhiku.entity.Document;
import org.example.zhiku.entity.KnowledgeBase;
import org.example.zhiku.service.DocService;
import org.example.zhiku.service.KBaseService;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class KBasesServiceImpl implements KBaseService {
    @Autowired
    private KBaseMapper kBaseMapper;
    @Autowired
    private DocService docService;
    @Autowired
    private DocMapper docMapper;

    @Override
    public Boolean CreateKBaseService(Long userId, KBaseDTO kBaseDTO) {
        KnowledgeBase kBaseSelect = kBaseMapper.selectByNameAndUserId(kBaseDTO.getName(), userId);
        if (kBaseSelect != null) {
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_ALREADY_EXISTS);
        }

        KnowledgeBase knowledgeBase = KnowledgeBase.builder()
                .userId(userId)
                .name(kBaseDTO.getName())
                .description(kBaseDTO.getDescription())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        kBaseMapper.insert(knowledgeBase);
        return true;
    }

    @Override
    public List<KBaseVO> UserKBaseService(Long userId) {
        return kBaseMapper.selectByUserId(userId).stream().map(kb -> {
            KBaseVO vo = new KBaseVO();
            BeanUtils.copyProperties(kb, vo);
            return vo;
        }).toList();
    }

    @Override
    public Boolean DelKBaseService(Long userId, Long id) {
        // 原错误代码：kBaseMapper.deleteById(id);
        // 为什么改：只按主键删除，没有验证知识库是否属于当前用户，存在越权删除风险。
        // 改完后：只有 owner=userId 的知识库才允许删除。

        if (kBaseMapper.selectByIdAndUserId(id, userId) == null) {
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_ACCESS_DENIED);
        }
        docMapper.selectByKBaseIdAndUserId(id, userId).stream()
                .map(Document::getId)
                .forEach(docId ->{
            docMapper.deleteById(docId);
        });

        kBaseMapper.deleteById(id);
        return true;
    }

    @Override
    public Boolean UpdKBaseService(Long userId, Long id, KBaseDTO kBaseDTO) {
        KnowledgeBase current = kBaseMapper.selectByIdAndUserId(id, userId);
        if (current == null) {
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_ACCESS_DENIED);
        }

        KnowledgeBase sameName = kBaseMapper.selectByNameAndUserId(kBaseDTO.getName(), userId);
        if (sameName != null && !Objects.equals(sameName.getId(), id)) {
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_ALREADY_EXISTS);
        }

        KnowledgeBase knowledgeBase = new KnowledgeBase();
        knowledgeBase.setId(id);
        knowledgeBase.setUserId(userId);
        knowledgeBase.setName(kBaseDTO.getName());
        knowledgeBase.setDescription(kBaseDTO.getDescription());
        knowledgeBase.setUpdatedAt(LocalDateTime.now());
        kBaseMapper.updateById(knowledgeBase);
        return true;
    }
}
