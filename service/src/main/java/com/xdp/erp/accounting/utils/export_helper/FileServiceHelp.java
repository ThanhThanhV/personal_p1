package com.xdp.erp.accounting.utils.export_helper;

import com.xdp.erp.accounting.utils.ResourceToMultipartFile;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.service.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Log4j2
public class FileServiceHelp {
    final StorageService storageService;
    public MultipartFile getMultipartFile(MultipartFile file, String pathFile) throws IOException {
        return getMultipartFile(0L, "system", file, pathFile, null, null);
    }

    public MultipartFile getMultipartFile(Long cid, String uid, MultipartFile file,
                                          String pathFile, String fileName, String storageFileId) throws IOException {
        if (ObjectUtils.isNotEmpty(storageFileId)) {
            try {
                log.info("Download file from storage with id: {}", storageFileId);
                log.info("CID: {}, UID: {}", cid, uid);
                byte[] bytes = storageService.download(cid, uid, storageFileId);
                fileName = Optional.ofNullable(fileName).orElse("ZimJi");
                log.info("fileName: {}", fileName);
                return new ByteArrayMultipartFile(bytes, fileName);
            } catch (Exception e) {
                throw new BusinessException(e.getMessage());
            }
        } else if (file != null && !file.isEmpty()) {
            return file;
        } else if (ObjectUtils.isNotEmpty(pathFile)) {
            Resource resource = new ClassPathResource(pathFile);
            if (resource.exists()) {
                return new ResourceToMultipartFile(resource);
            } else {
                throw new IOException("File không tồn tại trong resources");
            }
        } else {
            throw new IOException("File không hợp lệ");
        }
    }

}
