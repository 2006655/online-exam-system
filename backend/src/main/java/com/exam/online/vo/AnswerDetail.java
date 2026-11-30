package com.exam.online.vo;

import lombok.Data;

/**
 * 答题明细 + 题目信息（判卷页、成绩详情页共用）。
 */
@Data
public class AnswerDetail {

    private Long id;
    private Long recordId;
    private Long questionId;
    private String answer;
    private Integer score;
    private Integer fullScore;
    private Boolean correct;
    private Boolean graded;
    private String comment;
    private String type;
    private String stem;
    private String options;
    private String standardAnswer;
    private String analysis;
    private String keywords;
    private Integer sortNo;
}