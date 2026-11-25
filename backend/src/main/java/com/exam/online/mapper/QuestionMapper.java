package com.exam.online.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.exam.online.entity.Question;
import com.exam.online.vo.QuestionListItem;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

/**
 * 题目 Mapper：只承载 SQL，不包含业务判断。
 */
@Mapper
public interface QuestionMapper extends BaseMapper<Question> {

    /** 题目分页（联表分类名，避免 N+1 查询）。 */
    @Select("""
            <script>
            SELECT q.id, q.category_id, q.type, q.stem, q.options, q.answer, q.analysis, q.keywords,
                   q.difficulty, q.score, q.image_url, c.name AS category_name
            FROM question q
            LEFT JOIN question_category c ON c.id = q.category_id
            <where>
                <if test="categoryId != null"> AND q.category_id = #{categoryId} </if>
                <if test="type != null and type != ''"> AND q.type = #{type} </if>
                <if test="difficulty != null"> AND q.difficulty = #{difficulty} </if>
                <if test="keyword != null and keyword != ''">
                    AND q.stem LIKE CONCAT('%', #{keyword}, '%')
                </if>
            </where>
            ORDER BY q.id DESC
            </script>
            """)
    IPage<QuestionListItem> selectPageList(Page<QuestionListItem> page,
                                           @Param("categoryId") Long categoryId,
                                           @Param("type") String type,
                                           @Param("difficulty") Integer difficulty,
                                           @Param("keyword") String keyword);

    /** 批量查询已存在的题干散列，用于导入前的重复拦截（单条 IN 查询）。 */
    @Select("""
            <script>
            SELECT stem_hash FROM question WHERE stem_hash IN
            <foreach collection="hashes" item="h" open="(" separator="," close=")">#{h}</foreach>
            </script>
            """)
    List<String> selectExistingHashes(@Param("hashes") Collection<String> hashes);

    /** 统计某分类下的题目数量。 */
    @Select("SELECT COUNT(*) FROM question WHERE category_id = #{categoryId}")
    long countByCategory(@Param("categoryId") Long categoryId);

    /** 按分类与题型随机抽题（ORDER BY RAND 在千级数据量下可控）。 */
    @Select("""
            <script>
            SELECT * FROM question
            WHERE category_id = #{categoryId} AND type = #{type}
            ORDER BY RAND()
            LIMIT #{limit}
            </script>
            """)
    List<Question> selectRandom(@Param("categoryId") Long categoryId,
                                @Param("type") String type,
                                @Param("limit") int limit);

    /** 刷题随机取题：分类、题型均可选，并排除本次已取到的题目，保证一屏内不重复。 */
    @Select("""
            <script>
            SELECT * FROM question
            <where>
                <if test="categoryId != null"> AND category_id = #{categoryId} </if>
                <if test="type != null and type != ''"> AND type = #{type} </if>
                <if test="excludeIds != null and excludeIds.size() > 0">
                    AND id NOT IN
                    <foreach collection="excludeIds" item="excludedId" open="(" separator="," close=")">
                        #{excludedId}
                    </foreach>
                </if>
            </where>
            ORDER BY RAND()
            LIMIT #{limit}
            </script>
            """)
    List<Question> selectRandomForPractice(@Param("categoryId") Long categoryId,
                                           @Param("type") String type,
                                           @Param("excludeIds") Collection<Long> excludeIds,
                                           @Param("limit") int limit);

    /** 批量插入（分批拼接 VALUES），用于千条级 Excel 导入，避免逐条往返数据库。 */
    @Insert("""
            <script>
            INSERT INTO question (category_id, type, stem, options, answer, analysis, keywords,
                                  difficulty, score, stem_hash, image_url, create_by, create_time, update_time)
            VALUES
            <foreach collection="list" item="q" separator=",">
                (#{q.categoryId}, #{q.type}, #{q.stem}, #{q.options}, #{q.answer}, #{q.analysis},
                 #{q.keywords}, #{q.difficulty}, #{q.score}, #{q.stemHash}, #{q.imageUrl},
                 #{q.createBy}, #{q.createTime}, #{q.updateTime})
            </foreach>
            </script>
            """)
    int batchInsert(@Param("list") List<Question> list);
}