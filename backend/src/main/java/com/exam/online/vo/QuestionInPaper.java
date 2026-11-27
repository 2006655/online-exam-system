package com.exam.online.vo;

import lombok.Data;

/**
 * 试卷内的一道题。answer 仅在交卷后对考生可见，答题过程中由 service 置空。
 */
@Data
public class QuestionInPaper {

    private Long questionId;
    private Integer itemScore;
    private Integer sortNo;
    private String type;
    private String stem;
    private String options;
    private String answer;
    private String analysis;
    private String keywords;
    private String imageUrl;
    private Integer difficulty;
}