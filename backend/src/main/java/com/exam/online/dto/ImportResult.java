package com.exam.online.dto;

import java.util.List;

/**
 * 批量导入结果。
 */
public record ImportResult(Long taskId, int total, int success, int failed, int duplicate,
                           long costMillis, List<String> errors) {
}