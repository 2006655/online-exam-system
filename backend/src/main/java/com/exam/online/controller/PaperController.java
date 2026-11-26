package com.exam.online.controller;

import com.exam.online.common.PageResult;
import com.exam.online.common.Result;
import com.exam.online.dto.PaperComposeRequest;
import com.exam.online.dto.RandomComposeRequest;
import com.exam.online.entity.ExamPaper;
import com.exam.online.security.SecurityUtils;
import com.exam.online.service.PaperService;
import com.exam.online.vo.PaperDetail;
import com.exam.online.vo.PaperListItem;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "04-试卷管理")
@RestController
@RequestMapping("/api/papers")
public class PaperController {

    private final PaperService paperService;

    public PaperController(PaperService paperService) {
        this.paperService = paperService;
    }

    @Operation(summary = "试卷分页（教师看全部，学生只看已发布）")
    @GetMapping
    public Result<PageResult<PaperListItem>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword) {
        boolean teacher = !"STUDENT".equals(SecurityUtils.currentUser().role());
        String effectiveStatus = teacher ? status : "PUBLISHED";
        return Result.ok(paperService.page(page, size, effectiveStatus, keyword,
                SecurityUtils.currentUserId()));
    }

    @Operation(summary = "试卷详情（含标准答案，仅教师/管理员）")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @GetMapping("/{id}")
    public Result<PaperDetail> detail(@PathVariable Long id) {
        return Result.ok(paperService.detail(id));
    }

    @Operation(summary = "手工组卷")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @PostMapping("/compose")
    public Result<ExamPaper> compose(@Valid @RequestBody PaperComposeRequest request) {
        return Result.ok(paperService.compose(request, SecurityUtils.currentUserId()));
    }

    @Operation(summary = "按比例随机组卷")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @PostMapping("/random")
    public Result<ExamPaper> randomCompose(@Valid @RequestBody RandomComposeRequest request) {
        return Result.ok(paperService.randomCompose(request, SecurityUtils.currentUserId()));
    }

    @Operation(summary = "重新组卷（仅草稿）")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @PutMapping("/{id}/compose")
    public Result<ExamPaper> recompose(@PathVariable Long id,
                                       @Valid @RequestBody PaperComposeRequest request) {
        return Result.ok(paperService.recompose(id, request));
    }

    @Operation(summary = "发布试卷")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @PostMapping("/{id}/publish")
    public Result<Void> publish(@PathVariable Long id) {
        paperService.changeStatus(id, "PUBLISHED");
        return Result.ok();
    }

    @Operation(summary = "关闭试卷")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @PostMapping("/{id}/close")
    public Result<Void> close(@PathVariable Long id) {
        paperService.changeStatus(id, "CLOSED");
        return Result.ok();
    }

    @Operation(summary = "删除试卷（有考试记录时拒绝）")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        paperService.delete(id);
        return Result.ok();
    }
}