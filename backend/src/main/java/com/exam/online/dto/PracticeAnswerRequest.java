package com.exam.online.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 刷题作答请求：单题提交，服务端即时判分。
 */
public record PracticeAnswerRequest(@NotNull(message = "题目 ID 不能为空") Long questionId,
                                    @NotBlank(message = "答案不能为空") String answer) {
}