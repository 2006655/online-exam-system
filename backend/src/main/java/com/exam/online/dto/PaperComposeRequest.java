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
 * 手工组卷请求：题目与分值由教师显式指定，服务端校验总分与重复题。
 */
public record PaperComposeRequest(
        @NotBlank(message = "试卷标题不能为空") @Size(max = 100) String title,
        @Size(max = 500) String description,
        @NotNull @Min(1) Integer durationMinutes,
        @NotNull @Min(1) Integer passScore,
        LocalDateTime startTime,
        LocalDateTime endTime,
        @NotEmpty(message = "试卷至少包含一道题") @Valid List<Item> questions) {

    public record Item(@NotNull Long questionId,
                       @NotNull @Min(1) Integer score,
                       Integer sortNo) {
    }
}