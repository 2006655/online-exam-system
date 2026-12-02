package com.exam.online.controller;

import com.exam.online.common.Result;
import com.exam.online.dto.PracticeAnswerRequest;
import com.exam.online.security.SecurityUtils;
import com.exam.online.service.PracticeService;
import com.exam.online.vo.PracticeFeedback;
import com.exam.online.vo.PracticeQuestion;
import com.exam.online.vo.PracticeStats;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 智能刷题：抽题、即时判分、个人统计。业务逻辑全部在 PracticeService。
 */
@Tag(name = "09-智能刷题")
@RestController
@RequestMapping("/api/practice")
public class PracticeController {

    private final PracticeService practiceService;

    public PracticeController(PracticeService practiceService) {
        this.practiceService = practiceService;
    }

    @Operation(summary = "随机取题（默认错题优先，不返回答案）")
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER','ADMIN')")
    @GetMapping("/questions")
    public Result<List<PracticeQuestion>> questions(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "5") int count,
            @RequestParam(defaultValue = "true") boolean wrongFirst) {
        return Result.ok(practiceService.pick(categoryId, type, count, wrongFirst,
                SecurityUtils.currentUserId()));
    }

    @Operation(summary = "提交单题作答并即时判分")
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER','ADMIN')")
    @PostMapping("/answers")
    public Result<PracticeFeedback> answer(@Valid @RequestBody PracticeAnswerRequest request) {
        return Result.ok(practiceService.answer(request.questionId(), request.answer(),
                SecurityUtils.currentUserId()));
    }

    @Operation(summary = "个人刷题统计（答题数、正确率、错题数）")
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER','ADMIN')")
    @GetMapping("/stats")
    public Result<PracticeStats> stats() {
        return Result.ok(practiceService.stats(SecurityUtils.currentUserId()));
    }
}