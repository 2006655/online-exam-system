package com.exam.online.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 按比例随机组卷请求：每个规则指定分类、题型、抽题数量与单题分值。
 * 服务端保证抽题不重复，且总分 = Σ(数量 × 分值)。
 */
public record RandomComposeRequest(
        @NotBlank(message = "试卷标题不能为空") @Size(max = 100) String title,
        @Size(max = 500) String description,
        @NotNull @Min(1) Integer durationMinutes,
        @NotNull @Min(1) Integer passScore,
        LocalDateTime startTime,
        LocalDateTime endTime,
        @NotEmpty(message = "至少配置一条抽题规则") @Valid List<Rule> rules) {

    public record Rule(@NotNull Long categoryId,
                       @NotBlank String type,
                       @NotNull @Min(1) Integer count,
                       @NotNull @Min(1) Integer score) {
    }
}