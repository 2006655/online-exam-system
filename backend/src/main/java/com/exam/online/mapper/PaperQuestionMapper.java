package com.exam.online.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.exam.online.entity.PaperQuestion;
import com.exam.online.vo.QuestionInPaper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface PaperQuestionMapper extends BaseMapper<PaperQuestion> {

    /** 一次联表查出试卷全部题目，供答题页与判卷使用（避免逐题查询）。 */
    @Select("""
            SELECT pq.question_id, pq.score AS item_score, pq.sort_no,
                   q.type, q.stem, q.options, q.answer, q.analysis, q.keywords, q.image_url, q.difficulty
            FROM exam_paper_question pq
            JOIN question q ON q.id = pq.question_id
            WHERE pq.paper_id = #{paperId}
            ORDER BY pq.sort_no
            """)
    List<QuestionInPaper> selectQuestionsOfPaper(@Param("paperId") Long paperId);
}