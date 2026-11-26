package com.exam.online.storage;

import com.exam.online.common.BizException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * 文件存储抽象。当前实现为 MinIO，业务层只依赖该接口。
 */
public interface FileStorageService {

    record StoredObject(String objectName, String url, long size) {
    }

    StoredObject upload(byte[] data, String originalFilename, String contentType, String prefix);

    default StoredObject upload(MultipartFile file, String prefix) {
        if (file == null || file.isEmpty()) {
            throw BizException.badRequest("上传文件不能为空");
        }
        try {
            return upload(file.getBytes(), file.getOriginalFilename(), file.getContentType(), prefix);
        } catch (IOException e) {
            throw BizException.badRequest("读取上传文件失败");
        }
    }

    String presignedUrl(String objectName);

    boolean isAvailable();
}