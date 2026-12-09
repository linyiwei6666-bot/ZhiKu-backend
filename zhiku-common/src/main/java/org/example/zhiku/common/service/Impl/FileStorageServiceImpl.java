package org.example.zhiku.common.service.Impl;

import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.errors.ErrorResponseException;
import jakarta.annotation.PostConstruct;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.exception.BusinessException;
import org.example.zhiku.common.service.FileStorageService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
public class FileStorageServiceImpl implements FileStorageService {

    private final MinioClient minioClient;

    @Value("${minio.bucket}")
    private String bucket;

    @Value("${file.storage.base_path}")
    private String localBasePath;

    public FileStorageServiceImpl(MinioClient minioClient) {
        this.minioClient = minioClient;
    }

    @PostConstruct  //在Bean创建完成后自动执行一次
    public void ensureBucket(){
        try {
            boolean exists = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
            if (!exists) {
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            }
        }catch (Exception e){
            throw new BusinessException(ErrorCode.MINIO_BUCKET_CREATE_ERROR);
        }
    }

    public String upload(String objectKey, InputStream inputStream, long size, String contentType){
        try {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucket)
                            .object(objectKey)
                            .stream(inputStream, size, -1)
                            .contentType(contentType == null ? "application/octet-stream" : contentType)
                            .build()
            );
        }catch (Exception e){
                throw new BusinessException(ErrorCode.MINIO_UPLOAD_ERROR);
        }
        return objectKey;
    }

    public InputStream open(String ossUrl) {
        try {
            if (isLocalPath(ossUrl)) {
                return Files.newInputStream(Paths.get(ossUrl));
            }
            return minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(bucket)
                            .object(ossUrl)
                            .build()
            );
        } catch (NoSuchFileException e) {
            throw new BusinessException(ErrorCode.STORAGE_FILE_NOT_FOUND);
        } catch (ErrorResponseException e) {
            String code = e.errorResponse() != null ? e.errorResponse().code() : null;
            if ("NoSuchKey".equals(code) || "NoSuchObject".equals(code)) {
                throw new BusinessException(ErrorCode.STORAGE_FILE_NOT_FOUND);
            }
            throw new BusinessException(ErrorCode.MINIO_OPEN_ERROR);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.MINIO_OPEN_ERROR);
        }
    }

    public void delete(String ossUrl){
        try {
            if (ossUrl == null || ossUrl.isBlank()) {
                return;
            }
            if (isLocalPath(ossUrl)) {
                Path path = Paths.get(ossUrl);
                Files.deleteIfExists(path);
                return;
            }
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(bucket)
                            .object(ossUrl)
                            .build()
            );
        }catch (Exception e){
            throw new BusinessException(ErrorCode.MINIO_DELETE_ERROR);
        }

    }

    public boolean isLocalPath(String ossUrl) {
        if (ossUrl == null || ossUrl.isBlank()) {
            return false;
        }
        if (localBasePath != null && !localBasePath.isBlank()
                && ossUrl.startsWith(localBasePath)) {
            return true;
        }
        return ossUrl.length() >= 3
                && Character.isLetter(ossUrl.charAt(0))
                && ossUrl.charAt(1) == ':'
                && (ossUrl.charAt(2) == '\\' || ossUrl.charAt(2) == '/');
    }
}