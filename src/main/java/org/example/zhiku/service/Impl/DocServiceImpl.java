package org.example.zhiku.service.Impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.zhiku.DTO.ChunkMsgDTO;
import org.example.zhiku.DTO.DocMsgDTO;
import org.example.zhiku.VO.ReadDocVO;
import org.example.zhiku.common.enums.DocumentStatus;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.enums.EventType;
import org.example.zhiku.common.enums.PublishStatus;
import org.example.zhiku.common.exception.BusinessException;
import org.example.zhiku.common.exception.UnrecoverableException;
import org.example.zhiku.dao.DocMapper;
import org.example.zhiku.dao.KBaseMapper;
import org.example.zhiku.dao.OutboxMapper;
import org.example.zhiku.entity.Document;
import org.example.zhiku.entity.KnowledgeBase;
import org.example.zhiku.entity.OutboxEvent;
import org.example.zhiku.mq.producer.ChunkProducer;
import org.example.zhiku.service.ChunkService;
import org.example.zhiku.service.DocService;
import org.example.zhiku.utils.FileUtil;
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
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
public class DocServiceImpl implements DocService {
    private static final Set<String> ALLOWED_TYPES = Set.of("pdf", "docx", "txt", "md");

    @Value("${zhiku.chunk.chunk-size}")
    private int CHUNK_SIZE;
    @Value("${zhiku.chunk.overlap}")
    private int OVERLAP;
    @Value("${zhiku.upload.max-file-size:52428800}")
    private long maxFileSize;

    /** 页数达到该值且平均每页非空白字符过少时，视为扫描件/图片型 PDF */
    private static final int SCAN_DETECT_MIN_PAGES = 3;
    /** 页数较多时，平均每页至少应抽出的非空白字符数 */
    private static final int MIN_NON_WHITESPACE_PER_PAGE = 20;
    /** 文件达到该大小但有效文字极少时，视为图片型文档 */
    private static final long SCAN_DETECT_MIN_FILE_SIZE = 1_048_576L;
    /** 大文件至少应抽出的非空白字符数 */
    private static final int MIN_NON_WHITESPACE_FOR_LARGE_FILE = 200;
    private static final String INSUFFICIENT_TEXT_ERROR =
            "该文件可能是扫描件或图片型 PDF，当前只读取文字层、未做 OCR，几乎未抽出正文。请先转成可复制文字的 PDF，或 OCR 后再上传。";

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
    private ChunkProducer chunkProducer;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private PlatformTransactionManager transactionManager;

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

        String dirpath = String.format("/upload/%d/%d", userId, kBaseId);
        // 原错误代码：直接使用 multipartFile.getOriginalFilename() 作为服务器文件名。
        // 为什么改：原始文件名属于用户输入，可能包含路径片段，也可能出现同名覆盖。
        // 改完后：服务器使用随机文件名保存，数据库仍保存用户看到的原始文件名。
        String storedFilename = java.util.UUID.randomUUID() + "." + filetype;
        Path filepath = fileUtil.saveFile(dirpath, storedFilename, multipartFile);

