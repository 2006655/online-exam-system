package com.exam.online.storage;

import com.exam.online.common.BizException;
import com.exam.online.config.StorageProperties;
import io.minio.BucketExistsArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.http.Method;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * MinIO 文件存储实现。对象名按 前缀/年月/UUID.ext 组织，避免同名覆盖。
 */
@Service
public class MinioFileStorageService implements FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(MinioFileStorageService.class);
    private static final Set<String> ALLOWED_EXT = Set.of("png", "jpg", "jpeg", "gif", "webp", "xlsx", "csv");

    private final MinioClient client;
    private final StorageProperties properties;
    private volatile boolean bucketReady = false;

    public MinioFileStorageService(MinioClient client, StorageProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    @Override
    public StoredObject upload(MultipartFile file, String prefix) {
        if (file == null || file.isEmpty()) {
            throw BizException.badRequest("上传文件不能为空");
        }
        try {
            return upload(file.getBytes(), file.getOriginalFilename(), file.getContentType(), prefix);
        } catch (java.io.IOException e) {
            throw BizException.badRequest("读取上传文件失败");
        }
    }

    @Override
    public StoredObject upload(byte[] data, String originalFilename, String contentType, String prefix) {
        if (data == null || data.length == 0) {
            throw BizException.badRequest("上传文件不能为空");
        }
        String original = originalFilename == null ? "file" : originalFilename;
        String ext = original.contains(".")
                ? original.substring(original.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
        if (!ALLOWED_EXT.contains(ext)) {
            throw BizException.badRequest("不支持的文件类型：" + ext);
        }
        ensureBucket();
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        String objectName = "%s/%s/%s.%s".formatted(prefix, date,
                UUID.randomUUID().toString().replace("-", ""), ext);
        try (var in = new java.io.ByteArrayInputStream(data)) {
            client.putObject(PutObjectArgs.builder()
                    .bucket(properties.getBucket())
                    .object(objectName)
                    .stream(in, data.length, -1)
                    .contentType(contentType == null ? "application/octet-stream" : contentType)
                    .build());
        } catch (Exception e) {
            log.error("MinIO 上传失败", e);
            throw new BizException(503, "文件存储服务不可用，请检查 MinIO 是否启动");
        }
        return new StoredObject(objectName, objectName, data.length);
    }

    @Override
    public String presignedUrl(String objectName) {
        if (objectName == null || objectName.isBlank()) {
            return null;
        }
        if (objectName.startsWith("http://") || objectName.startsWith("https://")) {
            return objectName;
        }
        try {
            return client.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(Method.GET)
                    .bucket(properties.getBucket())
                    .object(objectName)
                    .expiry(properties.getPresignedMinutes(), TimeUnit.MINUTES)
                    .build());
        } catch (Exception e) {
            log.warn("生成预签名 URL 失败: {}", e.getMessage());
            return null;
        }
    }

    @Override
    public boolean isAvailable() {
        try {
            ensureBucket();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void ensureBucket() {
        if (bucketReady) {
            return;
        }
        synchronized (this) {
            if (bucketReady) {
                return;
            }
            try {
                boolean exists = client.bucketExists(BucketExistsArgs.builder()
                        .bucket(properties.getBucket()).build());
                if (!exists) {
                    client.makeBucket(MakeBucketArgs.builder().bucket(properties.getBucket()).build());
                    log.info("已创建 MinIO 存储桶 {}", properties.getBucket());
                }
                bucketReady = true;
            } catch (Exception e) {
                log.warn("MinIO 不可用: {}", e.getMessage());
                throw new BizException(503, "文件存储服务不可用，请检查 MinIO 是否启动");
            }
        }
    }
}