package org.example.zhiku.common.service;

import java.io.InputStream;

public interface FileStorageService {
    public void ensureBucket();
    public String upload(String objectKey, InputStream inputStream, long size, String contentType);
    public InputStream open(String ossUrl);
    public void delete(String ossUrl);
}
