package com.exam.online.controller;

import com.exam.online.common.PageResult;
import com.exam.online.common.Result;
import com.exam.online.dto.GradeRequest;
import com.exam.online.security.SecurityUtils;
import com.exam.online.service.ExamService;
import com.exam.online.service.GradingService;
import com.exam.online.service.StatisticsService;
import com.exam.online.vo.RecordListItem;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "06-判卷")
@RestController
@RequestMapping("/api/grading")
@PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
public class GradingController {

    private final GradingService gradingService;
    private final StatisticsService statisticsService;
    private final ExamService examService;

    public GradingController(GradingService gradingService, StatisticsService statisticsService,
                             ExamService examService) {
        this.gradingService = gradingService;
        this.statisticsService = statisticsService;
        this.examService = examService;
    }

    @Operation(summary = "待判卷 / 已判卷记录分页")
    @GetMapping("/records")
    public Result<PageResult<RecordListItem>> records(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) Long paperId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword) {
        return Result.ok(statisticsService.records(page, size, paperId, status, keyword, null));
    }

    @Operation(summary = "答卷详情（逐题得分与评语）")
    @GetMapping("/records/{recordId}")
    public Result<ExamService.ExamResult> detail(@PathVariable Long recordId) {
        return Result.ok(examService.result(recordId, SecurityUtils.currentUserId(), true));
    }

    @Operation(summary = "AI 重新判卷（规则引擎，可配置大模型）")
    @PostMapping("/records/{recordId}/ai-regrade")
    public Result<GradingService.SubmitSummary> aiRegrade(@PathVariable Long recordId) {
        return Result.ok(gradingService.regradeByAi(recordId));
    }

    @Operation(summary = "教师人工复核给分")
    @PostMapping("/records/{recordId}/manual")
    public Result<GradingService.SubmitSummary> manual(@PathVariable Long recordId,
                                                       @Valid @RequestBody GradeRequest request) {
        return Result.ok(gradingService.manualGrade(recordId, request, SecurityUtils.currentUserId()));
    }
}