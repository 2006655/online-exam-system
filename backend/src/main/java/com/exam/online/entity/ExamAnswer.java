package com.exam.online.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 答题明细。score / fullScore 均为整数，判分过程不引入浮点运算。
 */
@Data
@TableName("exam_answer")
public class ExamAnswer {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long recordId;

    private Long questionId;

    private String answer;

    private Integer score;

    private Integer fullScore;

    private Boolean correct;

    private Boolean graded;

    private String comment;
}