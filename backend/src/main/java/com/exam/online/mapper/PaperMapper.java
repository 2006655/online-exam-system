package com.exam.online.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.exam.online.entity.ExamPaper;
import com.exam.online.vo.PaperListItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PaperMapper extends BaseMapper<ExamPaper> {

    /** 试卷列表（联表本人考试记录，固定 2 条 SQL：count + 分页）。 */
    @Select("""
            <script>
            SELECT p.id, p.title, p.description, p.duration_minutes, p.total_score, p.question_count,
                   p.pass_score, p.status, p.start_time, p.end_time,
                   r.id AS record_id, r.status AS record_status, r.total_score AS my_score
            FROM exam_paper p
            LEFT JOIN exam_record r ON r.paper_id = p.id AND r.user_id = #{userId}
            <where>
                p.deleted = 0
                <if test="status != null and status != ''"> AND p.status = #{status} </if>
                <if test="keyword != null and keyword != ''">
                    AND p.title LIKE CONCAT('%', #{keyword}, '%')
                </if>
            </where>
            ORDER BY p.id DESC
            </script>
            """)
    IPage<PaperListItem> selectPaperPage(Page<PaperListItem> page,
                                         @Param("userId") Long userId,
                                         @Param("status") String status,
                                         @Param("keyword") String keyword);
}