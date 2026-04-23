package com.ctms.infrastructure.storage;

import org.springframework.web.multipart.MultipartFile;

public interface StorageService {

    /**
     * @return 저장된 파일의 상대 경로 (DB 저장용)
     */
    String store(MultipartFile file, String subDirectory);

    byte[] load(String filePath);

    void delete(String filePath);
}
