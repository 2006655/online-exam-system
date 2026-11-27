package com.exam.online.controller;

import com.exam.online.common.PageResult;
import com.exam.online.common.Result;
import com.exam.online.dto.SubmitRequest;
import com.exam.online.security.SecurityUtils;
import com.exam.online.service.ExamService;
import com.exam.online.service.GradingService;
import com.exam.online.vo.PaperListItem;
import com.exam.online.vo.RecordListItem;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "05-在线考试")
@RestController
@RequestMapping("/api/exams")
public class ExamController {

    private final ExamService examService;

    public ExamController(ExamService examService) {
        this.examService = examService;
    }

    public record SaveAnswerRequest(Long questionId, String answer) {
    }

    @Operation(summary = "可参加的考试列表")
    @PreAuthorize("hasRole('STUDENT')")
    @GetMapping("/available")
    public Result<PageResult<PaperListItem>> available(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword) {
        return Result.ok(examService.availablePapers(page, size, keyword, SecurityUtils.currentUserId()));
    }

    @Operation(summary = "开始考试（同一试卷不可重复开考）")
    @PreAuthorize("hasRole('STUDENT')")
    @PostMapping("/{paperId}/start")
    public Result<ExamService.ExamSession> start(@PathVariable Long paperId) {
        return Result.ok(examService.start(paperId, SecurityUtils.currentUserId()));
    }

    @Operation(summary = "恢复答题现场（断线重连）")
    @PreAuthorize("hasRole('STUDENT')")
    @GetMapping("/sessions/{recordId}")
    public Result<ExamService.ExamSession> resume(@PathVariable Long recordId) {
        return Result.ok(examService.resume(recordId, SecurityUtils.currentUserId()));
    }

    @Operation(summary = "暂存单题答案")
    @PreAuthorize("hasRole('STUDENT')")
    @PutMapping("/sessions/{recordId}/answers")
    public Result<Void> saveAnswer(@PathVariable Long recordId,
                                  @RequestBody SaveAnswerRequest request) {
        examService.saveAnswer(recordId, request.questionId(), request.answer(),
                SecurityUtils.currentUserId());
        return Result.ok();
    }

    @Operation(summary = "交卷并自动判卷")
    @PreAuthorize("hasRole('STUDENT')")
    @PostMapping("/submit")
    public Result<GradingService.SubmitSummary> submit(@Valid @RequestBody SubmitRequest request) {
        return Result.ok(examService.submit(request, SecurityUtils.currentUserId()));
    }

    @Operation(summary = "我的考试记录")
    @PreAuthorize("hasRole('STUDENT')")
    @GetMapping("/records")
    public Result<PageResult<RecordListItem>> myRecords(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size) {
        return Result.ok(examService.myRecords(page, size, SecurityUtils.currentUserId()));
    }

    @Operation(summary = "成绩详情（含逐题得分）")
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER','ADMIN')")
    @GetMapping("/records/{recordId}/result")
    public Result<ExamService.ExamResult> result(@PathVariable Long recordId) {
        boolean teacher = !"STUDENT".equals(SecurityUtils.currentUser().role());
        return Result.ok(examService.result(recordId, SecurityUtils.currentUserId(), teacher));
    }
}