package com.exam.online.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 人工复判请求：对主观题逐题给分（0 ≤ score ≤ fullScore 由 service 校验）。
 */
public record GradeRequest(@NotEmpty @Valid List<Item> items) {

    public record Item(@NotNull Long answerId,
                       @NotNull @Min(0) Integer score,
                       @Size(max = 500) String comment) {
    }
}