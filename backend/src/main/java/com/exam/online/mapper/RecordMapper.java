package com.exam.online.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.exam.online.entity.ExamRecord;
import com.exam.online.vo.RecordListItem;
import com.exam.online.vo.StatisticsRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 考试记录 Mapper。统计相关 SQL 均为“一次聚合查询”，条数与记录数无关。
 */
@Mapper
public interface RecordMapper extends BaseMapper<ExamRecord> {

    /** 成绩/监考列表分页：联表试卷与用户，固定 1 条 count + 1 条分页查询。 */
    @Select("""
            <script>
            SELECT r.id, r.paper_id, p.title AS paper_title, p.total_score AS paper_total_score,
                   p.pass_score, r.user_id, u.username, u.real_name, r.status, r.start_time,
                   r.deadline, r.submit_time, r.objective_score, r.subjective_score, r.total_score,
                   r.passed, r.duration_seconds, r.auto_graded, r.graded_time
            FROM exam_record r
            JOIN exam_paper p ON p.id = r.paper_id
            JOIN sys_user u ON u.id = r.user_id
            <where>
                <if test="userId != null"> AND r.user_id = #{userId} </if>
                <if test="paperId != null"> AND r.paper_id = #{paperId} </if>
                <if test="status != null and status != ''"> AND r.status = #{status} </if>
                <if test="keyword != null and keyword != ''">
                    AND (u.real_name LIKE CONCAT('%', #{keyword}, '%')
                         OR u.username LIKE CONCAT('%', #{keyword}, '%'))
                </if>
            </where>
            ORDER BY r.id DESC
            </script>
            """)
    IPage<RecordListItem> selectRecordPage(Page<RecordListItem> page,
                                           @Param("userId") Long userId,
                                           @Param("paperId") Long paperId,
                                           @Param("status") String status,
                                           @Param("keyword") String keyword);

    /** 导出用：与分页同一 SQL 条件，不分页。 */
    @Select("""
            <script>
            SELECT r.id, r.paper_id, p.title AS paper_title, p.total_score AS paper_total_score,
                   p.pass_score, r.user_id, u.username, u.real_name, r.status, r.start_time,
                   r.deadline, r.submit_time, r.objective_score, r.subjective_score, r.total_score,
                   r.passed, r.duration_seconds, r.auto_graded, r.graded_time
            FROM exam_record r
            JOIN exam_paper p ON p.id = r.paper_id
            JOIN sys_user u ON u.id = r.user_id
            <where>
                <if test="userId != null"> AND r.user_id = #{userId} </if>
                <if test="paperId != null"> AND r.paper_id = #{paperId} </if>
                <if test="status != null and status != ''"> AND r.status = #{status} </if>
                <if test="keyword != null and keyword != ''">
                    AND (u.real_name LIKE CONCAT('%', #{keyword}, '%')
                         OR u.username LIKE CONCAT('%', #{keyword}, '%'))
                </if>
            </where>
            ORDER BY r.id DESC
            </script>
            """)
    List<RecordListItem> selectRecordList(@Param("userId") Long userId,
                                          @Param("paperId") Long paperId,
                                          @Param("status") String status,
                                          @Param("keyword") String keyword);

    /** 按考试聚合统计（单条 GROUP BY 查询，SQL 条数为常数级）。 */
    @Select("""
            <script>
            SELECT p.id AS paper_id, p.title, p.total_score, p.pass_score,
                   COUNT(r.id) AS record_count,
                   COALESCE(SUM(CASE WHEN r.status = 'FINISHED' THEN 1 ELSE 0 END), 0) AS finished_count,
                   COALESCE(SUM(CASE WHEN r.passed = 1 THEN 1 ELSE 0 END), 0) AS pass_count,
                   COALESCE(ROUND(AVG(CASE WHEN r.status = 'FINISHED' THEN r.total_score END), 2), 0) AS avg_score,
                   COALESCE(MAX(CASE WHEN r.status = 'FINISHED' THEN r.total_score END), 0) AS max_score,
                   COALESCE(MIN(CASE WHEN r.status = 'FINISHED' THEN r.total_score END), 0) AS min_score
            FROM exam_paper p
            LEFT JOIN exam_record r ON r.paper_id = p.id
            WHERE p.deleted = 0
            <if test="paperId != null"> AND p.id = #{paperId} </if>
            GROUP BY p.id, p.title, p.total_score, p.pass_score
            ORDER BY p.id DESC
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<StatisticsRow> selectStatisticsPage(@Param("paperId") Long paperId,
                                             @Param("offset") long offset,
                                             @Param("size") long size);

    @Select("""
            <script>
            SELECT COUNT(*) FROM exam_paper p
            WHERE p.deleted = 0
            <if test="paperId != null"> AND p.id = #{paperId} </if>
            </script>
            """)
    long countStatistics(@Param("paperId") Long paperId);

    /** 超时未交卷的记录（定时任务扫描）。 */
    @Select("""
            SELECT * FROM exam_record
            WHERE status = 'ONGOING' AND deadline < NOW()
            ORDER BY id
            LIMIT #{limit}
            """)
    List<ExamRecord> selectExpiredOngoing(@Param("limit") int limit);

    /** 状态机式更新：只有当前状态符合预期才变更，避免重复交卷。 */
    @Update("UPDATE exam_record SET status = #{to} WHERE id = #{id} AND status = #{from}")
    int compareAndSetStatus(@Param("id") Long id, @Param("from") String from, @Param("to") String to);
}