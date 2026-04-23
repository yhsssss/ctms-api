package com.ctms.infrastructure.storage;

import com.ctms.common.exception.BusinessException;
import com.ctms.common.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.util.UUID;

@Slf4j
@Service
public class LocalStorageService implements StorageService {

    private final Path basePath;

    public LocalStorageService(@Value("${storage.local.base-path}") String basePath) {
        this.basePath = Paths.get(basePath).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.basePath);
        } catch (IOException e) {
            throw new IllegalStateException("Storage directory initialization failed", e);
        }
    }

    @Override
    public String store(MultipartFile file, String subDirectory) {
        try {
            Path dir = basePath.resolve(subDirectory);
            Files.createDirectories(dir);

            String extension = getExtension(file.getOriginalFilename());
            String storedName = UUID.randomUUID() + extension;
            Path target = dir.resolve(storedName);
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);

            return subDirectory + "/" + storedName;
        } catch (IOException e) {
            log.error("File store failed", e);
            throw new BusinessException(ErrorCode.FILE_UPLOAD_FAILED);
        }
    }

    @Override
    public byte[] load(String filePath) {
        try {
            return Files.readAllBytes(basePath.resolve(filePath));
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
        }
    }

    @Override
    public void delete(String filePath) {
        try {
            Files.deleteIfExists(basePath.resolve(filePath));
        } catch (IOException e) {
            log.warn("File delete failed: {}", filePath);
        }
    }

    private String getExtension(String filename) {
        if (filename == null || !filename.contains(".")) return "";
        return filename.substring(filename.lastIndexOf("."));
    }
}
