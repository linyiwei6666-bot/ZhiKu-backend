package org.example.zhiku.worker.service.Impl;

import org.example.zhiku.common.DTO.ChunkMsgDTO;
import org.example.zhiku.common.DTO.DocMsgDTO;
import org.example.zhiku.common.dao.DocMapper;
import org.example.zhiku.common.entity.Document;
import org.example.zhiku.common.enums.DocumentStatus;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.exception.BusinessException;
import org.example.zhiku.common.exception.UnrecoverableException;
import org.example.zhiku.common.service.FileStorageService;
import org.example.zhiku.worker.mq.producter.ChunkProducer;
import org.example.zhiku.worker.service.ToChunkService;
import org.example.zhiku.common.utils.FileUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.NoSuchFileException;
import java.time.LocalDateTime;
import java.util.Set;
@Service
public class ToChunkServiceImpl implements ToChunkService {
    private static final Set<String> ALLOWED_TYPES = Set.of("pdf", "docx", "txt", "md");

    @Value("${zhiku.chunk.chunk-size}")
    private int CHUNK_SIZE;
    @Value("${zhiku.chunk.overlap}")
    private int OVERLAP;
    private static final String INSUFFICIENT_TEXT_ERROR =
            "该文件可能是扫描件或图片型 PDF，当前只读取文字层、未做 OCR，几乎未抽出正文。请先转成可复制文字的 PDF，或 OCR 后再上传。";

    /** 页数达到该值且平均每页非空白字符过少时，视为扫描件/图片型 PDF */
    private static final int SCAN_DETECT_MIN_PAGES = 3;
    /** 页数较多时，平均每页至少应抽出的非空白字符数 */
    private static final int MIN_NON_WHITESPACE_PER_PAGE = 20;
    /** 文件达到该大小但有效文字极少时，视为图片型文档 */
    private static final long SCAN_DETECT_MIN_FILE_SIZE = 1_048_576L;
    /** 大文件至少应抽出的非空白字符数 */
    private static final int MIN_NON_WHITESPACE_FOR_LARGE_FILE = 200;

    @Autowired
    private DocMapper docMapper;
    @Autowired
    private FileUtil fileUtil;
    @Autowired
    private FileStorageService fileStorageService;
    @Autowired
    private ChunkProducer chunkProducer;
    @Override
    public Boolean toChunk(DocMsgDTO message) {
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
        if (filePath == null || filePath.isBlank()) {
            markFailed(document.getId(), "文件不存在");
            return true;
        }

        // 条件更新：并发删除已把状态改成 DELETING / DELETED 时不覆盖，直接确认消息结束解析
        int parsingRows = docMapper.updateStatusIfNotDeleting(
                document.getId(), DocumentStatus.PARSING.getCode(), LocalDateTime.now());
        if (parsingRows == 0) {
            return true;
        }

        String text;
        int pageCount = 0;
        try (InputStream inputStream = fileStorageService.open(filePath)) {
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
        } catch (BusinessException e) {
            if (e.getCode() == ErrorCode.STORAGE_FILE_NOT_FOUND.getCode()) {
                markFailed(document.getId(), "文件不存在");
                return true;
            }
            throw e;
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
        // 条件更新：解析期间文档被删除则不再进入 EMBEDDING，也不再发送切片
        int embeddingRows = docMapper.updateEmbeddingIfNotDeleting(
                document.getId(), DocumentStatus.EMBEDDING.getCode(), chunkCount, LocalDateTime.now());
        if (embeddingRows == 0) {
            return true;
        }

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
    private boolean isDeletingOrDeleted(String status) {
        return DocumentStatus.DELETING.getCode().equals(status)
                || DocumentStatus.DELETED.getCode().equals(status);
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
        // 只把仍在处理中（PENDING / PARSING / EMBEDDING）的文档标为 FAILED，不覆盖删除或已完成状态
        docMapper.markFailedIfProcessing(
                documentId, DocumentStatus.FAILED.getCode(), errorMessage, LocalDateTime.now());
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
