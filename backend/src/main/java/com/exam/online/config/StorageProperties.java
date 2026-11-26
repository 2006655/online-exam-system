package com.exam.online.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * MinIO 存储配置，全部通过环境变量注入，仓库内只保留本地开发占位值。
 */
@Component
@ConfigurationProperties(prefix = "exam.storage")
public class StorageProperties {

    private String endpoint = "http://127.0.0.1:9000";
    private String accessKey;
    private String secretKey;
    private String bucket = "exam-files";
    /** 预签名 URL 有效期（分钟）。 */
    private int presignedMinutes = 60;

    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    public String getAccessKey() {
        return accessKey;
    }

    public void setAccessKey(String accessKey) {
        this.accessKey = accessKey;
    }

    public String getSecretKey() {
        return secretKey;
    }

    public void setSecretKey(String secretKey) {
        this.secretKey = secretKey;
    }

    public String getBucket() {
        return bucket;
    }

    public void setBucket(String bucket) {
        this.bucket = bucket;
    }

    public int getPresignedMinutes() {
        return presignedMinutes;
    }

    public void setPresignedMinutes(int presignedMinutes) {
        this.presignedMinutes = presignedMinutes;
    }
}