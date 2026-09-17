package org.example.zhiku.DTO;

import java.io.IOException;
import java.io.InputStream;

@FunctionalInterface
public interface DocumentReader {
    String read(InputStream inputStream) throws IOException;
}