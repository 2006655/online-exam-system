package com.exam.online.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.exam.online.entity.ExamAnswer;
import com.exam.online.vo.AnswerDetail;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AnswerMapper extends BaseMapper<ExamAnswer> {

    /** 交卷判卷与成绩详情共用：一次联表取回答题信息（避免逐题查询）。 */
    @Select("""
            SELECT a.id, a.record_id, a.question_id, a.answer, a.score, a.full_score, a.correct,
                   a.graded, a.comment, q.type, q.stem, q.options, q.answer AS standard_answer,
                   q.analysis, q.keywords, pq.sort_no
            FROM exam_answer a
            JOIN question q ON q.id = a.question_id
            LEFT JOIN exam_paper_question pq ON pq.question_id = a.question_id AND pq.paper_id = #{paperId}
            WHERE a.record_id = #{recordId}
            ORDER BY pq.sort_no
            """)
    List<AnswerDetail> selectAnswerDetails(@Param("recordId") Long recordId, @Param("paperId") Long paperId);

    /** 一次性写入全部题目的判分结果，交卷只产生 1 条 DELETE + 1 条 INSERT。 */
    @Insert("""
            <script>
            INSERT INTO exam_answer (record_id, question_id, answer, score, full_score, correct, graded, comment)
            VALUES
            <foreach collection="list" item="a" separator=",">
                (#{a.recordId}, #{a.questionId}, #{a.answer}, #{a.score}, #{a.fullScore},
                 #{a.correct}, #{a.graded}, #{a.comment})
            </foreach>
            </script>
            """)
    int batchInsert(@Param("list") List<ExamAnswer> list);

    /** 待人工复核的题目数（主观题未配置采分点时会产生）。 */
    @Select("SELECT COUNT(*) FROM exam_answer WHERE record_id = #{recordId} AND graded = 0")
    long countUngraded(@Param("recordId") Long recordId);
}