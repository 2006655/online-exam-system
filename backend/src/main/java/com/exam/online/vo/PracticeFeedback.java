package com.exam.online.vo;

/**
 * 刷题反馈：判分结果与标准答案、解析，仅在一次作答提交后返回。
 */
public record PracticeFeedback(Long questionId, boolean correct, int score, int fullScore,
                               String correctAnswer, String analysis, String comment,
                               PracticeStats stats) {
}