package com.exam.online.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 一次考试记录（一个考生对一份试卷只允许一条）。
 */
@Data
@TableName("exam_record")
public class ExamRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long paperId;

    private Long userId;

    /** ONGOING / SUBMITTED / GRADING / FINISHED */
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

    private Long gradedBy;

    private LocalDateTime gradedTime;

    private LocalDateTime createTime;
}