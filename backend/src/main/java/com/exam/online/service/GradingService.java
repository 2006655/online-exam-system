package com.exam.online.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.exam.online.common.BizException;
import com.exam.online.dto.GradeRequest;
import com.exam.online.dto.SubmitRequest;
import com.exam.online.entity.ExamAnswer;
import com.exam.online.entity.ExamPaper;
import com.exam.online.entity.ExamRecord;
import com.exam.online.mapper.AnswerMapper;
import com.exam.online.mapper.PaperMapper;
import com.exam.online.mapper.RecordMapper;
import com.exam.online.vo.AnswerDetail;
import com.exam.online.vo.QuestionInPaper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 判卷业务：交卷自动判分、超时强制交卷、AI 重新判卷、教师人工复核。
 * 交卷通过「状态机 CAS」保证幂等：只有 ONGOING → SUBMITTED 的第一次更新会成功。
 */
@Service
public class GradingService {

    private static final Logger log = LoggerFactory.getLogger(GradingService.class);

    private final RecordMapper recordMapper;
    private final AnswerMapper answerMapper;
    private final PaperMapper paperMapper;
    private final PaperService paperService;
    private final AiGradingService aiGradingService;

    public GradingService(RecordMapper recordMapper, AnswerMapper answerMapper,
                          PaperMapper paperMapper, PaperService paperService,
                          AiGradingService aiGradingService) {
        this.recordMapper = recordMapper;
        this.answerMapper = answerMapper;
        this.paperMapper = paperMapper;
        this.paperService = paperService;
        this.aiGradingService = aiGradingService;
    }

    public record SubmitSummary(Long recordId, String status, int objectiveScore, int subjectiveScore,
                                int totalScore, boolean passed, LocalDateTime submitTime,
                                int durationSeconds, long pendingManual) {
    }

    @Transactional
    public SubmitSummary submit(SubmitRequest request, Long studentId) {
        ExamRecord record = requireRecord(request.recordId());
        if (!record.getUserId().equals(studentId)) {
            throw BizException.forbidden("只能提交自己的答卷");
        }
        if (!"ONGOING".equals(record.getStatus())) {
            return summary(record);
        }
        if (recordMapper.compareAndSetStatus(record.getId(), "ONGOING", "SUBMITTED") == 0) {
            return summary(requireRecord(record.getId()));
        }
        ExamPaper paper = paperMapper.selectById(record.getPaperId());
        List<QuestionInPaper> questions = paperService.questionsOf(record.getPaperId());
        Map<Long, String> answers = new HashMap<>();
        Map<Long, String> allowed = new HashMap<>();
        if (request.answers() != null) {
            for (SubmitRequest.AnswerItem item : request.answers()) {
                allowed.put(item.questionId(), item.answer());
            }
        }
        for (QuestionInPaper question : questions) {
            if (allowed.containsKey(question.getQuestionId())) {
                answers.put(question.getQuestionId(), allowed.get(question.getQuestionId()));
            }
        }
        LocalDateTime now = LocalDateTime.now();
        boolean expired = record.getDeadline() != null && now.isAfter(record.getDeadline());
        finish(record, paper, questions, answers, expired ? record.getDeadline() : now, true, 0L);
        log.info("交卷判卷完成: recordId={}, 总分={}, 超时={}", record.getId(), record.getTotalScore(), expired);
        return summary(requireRecord(record.getId()));
    }

    /** 定时任务调用：用已自动保存的答案完成判卷。 */
    @Transactional
    public void finishExpired(ExamRecord record) {
        if (!"ONGOING".equals(record.getStatus())) {
            return;
        }
        if (recordMapper.compareAndSetStatus(record.getId(), "ONGOING", "SUBMITTED") == 0) {
            return;
        }
        ExamPaper paper = paperMapper.selectById(record.getPaperId());
        List<QuestionInPaper> questions = paperService.questionsOf(record.getPaperId());
        Map<Long, String> answers = new HashMap<>();
        for (ExamAnswer answer : answerMapper.selectList(Wrappers.<ExamAnswer>lambdaQuery()
                .eq(ExamAnswer::getRecordId, record.getId()))) {
            answers.put(answer.getQuestionId(), answer.getAnswer());
        }
        finish(record, paper, questions, answers, record.getDeadline(), true, 0L);
        log.info("超时自动交卷: recordId={}, 总分={}", record.getId(), record.getTotalScore());
    }

