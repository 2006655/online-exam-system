package com.exam.online.vo;

import lombok.Data;

/**
 * 题目列表项（题库管理页使用，含标准答案，仅教师/管理员可见）。
 */
@Data
public class QuestionListItem {

    private Long id;
    private Long categoryId;
    private String categoryName;
    private String type;
    private String stem;
    private String options;
    private String answer;
    private String analysis;
    private String keywords;
    private Integer difficulty;
    private Integer score;
    private String imageUrl;
}