package com.exam.online.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 试卷详情。学生答题时 questions 中的 answer / analysis 会被清空。
 */
@Data
public class PaperDetail {

    private Long id;
    private String title;
    private String description;
    private Integer durationMinutes;
    private Integer totalScore;
    private Integer questionCount;
    private Integer passScore;
    private String status;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private List<QuestionInPaper> questions;
}