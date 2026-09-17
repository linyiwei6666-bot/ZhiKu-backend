package org.example.zhiku.service.Impl;

import org.example.zhiku.DTO.ChunkMsgDTO;
import org.example.zhiku.DTO.DocMsgDTO;
import org.example.zhiku.VO.ReadDocVO;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.exception.BusinessException;
import org.example.zhiku.dao.DocMapper;
import org.example.zhiku.dao.KBaseMapper;
import org.example.zhiku.entity.Document;
import org.example.zhiku.entity.KnowledgeBase;
import org.example.zhiku.mq.producer.ChunkProducer;
import org.example.zhiku.mq.producer.DocumentProducer;
import org.example.zhiku.service.ChunkService;
import org.example.zhiku.service.DocService;
import org.example.zhiku.utils.FileUtil;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class DocServiceImpl implements DocService {
    @Value("${zhiku.chunk.chunk-size}")
    private int CHUNK_SIZE;
    @Value("${zhiku.chunk.overlap}")
    private int OVERLAP;

    @Autowired
    private ChunkService chunkService;
    @Autowired
    private DocMapper docMapper;
    @Autowired
    private KBaseMapper kBaseMapper;
    @Autowired
    private FileUtil fileUtil;
    @Autowired
    private DocumentProducer documentProducer;
    @Autowired
    private ChunkProducer chunkProducer;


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

        String originalName = Objects.requireNonNullElse(multipartFile.getOriginalFilename(), "");
        String filetype = fileUtil.getFileExtension(originalName);
        if (!(filetype.equals("pdf") || filetype.equals("docx") || filetype.equals("txt") || filetype.equals("md"))) {
            throw new BusinessException(ErrorCode.DOCUMENT_TYPE_ERROR);
        }

        String dirpath = String.format("/upload/%d/%d", userId, kBaseId);
        // 原错误代码：直接使用 multipartFile.getOriginalFilename() 作为服务器文件名。
        // 为什么改：原始文件名属于用户输入，可能包含路径片段，也可能出现同名覆盖。
        // 改完后：服务器使用随机文件名保存，数据库仍保存用户看到的原始文件名。
        String storedFilename = java.util.UUID.randomUUID() + "." + filetype;
        Path filepath = fileUtil.saveFile(dirpath, storedFilename, multipartFile);

        Document doc = Document.builder()
                .userId(userId)
                .knowledgeBaseId(kBaseId)
                .fileName(originalName)
                .fileSize(multipartFile.getSize())
                .fileType(filetype)
                .ossUrl(filepath.toString())
                .status("PENDING")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        docMapper.insert(doc);

        documentProducer.send(DocMsgDTO.builder()
                .documentId(doc.getId())
                .kBaseId(kBaseId)
                .fileType(filetype)
                .filePath(filepath.toString())
                .build());
        return true;
    }

    @Override
    public Boolean DelDocService(Long userId, Long id) {
        Document document = docMapper.selectByIdAndUserId(id, userId);
        if (document == null) {
            throw new BusinessException(ErrorCode.DOCUMENT_NOT_FOUND);
        }
        // 原错误代码：docMapper.deleteById(id);
        // 为什么改：仅凭 documentId 删除会产生越权删除风险。
        // 改完后：删除前先确认该文档属于当前 JWT 用户。
        chunkService.delChunkByDocIdService(id);
        docMapper.deleteById(id);

        return true;
    }

    @Override
    public Boolean ToChunkService(DocMsgDTO message) {
        Document document = docMapper.selectById(message.getDocumentId());
        if (document == null) {
            throw new BusinessException(ErrorCode.DOCUMENT_NOT_FOUND);
        }

        docMapper.updateById(Document.builder().id(document.getId()).status("PARSING").updatedAt(LocalDateTime.now()).build());

        String text;
        try (InputStream inputStream = Files.newInputStream(Path.of(message.getFilePath()))) {
            text = switch (message.getFileType().toLowerCase()) {
                case "pdf" -> fileUtil.readPdf(inputStream);
                case "docx" -> fileUtil.readDocx(inputStream);
                case "txt", "md" -> fileUtil.readTxt(inputStream);
                default -> throw new BusinessException(ErrorCode.DOCUMENT_TYPE_ERROR);
            };
        } catch (IOException e) {
            markFailed(document.getId());
            throw new BusinessException(ErrorCode.DOCUMENT_READ_FAILED);
        }

        if (text == null || text.isBlank()) {
            markFailed(document.getId());
            throw new BusinessException(ErrorCode.DOCUMENT_IS_EMPTY);
        }

        if (OVERLAP >= CHUNK_SIZE) {
            markFailed(document.getId());
            throw new IllegalStateException("chunk overlap must be smaller than chunk size");
        }

        int textLen = text.length();
        int chunkCount = textLen <= CHUNK_SIZE
                ? 1
                : 1 + (int) Math.ceil((double) (textLen - CHUNK_SIZE) / (CHUNK_SIZE - OVERLAP));
        docMapper.updateById(Document.builder()
                .id(document.getId())
                .status("EMBEDDING")
                .chunkCount(chunkCount)
                .updatedAt(LocalDateTime.now())
                .build());

        int start = 0;
        int chunkIndex = 0;
        while (start < textLen) {
            int end = Math.min(start + CHUNK_SIZE, textLen);
            String content = text.substring(start, end);
            chunkProducer.send(ChunkMsgDTO.builder()
                    .documentId(document.getId())
                    .kBaseId(message.getKBaseId())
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

    private void markFailed(Long documentId) {
        docMapper.updateById(Document.builder()
                .id(documentId)
                .status("FAILED")
                .updatedAt(LocalDateTime.now())
                .build());
    }

    private void checkKBaseOwner(Long userId, Long kBaseId) {
        KnowledgeBase kb = kBaseMapper.selectByIdAndUserId(kBaseId, userId);
        if (kb == null) {
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_ACCESS_DENIED);
        }
    }
}
