package com.exam.online.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.exam.online.common.PageResult;
import com.exam.online.entity.ExamAnswer;
import com.exam.online.entity.ExamPaper;
import com.exam.online.entity.ExamRecord;
import com.exam.online.entity.Question;
import com.exam.online.mapper.AnswerMapper;
import com.exam.online.mapper.PaperMapper;
import com.exam.online.mapper.QuestionMapper;
import com.exam.online.mapper.RecordMapper;
import com.exam.online.vo.RecordListItem;
import com.exam.online.vo.StatisticsRow;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 统计业务：按考试聚合的分页查询与 CSV 导出。
 * 聚合查询固定 2 条 SQL（count + group by 分页），与记录数量无关。
 */
@Service
public class StatisticsService {

    private final RecordMapper recordMapper;
    private final PaperMapper paperMapper;
    private final QuestionMapper questionMapper;
    private final AnswerMapper answerMapper;

    public StatisticsService(RecordMapper recordMapper, PaperMapper paperMapper,
                             QuestionMapper questionMapper, AnswerMapper answerMapper) {
        this.recordMapper = recordMapper;
        this.paperMapper = paperMapper;
        this.questionMapper = questionMapper;
        this.answerMapper = answerMapper;
    }

    public PageResult<StatisticsRow> page(long page, long size, Long paperId) {
        long safePage = Math.max(page, 1);
        long safeSize = Math.min(Math.max(size, 1), 100);
        long total = recordMapper.countStatistics(paperId);
        List<StatisticsRow> rows = recordMapper.selectStatisticsPage(paperId,
                (safePage - 1) * safeSize, safeSize);
        for (StatisticsRow row : rows) {
            long finished = row.getFinishedCount() == null ? 0 : row.getFinishedCount();
            long passed = row.getPassCount() == null ? 0 : row.getPassCount();
            row.setPassRate(finished == 0 ? 0 : (int) (passed * 100 / finished));
        }
        return PageResult.of(rows, total, safePage, safeSize);
    }

    /** 首页概览：题目数、试卷数、考试人次、已判卷平均分。 */
    public Map<String, Object> overview() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("questionCount", questionMapper.selectCount(null));
        map.put("paperCount", paperMapper.selectCount(Wrappers.<ExamPaper>lambdaQuery()));
        map.put("recordCount", recordMapper.selectCount(Wrappers.<ExamRecord>lambdaQuery()));
        map.put("answerCount", answerMapper.selectCount(Wrappers.<ExamAnswer>lambdaQuery()
                .eq(ExamAnswer::getGraded, true)));
        return map;
    }

    /** 导出按考试聚合的统计（UTF-8 BOM，Excel 直接打开不乱码）。 */
    public String exportStatisticsCsv(Long paperId) {
        long total = recordMapper.countStatistics(paperId);
        List<StatisticsRow> rows = recordMapper.selectStatisticsPage(paperId, 0, Math.max(total, 1));
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("考试ID,考试名称,总分,及格分,参考人数,已判卷数,及格人数,及格率(%),平均分,最高分,最低分\n");
        for (StatisticsRow row : rows) {
            long finished = row.getFinishedCount() == null ? 0 : row.getFinishedCount();
            long passed = row.getPassCount() == null ? 0 : row.getPassCount();
            int passRate = finished == 0 ? 0 : (int) (passed * 100 / finished);
            sb.append(row.getPaperId()).append(',')
                    .append(csv(row.getTitle())).append(',')
                    .append(row.getTotalScore()).append(',')
                    .append(row.getPassScore()).append(',')
                    .append(row.getRecordCount()).append(',')
                    .append(finished).append(',')
                    .append(passed).append(',')
                    .append(passRate).append(',')
                    .append(row.getAvgScore() == null ? BigDecimal.ZERO : row.getAvgScore()).append(',')
                    .append(row.getMaxScore()).append(',')
                    .append(row.getMinScore()).append('\n');
        }
        return sb.toString();
    }

    /** 导出成绩明细（按考试过滤）。 */
    public String exportRecordsCsv(Long paperId) {
        List<RecordListItem> rows = recordMapper.selectRecordList(null, paperId, null, null);
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("记录ID,考试名称,学号/账号,姓名,状态,开考时间,交卷时间,客观题得分,主观题得分,总分,是否及格,用时(秒),判卷方式\n");
        for (RecordListItem row : rows) {
            sb.append(row.getId()).append(',')
                    .append(csv(row.getPaperTitle())).append(',')
                    .append(csv(row.getUsername())).append(',')
                    .append(csv(row.getRealName())).append(',')
                    .append(row.getStatus()).append(',')
                    .append(row.getStartTime()).append(',')
                    .append(row.getSubmitTime() == null ? "" : row.getSubmitTime()).append(',')
                    .append(row.getObjectiveScore()).append(',')
                    .append(row.getSubjectiveScore()).append(',')
                    .append(row.getTotalScore()).append(',')
                    .append(Boolean.TRUE.equals(row.getPassed()) ? "是" : "否").append(',')
                    .append(row.getDurationSeconds()).append(',')
                    .append(Boolean.TRUE.equals(row.getAutoGraded()) ? "自动判卷" : "人工复核").append('\n');
        }
        return sb.toString();
    }

    public PageResult<RecordListItem> records(long page, long size, Long paperId, String status,
                                              String keyword, Long userId) {
        long safePage = Math.max(page, 1);
        long safeSize = Math.min(Math.max(size, 1), 100);
        var result = recordMapper.selectRecordPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(safePage, safeSize),
                userId, paperId, status == null || status.isBlank() ? null : status,
                keyword == null || keyword.isBlank() ? null : keyword);
        return PageResult.of(result.getRecords(), result.getTotal(), safePage, safeSize);
    }

    private String csv(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    /** 供测试与报告引用：题库总题量。 */
    public long questionTotal() {
        return questionMapper.selectCount(Wrappers.<Question>lambdaQuery());
    }
}