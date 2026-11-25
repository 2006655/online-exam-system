package com.exam.online.controller;

import com.exam.online.common.PageResult;
import com.exam.online.common.Result;
import com.exam.online.dto.ImportResult;
import com.exam.online.dto.QuestionSaveRequest;
import com.exam.online.entity.Question;
import com.exam.online.security.SecurityUtils;
import com.exam.online.service.QuestionService;
import com.exam.online.vo.QuestionListItem;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

@Tag(name = "03-题库管理")
@RestController
@RequestMapping("/api/questions")
public class QuestionController {

    private final QuestionService questionService;

    public QuestionController(QuestionService questionService) {
        this.questionService = questionService;
    }

    @Operation(summary = "题目分页查询")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @GetMapping
    public Result<PageResult<QuestionListItem>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Integer difficulty,
            @RequestParam(required = false) String keyword) {
        return Result.ok(questionService.page(page, size, categoryId, type, difficulty, keyword));
    }

    @Operation(summary = "题目详情")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @GetMapping("/{id}")
    public Result<Question> detail(@PathVariable Long id) {
        return Result.ok(questionService.detail(id));
    }

    @Operation(summary = "新增题目")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @PostMapping
    public Result<Question> create(@Valid @RequestBody QuestionSaveRequest request) {
        return Result.ok(questionService.create(request, SecurityUtils.currentUserId()));
    }

    @Operation(summary = "修改题目")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @PutMapping("/{id}")
    public Result<Question> update(@PathVariable Long id, @Valid @RequestBody QuestionSaveRequest request) {
        return Result.ok(questionService.update(id, request));
    }

    @Operation(summary = "删除题目（被试卷引用时拒绝）")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        questionService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "批量导入（xlsx/csv，列顺序见模板）")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<ImportResult> importQuestions(@RequestPart("file") MultipartFile file,
                                                @RequestParam(required = false) Long defaultCategoryId) {
        return Result.ok(questionService.importQuestions(file, defaultCategoryId,
                SecurityUtils.currentUserId()));
    }

    @Operation(summary = "下载 CSV 导入模板")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @GetMapping("/template")
    public ResponseEntity<byte[]> template() {
        byte[] body = questionService.importTemplate().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=question-import-template.csv")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(body);
    }
}