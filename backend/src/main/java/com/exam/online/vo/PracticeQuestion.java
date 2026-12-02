package com.exam.online.vo;

import lombok.Data;

/**
 * 刷题题目：只下发作答所需字段，标准答案与解析在提交作答后由反馈接口返回。
 */
@Data
public class PracticeQuestion {

    private Long questionId;
    private Long categoryId;
    private String type;
    private String stem;
    private String options;
    private String imageUrl;
    private Integer difficulty;
    private Integer score;

    /** 是否来自错题本（错题优先时置为 true）。 */
    private Boolean fromWrongBook;
}