package com.exam.online.controller;

import com.exam.online.common.PageResult;
import com.exam.online.common.Result;
import com.exam.online.service.StatisticsService;
import com.exam.online.vo.StatisticsRow;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Tag(name = "07-数据统计")
@RestController
@RequestMapping("/api/statistics")
@PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
public class StatisticsController {

    private final StatisticsService statisticsService;

    public StatisticsController(StatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    @Operation(summary = "首页概览")
    @GetMapping("/overview")
    public Result<Map<String, Object>> overview() {
        return Result.ok(statisticsService.overview());
    }

    @Operation(summary = "按考试聚合统计（分页）")
    @GetMapping("/exams")
    public Result<PageResult<StatisticsRow>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) Long paperId) {
        return Result.ok(statisticsService.page(page, size, paperId));
    }

    @Operation(summary = "导出聚合统计 CSV")
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) Long paperId) {
        return csv(statisticsService.exportStatisticsCsv(paperId), "statistics.csv");
    }

    @Operation(summary = "导出成绩明细 CSV")
    @GetMapping("/records/export")
    public ResponseEntity<byte[]> exportRecords(@RequestParam(required = false) Long paperId) {
        return csv(statisticsService.exportRecordsCsv(paperId), "exam-records.csv");
    }

    private ResponseEntity<byte[]> csv(String content, String filename) {
        String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(content.getBytes(StandardCharsets.UTF_8));
    }
}