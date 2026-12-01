package com.exam.online.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 按考试聚合的统计数据。
 */
@Data
public class StatisticsRow {

    private Long paperId;
    private String title;
    private Integer totalScore;
    private Integer passScore;
    private Long recordCount;
    private Long finishedCount;
    private Long passCount;
    /** 平均分由 MySQL AVG 计算，使用 BigDecimal 接收以避免二进制浮点误差。 */
    private BigDecimal avgScore;
    private Integer maxScore;
    private Integer minScore;
    /** 及格率（整数百分比，由 service 计算）。 */
    private Integer passRate;
}