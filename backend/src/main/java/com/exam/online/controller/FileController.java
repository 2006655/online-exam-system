package com.exam.online.controller;

import com.exam.online.common.Result;
import com.exam.online.service.FileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "08-文件存储")
@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    @Operation(summary = "上传题干图片（MinIO）")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @PostMapping(value = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<FileService.UploadView> uploadImage(@RequestPart("file") MultipartFile file) {
        return Result.ok(fileService.uploadImage(file));
    }

    @Operation(summary = "获取文件临时访问地址")
    @GetMapping("/url")
    public Result<String> url(@RequestParam String objectName) {
        return Result.ok(fileService.presignedUrl(objectName));
    }

    @Operation(summary = "存储服务健康检查")
    @GetMapping("/health")
    public Result<Boolean> health() {
        return Result.ok(fileService.available());
    }
}