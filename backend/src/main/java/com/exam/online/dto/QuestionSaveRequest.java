package com.exam.online.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 新增 / 修改题目请求。score 为整数分，避免小数分产生浮点误差。
 */
public record QuestionSaveRequest(
        @NotNull(message = "分类不能为空") Long categoryId,
        @NotBlank(message = "题型不能为空") String type,
        @NotBlank(message = "题干不能为空") @Size(max = 1000, message = "题干过长") String stem,
        List<Option> options,
        @NotBlank(message = "答案不能为空") @Size(max = 500) String answer,
        @Size(max = 1000) String analysis,
        @Size(max = 255) String keywords,
        @Min(1) @Max(5) Integer difficulty,
        @NotNull(message = "分值不能为空") @Min(1) @Max(100) Integer score,
        String imageUrl) {

    public record Option(String key, String content) {
    }
}