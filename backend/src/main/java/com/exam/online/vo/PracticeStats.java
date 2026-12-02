package com.exam.online.vo;

/**
 * 个人刷题统计：答题数、正确数、正确率（整数百分比）与错题本数量。
 */
public record PracticeStats(long answered, long correct, int accuracy, long wrongCount) {
}