package com.exam.online.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 试卷（考试）。
 */
@Data
@TableName("exam_paper")
public class ExamPaper {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;

    private String description;

    private Integer durationMinutes;

    private Integer totalScore;

    private Integer questionCount;

    private Integer passScore;

    /** DRAFT / PUBLISHED / CLOSED */
    private String status;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private Long createBy;

    @TableLogic
    private Integer deleted;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}