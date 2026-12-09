package org.example.zhiku.service.Impl;

import org.example.zhiku.DTO.KBaseDTO;
import org.example.zhiku.VO.KBaseVO;
import org.example.zhiku.common.enums.DeleteStatus;
import org.example.zhiku.common.enums.DocumentStatus;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.enums.EventType;
import org.example.zhiku.common.enums.PublishStatus;
import org.example.zhiku.common.exception.BusinessException;
import org.example.zhiku.common.dao.ConvMapper;
import org.example.zhiku.common.dao.DocMapper;
import org.example.zhiku.common.dao.KBaseMapper;
import org.example.zhiku.common.dao.OutboxMapper;
import org.example.zhiku.common.entity.Conversation;
import org.example.zhiku.common.entity.Document;
import org.example.zhiku.common.entity.KnowledgeBase;
import org.example.zhiku.common.entity.OutboxEvent;
import org.example.zhiku.service.ConvService;
import org.example.zhiku.service.DocService;
import org.example.zhiku.service.KBaseService;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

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
    @Autowired
    private OutboxMapper outboxMapper;
    @Autowired
    private ConvMapper convMapper;
    @Autowired
    private ConvService convService;
    @Autowired
    private PlatformTransactionManager transactionManager;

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
                .deleteStatus(DeleteStatus.ACTIVE.getCode())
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
    @Transactional
    /*
    逻辑删除
    */
    public Boolean DelKBaseService(Long userId, Long id) {
        // 原错误代码：kBaseMapper.deleteById(id);
        // 为什么改：只按主键删除，没有验证知识库是否属于当前用户，存在越权删除风险。
        // 改完后：只有 owner=userId 的知识库才允许删除。
        KnowledgeBase kb = kBaseMapper.selectByIdAndUserIdIncludeDeleting(id, userId);

        if (kb == null) {
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_ACCESS_DENIED);
        }

        if (Objects.equals(kb.getDeleteStatus(), DeleteStatus.DELETING.getCode())
                || Objects.equals(kb.getDeleteStatus(), DeleteStatus.DELETED.getCode())){
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_IS_DELETING);
        }
        int kbrows = kBaseMapper.updateById(KnowledgeBase.builder()
                .id(id)
                .deleteStatus(DeleteStatus.DELETING.getCode())
                .updatedAt(LocalDateTime.now())
                .build());

        if (kbrows == 0) {
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_ACCESS_DENIED);
        }
        //删除文档
        docMapper.selectByKBaseIdAndUserId(id, userId).stream()
                .map(Document::getId)
                .forEach(docId ->{
                    int docrows = docMapper.updateById(Document.builder()
                            .id(docId)
                            .status(DocumentStatus.DELETING.getCode())
                            .updatedAt(LocalDateTime.now())
                            .build());
                    if (docrows == 0) {
                        throw new BusinessException(ErrorCode.DOCUMENT_ACCESS_DENIED);
                    }
        });
        //删除会话
        convMapper.selectBykBaseId(id).stream()
                .map(Conversation::getId)
                .forEach(convId ->{
                    int convRows = convMapper.updateById(Conversation.builder()
                            .id(convId)
                            .deleteStatus(DeleteStatus.DELETED.getCode())
                            .updatedAt(LocalDateTime.now())
                            .build());
                    if (convRows == 0) {
                        throw new BusinessException(ErrorCode.CONVERSATION_ACCESS_DENIED);
                    }
                });

        outboxMapper.insert(OutboxEvent.builder()
                .eventType(EventType.KNOWLEDGE_BASE_DELETE.getType())
                .businessId(id)
                .publishStatus(PublishStatus.PENDING.getStatus())
                .publishRetryCount(0)
                .payload("{\"knowledgeBaseId\":" + id + "}")
                .nextRetryAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build());
        return true;
    }

    /*
    物理删除
    */
    @Override
    public Boolean CleanupDeletedKBase(Long kBaseId) {
        List<Document> doc = docMapper.selectByKBaseId(kBaseId);
        if (doc != null){
            doc.stream()
                    .map(Document::getId)
                    .forEach(docId ->{
                        docService.cleanupDoc(docId);
                    });
        }

        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.executeWithoutResult(status -> {
            List<Conversation> convList = convMapper.selectBykBaseIdNotStatus(kBaseId);
            if (convList != null) {
                convList.stream()
                        .map(Conversation::getId)
                        .forEach(convId ->{
                            convService.cleanUpConvService(convId);
                        });
            }
            kBaseMapper.deleteById(kBaseId);
        });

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
