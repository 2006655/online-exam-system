package com.exam.online.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 试卷—题目关联，记录该题在本卷中的分值（整数）与题序。
 */
@Data
@TableName("exam_paper_question")
public class PaperQuestion {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long paperId;

    private Long questionId;

    private Integer score;

    private Integer sortNo;

    public static PaperQuestion of(Long paperId, Long questionId, Integer score, Integer sortNo) {
        PaperQuestion pq = new PaperQuestion();
        pq.setPaperId(paperId);
        pq.setQuestionId(questionId);
        pq.setScore(score);
        pq.setSortNo(sortNo);
        return pq;
    }
}