    /**
     * 重新用 AI（或规则引擎）判主观题，用于教师对自动判卷结果存疑时的一键重判。
     */
    @Transactional
    public SubmitSummary regradeByAi(Long recordId) {
        ExamRecord record = requireRecord(recordId);
        ExamPaper paper = paperMapper.selectById(record.getPaperId());
        List<AnswerDetail> answers = answerMapper.selectAnswerDetails(recordId, record.getPaperId());
        if (answers.isEmpty()) {
            throw BizException.badRequest("该答卷没有作答记录");
        }
        for (AnswerDetail detail : answers) {
            if (ScoringService.isObjective(detail.getType())) {
                continue;
            }
            var result = aiGradingService.gradeSubjective(detail.getStem(), detail.getKeywords(),
                    detail.getStandardAnswer(), detail.getAnswer(), detail.getFullScore());
            ExamAnswer update = new ExamAnswer();
            update.setId(detail.getId());
            update.setScore(result.score());
            update.setCorrect(result.score() >= detail.getFullScore());
            boolean needManual = ScoringService.splitKeywords(detail.getKeywords()).isEmpty()
                    || detail.getAnswer() == null || detail.getAnswer().isBlank()
                    || (result.score() == 0 && !result.llmUsed());
            update.setGraded(!needManual);
            update.setComment(result.comment() + "｜" + result.model());
            answerMapper.updateById(update);
        }
        recalculate(record, paper, 0L, true);
        return summary(requireRecord(recordId));
    }

    /** 教师人工复核：逐题给分，超出 0—满分范围直接拒绝。 */
    @Transactional
    public SubmitSummary manualGrade(Long recordId, GradeRequest request, Long teacherId) {
        ExamRecord record = requireRecord(recordId);
        if ("ONGOING".equals(record.getStatus())) {
            throw BizException.conflict("考生尚未交卷，不能判卷");
        }
        ExamPaper paper = paperMapper.selectById(record.getPaperId());
        List<AnswerDetail> answers = answerMapper.selectAnswerDetails(recordId, record.getPaperId());
        Map<Long, AnswerDetail> byId = new HashMap<>();
        for (AnswerDetail detail : answers) {
            byId.put(detail.getId(), detail);
        }
        for (GradeRequest.Item item : request.items()) {
            AnswerDetail detail = byId.get(item.answerId());
            if (detail == null) {
                throw BizException.badRequest("答题记录不属于该答卷：" + item.answerId());
            }
            if (item.score() > detail.getFullScore()) {
                throw BizException.badRequest("第 " + detail.getSortNo() + " 题给分超过满分（"
                        + detail.getFullScore() + "）");
            }
            ExamAnswer update = new ExamAnswer();
            update.setId(item.answerId());
            update.setScore(item.score());
            update.setCorrect(item.score() >= detail.getFullScore());
            update.setGraded(true);
            update.setComment(item.comment() == null || item.comment().isBlank()
                    ? "教师人工复核" : item.comment());
            answerMapper.updateById(update);
        }
        recalculate(record, paper, teacherId, false);
        return summary(requireRecord(recordId));
    }

