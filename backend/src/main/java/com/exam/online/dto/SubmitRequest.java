package com.exam.online.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 交卷请求。answers 只需包含作答过的题目，未作答题目按 0 分处理。
 */
public record SubmitRequest(
        @NotNull(message = "考试记录不能为空") Long recordId,
        @Valid @Size(max = 500) List<AnswerItem> answers) {

    public record AnswerItem(@NotNull Long questionId, String answer) {
    }
}