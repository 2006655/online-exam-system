package com.exam.online.service;

import com.exam.online.common.BizException;
import com.exam.online.storage.FileStorageService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件业务：图片 / 导入文件统一走 MinIO，返回对象名与可访问的预签名 URL。
 */
@Service
public class FileService {

    private final FileStorageService storageService;

    public FileService(FileStorageService storageService) {
        this.storageService = storageService;
    }

    public record UploadView(String objectName, String url, long size) {
    }

    public UploadView uploadImage(MultipartFile file) {
        if (file.getContentType() == null || !file.getContentType().startsWith("image/")) {
            throw BizException.badRequest("仅支持图片文件");
        }
        FileStorageService.StoredObject stored = storageService.upload(file, "questions");
        return new UploadView(stored.objectName(), storageService.presignedUrl(stored.objectName()),
                stored.size());
    }

    public String presignedUrl(String objectName) {
        String url = storageService.presignedUrl(objectName);
        if (url == null) {
            throw BizException.notFound("文件不存在或存储服务不可用");
        }
        return url;
    }

    public boolean available() {
        return storageService.isAvailable();
    }
}