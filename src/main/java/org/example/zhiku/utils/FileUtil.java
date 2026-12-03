package org.example.zhiku.utils;

import jodd.io.IOUtil;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.util.IOUtils;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.time.LocalDateTime;

@Component
public class FileUtil {
    @Value("${file.storage.base_path}")
    private String basepath;

    public Path CreDir(String dirname){
        Path path = Paths.get(
                basepath  + dirname
        );

        try {
            //会自动判断文件夹是否存在
            Files.createDirectories(path);
            return path;
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.DIR_CRE_ERROR);
        }
    }

    public Path saveFile(String path, String filename, MultipartFile multipartFile){
        Path directory = CreDir(path);
        Path filepath = directory.resolve(filename).normalize();
        if (!filepath.getParent().equals(directory)) {
            throw new BusinessException(ErrorCode.DOCUMENT_SERVE_FAILED);
        }
        try {
            multipartFile.transferTo(filepath);
            return filepath;
        }catch (IOException e){
            throw new BusinessException(ErrorCode.DOCUMENT_SERVE_FAILED);
        }
    }

    public String getFileExtension(String filename) {
        String name = filename == null ? "" : filename.trim();
        int dot = name.lastIndexOf('.');
        if (dot <= 0 || dot == name.length() - 1) {
            throw new BusinessException(ErrorCode.DOCUMENT_TYPE_ERROR);
        }
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public static final class PdfExtractResult {
        private final String text;
        private final int pageCount;

        public PdfExtractResult(String text, int pageCount) {
            this.text = text == null ? "" : text;
            this.pageCount = pageCount;
        }

        public String getText() {
            return text;
        }

        public int getPageCount() {
            return pageCount;
        }
    }

    public static int countNonWhitespace(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            if (!Character.isWhitespace(text.charAt(i))) {
                count++;
            }
        }
        return count;
    }

    public PdfExtractResult extractPdf(InputStream inputStream) throws IOException {
        try (PDDocument document = Loader.loadPDF(inputStream.readAllBytes())) {
            PDFTextStripper stripper = new PDFTextStripper();
            return new PdfExtractResult(stripper.getText(document), document.getNumberOfPages());
        }
    }

    public String readPdf(InputStream inputStream) throws IOException {
        return extractPdf(inputStream).getText();
    }

    public String readDocx(InputStream inputStream) throws IOException {

        try (XWPFDocument document = new XWPFDocument(inputStream)) {

            XWPFWordExtractor extractor = new XWPFWordExtractor(document);

            return extractor.getText();
        }
    }

    public String readTxt(InputStream inputStream) throws IOException{
        return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
    }
}