        try {
            TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
            transactionTemplate.executeWithoutResult(status -> {
                Document doc = Document.builder()
                        .userId(userId)
                        .knowledgeBaseId(kBaseId)
                        .fileName(originalName)
                        .fileSize(multipartFile.getSize())
                        .fileType(filetype)
                        .ossUrl(filepath.toString())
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
                        .filePath(filepath.toString())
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
            deleteQuietly(filepath);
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
        String filePath = doc.getOssUrl();
        if (filePath != null && !filePath.isBlank()){
            try{
                Files.deleteIfExists(Path.of(filePath));
            }catch (IOException e){
                throw new BusinessException(ErrorCode.DOCUMENT_DELETE_FAILED);
            }
        }

        docMapper.deleteById(id);
        return true;
    }

    @Override
    public Boolean ToChunkService(DocMsgDTO message) {
        if (message == null || message.getDocumentId() == null) {
            return true;
        }
        Document document = docMapper.selectById(message.getDocumentId());
        if (document == null) {
            return true;
        }
        if (isDeletingOrDeleted(document.getStatus())) {
            return true;
        }

        String fileType = firstNonBlank(message.getFileType(), document.getFileType());
        String filePath = firstNonBlank(message.getFilePath(), document.getOssUrl());
        if (fileType == null || !ALLOWED_TYPES.contains(fileType.toLowerCase())) {
            markFailed(document.getId(), "不支持的文件类型");
            return true;
        }
        if (filePath == null || filePath.isBlank() || !Files.exists(Path.of(filePath))) {
            markFailed(document.getId(), "文件不存在");
            return true;
        }

        docMapper.updateById(Document.builder().id(document.getId()).status(DocumentStatus.PARSING.getCode()).updatedAt(LocalDateTime.now()).build());

        String text;
        int pageCount = 0;
        try (InputStream inputStream = Files.newInputStream(Path.of(filePath))) {
            String type = fileType.toLowerCase();
            if ("pdf".equals(type)) {
                FileUtil.PdfExtractResult pdfResult = fileUtil.extractPdf(inputStream);
                text = pdfResult.getText();
                pageCount = pdfResult.getPageCount();
            } else {
                text = switch (type) {
                    case "docx" -> fileUtil.readDocx(inputStream);
                    case "txt", "md" -> fileUtil.readTxt(inputStream);
                    default -> {
                        markFailed(document.getId(), "不支持的文件类型");
                        throw new UnrecoverableException(ErrorCode.DOCUMENT_TYPE_ERROR);
                    }
                };
            }
        } catch (UnrecoverableException e) {
            return true;
        } catch (NoSuchFileException e) {
            markFailed(document.getId(), "文件不存在");
            return true;
        } catch (IOException e) {
            // 瞬时 IO 失败：不改 FAILED，抛出让消费者重试
            throw new BusinessException(ErrorCode.DOCUMENT_READ_FAILED);
        }

        if (text == null || text.isBlank()) {
            markFailed(document.getId(), "文档内容为空");
            return true;
        }

        int nonWhitespace = FileUtil.countNonWhitespace(text);
        long fileSize = document.getFileSize() != null ? document.getFileSize() : 0L;
        if (fileSize <= 0) {
            try {
                fileSize = Files.size(Path.of(filePath));
            } catch (IOException ignored) {
            }
        }
        if (isInsufficientExtractedText(fileType, pageCount, fileSize, nonWhitespace)) {
            markFailed(document.getId(), INSUFFICIENT_TEXT_ERROR);
            return true;
        }

        if (OVERLAP >= CHUNK_SIZE) {
            markFailed(document.getId(), "分片配置错误");
            return true;
        }

        int textLen = text.length();
        int chunkCount = textLen <= CHUNK_SIZE
                ? 1
                : 1 + (int) Math.ceil((double) (textLen - CHUNK_SIZE) / (CHUNK_SIZE - OVERLAP));
        docMapper.updateById(Document.builder()
                .id(document.getId())
                .status(DocumentStatus.EMBEDDING.getCode())
                .chunkCount(chunkCount)
                .updatedAt(LocalDateTime.now())
                .build());

        Long kBaseId = message.getKBaseId() != null ? message.getKBaseId() : document.getKnowledgeBaseId();
        int start = 0;
        int chunkIndex = 0;
        while (start < textLen) {
            int end = Math.min(start + CHUNK_SIZE, textLen);
            String content = text.substring(start, end);
            chunkProducer.send(ChunkMsgDTO.builder()
                    .documentId(document.getId())
                    .kBaseId(kBaseId)
                    .chunkIndex(chunkIndex++)
                    .content(content)
                    .build());
            if (end == textLen) {
                break;
            }
            start = end - OVERLAP;
        }

        return true;
    }

    private boolean isInsufficientExtractedText(String fileType, int pageCount, long fileSize, int nonWhitespace) {
        String type = fileType == null ? "" : fileType.toLowerCase();
        if ("pdf".equals(type)
                && pageCount >= SCAN_DETECT_MIN_PAGES
                && nonWhitespace < (long) pageCount * MIN_NON_WHITESPACE_PER_PAGE) {
            return true;
        }
        boolean imageLikeType = "pdf".equals(type) || "docx".equals(type);
        return imageLikeType
                && fileSize >= SCAN_DETECT_MIN_FILE_SIZE
                && nonWhitespace < MIN_NON_WHITESPACE_FOR_LARGE_FILE;
    }

    private void markFailed(Long documentId, String errorMessage) {
        docMapper.updateById(Document.builder()
                .id(documentId)
                .status(DocumentStatus.FAILED.getCode())
                .errorMessage(errorMessage)
                .updatedAt(LocalDateTime.now())
                .build());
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

    private void deleteQuietly(Path filepath) {
        if (filepath == null) {
            return;
        }
        try {
            Files.deleteIfExists(filepath);
        } catch (IOException ignored) {
        }
    }

    private String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        if (second != null && !second.isBlank()) {
            return second;
        }
        return null;
    }
}
