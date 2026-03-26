package com.xdp.erp.accounting.utils;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.lang.NonNull;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.net.URLConnection;
import java.util.Objects;

public class ResourceToMultipartFile implements MultipartFile {
    static Logger LOGGER = LoggerFactory.getLogger(ResourceToMultipartFile.class);

    final Resource resource;
    final String contentType;

    public ResourceToMultipartFile(Resource resource) {
        this.resource = resource;
        this.contentType = URLConnection.guessContentTypeFromName(resource.getFilename()) != null
                ? URLConnection.guessContentTypeFromName(resource.getFilename())
                : "application/octet-stream";
    }

    @Override
    @NonNull
    public String getName() {
        return Objects.requireNonNull(resource.getFilename());
    }

    @Override
    public String getOriginalFilename() {
        return resource.getFilename();
    }

    @Override
    public String getContentType() {
        return contentType;
    }

    @Override
    public boolean isEmpty() {
        try {
            return resource.contentLength() == 0;
        } catch (IOException e) {
            LOGGER.error(e.getMessage());
            return true;
        }
    }

    @Override
    public long getSize() {
        try {
            return resource.contentLength();
        } catch (IOException e) {
            LOGGER.error(e.getMessage());
            return 0;
        }
    }

    @Override
    @NonNull
    public byte[] getBytes() throws IOException {
        InputStream inputStream = resource.getInputStream();
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] data = new byte[1024];
        int nRead;
        while ((nRead = inputStream.read(data, 0, data.length)) != -1) {
            buffer.write(data, 0, nRead);
        }
        return buffer.toByteArray();
    }

    @Override
    @NonNull
    public InputStream getInputStream() throws IOException {
        return resource.getInputStream();
    }

    @Override
    public void transferTo(@NonNull File dest) throws IOException, IllegalStateException {
        try (InputStream inputStream = resource.getInputStream();
             OutputStream outputStream = new FileOutputStream(dest)) {
            byte[] buffer = new byte[1024];
            int length;
            while ((length = inputStream.read(buffer)) > 0) {
                outputStream.write(buffer, 0, length);
            }
        }
    }

}