    /** 交卷 / 超时统一走这里：按题目逐题判分并整卷写回。 */
    private void finish(ExamRecord record, ExamPaper paper, List<QuestionInPaper> questions,
                        Map<Long, String> answers, LocalDateTime submitTime, boolean auto, Long graderId) {
        answerMapper.delete(Wrappers.<ExamAnswer>lambdaQuery().eq(ExamAnswer::getRecordId, record.getId()));
        List<ExamAnswer> rows = new ArrayList<>(questions.size());
        int objective = 0;
        int subjective = 0;
        int pending = 0;
        for (QuestionInPaper question : questions) {
            String studentAnswer = answers.get(question.getQuestionId());
            ExamAnswer row = new ExamAnswer();
            row.setRecordId(record.getId());
            row.setQuestionId(question.getQuestionId());
            row.setAnswer(studentAnswer);
            row.setFullScore(question.getItemScore());
            if (ScoringService.isObjective(question.getType())) {
                var result = ScoringService.scoreObjective(question.getType(), question.getAnswer(),
                        studentAnswer, question.getItemScore());
                row.setScore(result.score());
                row.setCorrect(result.correct());
                row.setGraded(true);
                row.setComment(result.comment());
                objective += result.score();
            } else {
                var result = aiGradingService.gradeSubjective(question.getStem(), question.getKeywords(),
                        question.getAnswer(), studentAnswer, question.getItemScore());
                boolean missingKeywords = ScoringService.splitKeywords(question.getKeywords()).isEmpty();
                boolean blankAnswer = studentAnswer == null || studentAnswer.isBlank();
                // 采分点缺失、空白作答，或规则引擎给出 0 分时，转人工复核，避免误判。
                boolean needManual = missingKeywords || blankAnswer
                        || (result.score() == 0 && !result.llmUsed());
                row.setScore(result.score());
                row.setCorrect(result.score() >= question.getItemScore());
                row.setGraded(!needManual);
                row.setComment(result.comment() + "｜" + result.model());
                if (needManual) {
                    pending++;
                }
                subjective += result.score();
            }
            rows.add(row);
        }
        answerMapper.batchInsert(rows);

        int total = objective + subjective;
        record.setObjectiveScore(objective);
        record.setSubjectiveScore(subjective);
        record.setTotalScore(total);
        record.setPassed(total >= paper.getPassScore());
        record.setSubmitTime(submitTime);
        record.setGradedTime(submitTime);
        record.setAutoGraded(auto);
        record.setGradedBy(graderId);
        record.setDurationSeconds(durationSeconds(record.getStartTime(), submitTime));
        record.setStatus(pending > 0 ? "GRADING" : "FINISHED");
        recordMapper.updateById(record);
    }

    /** 人工复核后按明细重算总分，避免出现“明细改了、总分没变”的不一致。 */
    private void recalculate(ExamRecord record, ExamPaper paper, Long graderId, boolean auto) {
        List<AnswerDetail> answers = answerMapper.selectAnswerDetails(record.getId(), record.getPaperId());
        int objective = 0;
        int subjective = 0;
        boolean allGraded = true;
        for (AnswerDetail detail : answers) {
            if (ScoringService.isObjective(detail.getType())) {
                objective += detail.getScore();
            } else {
                subjective += detail.getScore();
            }
            if (!Boolean.TRUE.equals(detail.getGraded())) {
                allGraded = false;
            }
        }
        int total = objective + subjective;
        record.setObjectiveScore(objective);
        record.setSubjectiveScore(subjective);
        record.setTotalScore(total);
        record.setPassed(total >= paper.getPassScore());
        record.setAutoGraded(auto);
        record.setGradedBy(graderId);
        record.setGradedTime(LocalDateTime.now());
        record.setStatus(allGraded ? "FINISHED" : "GRADING");
        recordMapper.updateById(record);
    }

    public SubmitSummary summary(ExamRecord record) {
        long pending = answerMapper.countUngraded(record.getId());
        return new SubmitSummary(record.getId(), record.getStatus(),
                nz(record.getObjectiveScore()), nz(record.getSubjectiveScore()), nz(record.getTotalScore()),
                Boolean.TRUE.equals(record.getPassed()), record.getSubmitTime(),
                nz(record.getDurationSeconds()), pending);
    }

    public ExamRecord requireRecord(Long recordId) {
        ExamRecord record = recordMapper.selectById(recordId);
        if (record == null) {
            throw BizException.notFound("考试记录不存在");
        }
        return record;
    }

    public List<AnswerDetail> answersOf(ExamRecord record) {
        return answerMapper.selectAnswerDetails(record.getId(), record.getPaperId());
    }

    private static int durationSeconds(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null) {
            return 0;
        }
        long seconds = Duration.between(start, end).getSeconds();
        return (int) Math.max(seconds, 0);
    }

    private static int nz(Integer value) {
        return value == null ? 0 : value;
    }
}