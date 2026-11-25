package com.exam.online.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 题目。options 以 JSON 文本存储，score 使用整数分以避免浮点误差。
 * 题干散列 stem_hash 建唯一索引，作为重复题干拦截的最后一道防线。
 */
@Data
@TableName("question")
public class Question {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long categoryId;

    /** SINGLE / MULTIPLE / JUDGE / FILL / SHORT */
    private String type;

    private String stem;

    /** [{"key":"A","content":"..."}] */
    private String options;

    private String answer;

    private String analysis;

    /** 主观题采分关键词，逗号分隔 */
    private String keywords;

    private Integer difficulty;

    private Integer score;

    private String stemHash;

    private String imageUrl;

    private Long createBy;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}