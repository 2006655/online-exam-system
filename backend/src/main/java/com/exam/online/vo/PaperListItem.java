package com.exam.online.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 试卷列表项。学生视角附带自己的考试记录状态，避免前端再发一次请求。
 */
@Data
public class PaperListItem {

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
    private Long recordId;
    private String recordStatus;
    private Integer myScore;
}