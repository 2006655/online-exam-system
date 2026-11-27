package com.exam.online.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 考试记录列表项。
 */
@Data
public class RecordListItem {

    private Long id;
    private Long paperId;
    private String paperTitle;
    private Integer paperTotalScore;
    private Integer passScore;
    private Long userId;
    private String username;
    private String realName;
    private String status;
    private LocalDateTime startTime;
    private LocalDateTime deadline;
    private LocalDateTime submitTime;
    private Integer objectiveScore;
    private Integer subjectiveScore;
    private Integer totalScore;
    private Boolean passed;
    private Integer durationSeconds;
    private Boolean autoGraded;
    private LocalDateTime gradedTime;
}