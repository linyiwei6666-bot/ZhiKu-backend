package org.example.zhiku.service.Impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.zhiku.common.DTO.DocMsgDTO;
import org.example.zhiku.VO.ReadDocVO;
import org.example.zhiku.common.enums.DocumentStatus;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.enums.EventType;
import org.example.zhiku.common.enums.PublishStatus;
import org.example.zhiku.common.exception.BusinessException;
import org.example.zhiku.common.dao.DocMapper;
import org.example.zhiku.common.dao.KBaseMapper;
import org.example.zhiku.common.dao.OutboxMapper;
import org.example.zhiku.common.entity.Document;
import org.example.zhiku.common.entity.KnowledgeBase;
import org.example.zhiku.common.entity.OutboxEvent;
import org.example.zhiku.service.ChunkService;
import org.example.zhiku.service.DocService;
import org.example.zhiku.common.service.FileStorageService;
import org.example.zhiku.common.utils.FileUtil;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
public class DocServiceImpl implements DocService {
    private static final Set<String> ALLOWED_TYPES = Set.of("pdf", "docx", "txt", "md");


    @Value("${zhiku.upload.max-file-size:52428800}")
    private long maxFileSize;


    @Autowired
    private ChunkService chunkService;
    @Autowired
    private DocMapper docMapper;
    @Autowired
    private KBaseMapper kBaseMapper;
    @Autowired
    private OutboxMapper outboxMapper;
    @Autowired
    private FileUtil fileUtil;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private FileStorageService fileStorageService;

    @Override
    public List<ReadDocVO> ReadDocService(Long userId, Long kBaseId) {
        checkKBaseOwner(userId, kBaseId);
        return docMapper.selectByKBaseIdAndUserId(kBaseId, userId).stream().map(document -> {
            ReadDocVO vo = new ReadDocVO();
            BeanUtils.copyProperties(document, vo);
            return vo;
        }).toList();
    }

    @Override
    public Boolean CreDocService(Long userId, Long kBaseId, MultipartFile multipartFile) {
        checkKBaseOwner(userId, kBaseId);
        if (multipartFile == null || multipartFile.isEmpty()) {
            throw new BusinessException(ErrorCode.DOCUMENT_IS_EMPTY);
        }
        if (multipartFile.getSize() > maxFileSize) {
            throw new BusinessException(ErrorCode.DOCUMENT_TOO_LARGE);
        }

        String originalName = Objects.requireNonNullElse(multipartFile.getOriginalFilename(), "");
        String filetype = fileUtil.getFileExtension(originalName);
        if (!ALLOWED_TYPES.contains(filetype)) {
            throw new BusinessException(ErrorCode.DOCUMENT_TYPE_ERROR);
        }

        /*
        本地存储
         */
//        String dirpath = String.format("/upload/%d/%d", userId, kBaseId);
//        // 原错误代码：直接使用 multipartFile.getOriginalFilename() 作为服务器文件名。
//        // 为什么改：原始文件名属于用户输入，可能包含路径片段，也可能出现同名覆盖。
//        // 改完后：服务器使用随机文件名保存，数据库仍保存用户看到的原始文件名。
//        String storedFilename = java.util.UUID.randomUUID() + "." + filetype;
//        Path filepath = fileUtil.saveFile(dirpath, storedFilename, multipartFile);

        /*
        非关系数据库存储
         */
        String storedFilename = java.util.UUID.randomUUID() + "." + filetype;
        String objectKey = String.format("upload/%d/%d/%s", userId, kBaseId, storedFilename);
        try (InputStream inputStream = multipartFile.getInputStream()) {
            fileStorageService.upload(
                    objectKey,
                    inputStream,
                    multipartFile.getSize(),
                    multipartFile.getContentType()
            );
        }catch (IOException e){
            throw new BusinessException(ErrorCode.DOCUMENT_SERVE_FAILED);
        }

        try {
            TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
            transactionTemplate.executeWithoutResult(status -> {
                Document doc = Document.builder()
                        .userId(userId)
                        .knowledgeBaseId(kBaseId)
                        .fileName(originalName)
                        .fileSize(multipartFile.getSize())
                        .fileType(filetype)
                        .ossUrl(objectKey)
                        .status(DocumentStatus.PENDING.getCode())
                        .createdAt(LocalDateTime.now())
                        .updatedAt(LocalDateTime.now())
                        .build();
                docMapper.insert(doc);

                DocMsgDTO payload = DocMsgDTO.builder()
                        .eventType(EventType.DOCUMENT_PARSE.getType())
                        .documentId(doc.getId())
                        .kBaseId(kBaseId)
                        .fileType(filetype)
                        .filePath(objectKey)
                        .build();
                outboxMapper.insert(OutboxEvent.builder()
                        .eventType(EventType.DOCUMENT_PARSE.getType())
                        .businessId(doc.getId())
                        .publishStatus(PublishStatus.PENDING.getStatus())
                        .publishRetryCount(0)
                        .payload(writePayload(payload))
                        .nextRetryAt(LocalDateTime.now())
                        .createdAt(LocalDateTime.now())
                        .updatedAt(LocalDateTime.now())
                        .build());
            });
        } catch (RuntimeException e) {
            fileStorageService.delete(objectKey);
            throw e;
        }
        return true;
    }

    @Override
    @Transactional
    public Boolean DelDocService(Long userId, Long id) {
        Document document = docMapper.selectByIdAndUserId(id, userId);
        if (document == null) {
            throw new BusinessException(ErrorCode.DOCUMENT_NOT_FOUND);
        }
        if (isDeletingOrDeleted(document.getStatus())) {
            return true;
        }

        int rows = docMapper.markDeletingIfActive(
                id, userId, DocumentStatus.DELETING.getCode(), LocalDateTime.now());
        if (rows == 0) {
            Document latest = docMapper.selectByIdAndUserId(id, userId);
            if (latest != null && isDeletingOrDeleted(latest.getStatus())) {
                return true;
            }
            throw new BusinessException(ErrorCode.DOCUMENT_NOT_FOUND);
        }

        outboxMapper.insert(OutboxEvent.builder()
                .eventType(EventType.DOCUMENT_DELETE.getType())
                .businessId(id)
                .publishStatus(PublishStatus.PENDING.getStatus())
                .publishRetryCount(0)
                .payload(writePayload(DocMsgDTO.builder()
                        .eventType(EventType.DOCUMENT_DELETE.getType())
                        .documentId(id)
                        .kBaseId(document.getKnowledgeBaseId())
                        .build()))
                .nextRetryAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build());
        return true;
    }
    @Override
    public Boolean cleanupDoc(Long id) {
        Document doc = docMapper.selectById(id);
        if (doc == null){
            return true;
        }
        chunkService.delChunkByDocIdService(id);
        fileStorageService.delete(doc.getOssUrl());
        docMapper.deleteById(id);
        return true;
    }





    private void checkKBaseOwner(Long userId, Long kBaseId) {
        KnowledgeBase kb = kBaseMapper.selectByIdAndUserId(kBaseId, userId);
        if (kb == null) {
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_ACCESS_DENIED);
        }
    }

    private boolean isDeletingOrDeleted(String status) {
        return DocumentStatus.DELETING.getCode().equals(status)
                || DocumentStatus.DELETED.getCode().equals(status);
    }

    private String writePayload(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new BusinessException(ErrorCode.ERROR);
        }
    }


}
