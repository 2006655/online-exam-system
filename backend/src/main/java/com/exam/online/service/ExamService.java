package com.exam.online.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.exam.online.common.BizException;
import com.exam.online.common.PageResult;
import com.exam.online.dto.SubmitRequest;
import com.exam.online.entity.ExamAnswer;
import com.exam.online.entity.ExamPaper;
import com.exam.online.entity.ExamRecord;
import com.exam.online.mapper.AnswerMapper;
import com.exam.online.mapper.PaperMapper;
import com.exam.online.mapper.RecordMapper;
import com.exam.online.vo.AnswerDetail;
import com.exam.online.vo.PaperDetail;
import com.exam.online.vo.PaperListItem;
import com.exam.online.vo.QuestionInPaper;
import com.exam.online.vo.RecordListItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 考试业务：开考、断线续考、暂存答案、交卷、成绩查看。
 * “同一考生不可重复开考”由 Redis 短锁 + 数据库唯一索引共同保证。
 */
@Service
public class ExamService {

    private static final Logger log = LoggerFactory.getLogger(ExamService.class);
    private static final String START_LOCK_PREFIX = "exam:start:";

    private final PaperMapper paperMapper;
    private final RecordMapper recordMapper;
    private final AnswerMapper answerMapper;
    private final PaperService paperService;
    private final GradingService gradingService;
    private final StringRedisTemplate redis;

    public ExamService(PaperMapper paperMapper, RecordMapper recordMapper, AnswerMapper answerMapper,
                       PaperService paperService, GradingService gradingService,
                       StringRedisTemplate redis) {
        this.paperMapper = paperMapper;
        this.recordMapper = recordMapper;
        this.answerMapper = answerMapper;
        this.paperService = paperService;
        this.gradingService = gradingService;
        this.redis = redis;
    }

    public record ExamSession(Long recordId, Long paperId, String paperTitle, String paperDescription,
                              Integer totalScore, Integer passScore, LocalDateTime startTime,
                              LocalDateTime deadline, long remainingSeconds,
                              List<QuestionInPaper> questions, Map<Long, String> answers) {
    }

    public record ExamResult(Long recordId, String status, Integer totalScore, Integer objectiveScore,
                             Integer subjectiveScore, Boolean passed, Integer passScore,
                             LocalDateTime submitTime, Integer durationSeconds,
                             long pendingManual, List<AnswerDetail> answers) {
    }

    public PageResult<PaperListItem> availablePapers(long page, long size, String keyword, Long studentId) {
        return paperService.page(page, size, "PUBLISHED", keyword, studentId);
    }

    public PageResult<RecordListItem> myRecords(long page, long size, Long studentId) {
        long safePage = Math.max(page, 1);
        long safeSize = Math.min(Math.max(size, 1), 100);
        var result = recordMapper.selectRecordPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(safePage, safeSize),
                studentId, null, null, null);
        return PageResult.of(result.getRecords(), result.getTotal(), safePage, safeSize);
    }

    @Transactional
    public ExamSession start(Long paperId, Long studentId) {
        ExamPaper paper = paperService.requirePaper(paperId);
        if (!"PUBLISHED".equals(paper.getStatus())) {
            throw BizException.conflict("试卷未发布，不能开始考试");
        }
        LocalDateTime now = LocalDateTime.now();
        if (paper.getStartTime() != null && now.isBefore(paper.getStartTime())) {
            throw BizException.badRequest("考试尚未开放，开放时间：" + paper.getStartTime());
        }
        if (paper.getEndTime() != null && now.isAfter(paper.getEndTime())) {
            throw BizException.badRequest("考试已结束");
        }
        ExamRecord existing = recordMapper.selectOne(Wrappers.<ExamRecord>lambdaQuery()
                .eq(ExamRecord::getPaperId, paperId)
                .eq(ExamRecord::getUserId, studentId));
        if (existing != null) {
            if ("ONGOING".equals(existing.getStatus())) {
                // 断线重连：返回同一场考试，不新建记录
                return sessionOf(existing, paper);
            }
            throw BizException.conflict("你已参加过该考试，不可重复开考");
        }

        String lockKey = START_LOCK_PREFIX + paperId + ":" + studentId;
        Boolean locked = redis.opsForValue().setIfAbsent(lockKey, "1", Duration.ofSeconds(10));
        if (!Boolean.TRUE.equals(locked)) {
            throw BizException.conflict("开考请求处理中，请稍后重试");
        }
        ExamRecord record = new ExamRecord();
        record.setPaperId(paperId);
        record.setUserId(studentId);
        record.setStatus("ONGOING");
        record.setStartTime(now);
        record.setDeadline(now.plusMinutes(paper.getDurationMinutes()));
        record.setObjectiveScore(0);
        record.setSubjectiveScore(0);
        record.setTotalScore(0);
        record.setPassed(false);
        record.setDurationSeconds(0);
        record.setAutoGraded(true);
        record.setCreateTime(now);
        try {
            recordMapper.insert(record);
        } catch (DuplicateKeyException e) {
            throw BizException.conflict("你已参加过该考试，不可重复开考");
        }
        log.info("开考: paperId={}, studentId={}, recordId={}, deadline={}",
                paperId, studentId, record.getId(), record.getDeadline());
        return sessionOf(record, paper);
    }

    private ExamSession sessionOf(ExamRecord record, ExamPaper paper) {
        PaperDetail detail = paperService.detail(paper.getId());
        // 答题过程中隐藏标准答案与解析，避免通过接口获取答案
        for (QuestionInPaper question : detail.getQuestions()) {
            question.setAnswer(null);
            question.setAnalysis(null);
        }
        Map<Long, String> saved = new LinkedHashMap<>();
        for (ExamAnswer answer : answerMapper.selectList(Wrappers.<ExamAnswer>lambdaQuery()
                .eq(ExamAnswer::getRecordId, record.getId()))) {
            if (answer.getAnswer() != null && !answer.getAnswer().isBlank()) {
                saved.put(answer.getQuestionId(), answer.getAnswer());
            }
        }
        long remaining = record.getDeadline() == null ? 0
                : Math.max(Duration.between(LocalDateTime.now(), record.getDeadline()).getSeconds(), 0);
        return new ExamSession(record.getId(), paper.getId(), paper.getTitle(), paper.getDescription(),
                paper.getTotalScore(), paper.getPassScore(), record.getStartTime(), record.getDeadline(),
                remaining, detail.getQuestions(), saved);
    }

    /** 断线重连 / 刷新页面时恢复答题现场。 */
    public ExamSession resume(Long recordId, Long studentId) {
        ExamRecord record = requireOwnRecord(recordId, studentId);
        if (!"ONGOING".equals(record.getStatus())) {
            throw BizException.conflict("该场考试已结束");
        }
        if (record.getDeadline() != null && LocalDateTime.now().isAfter(record.getDeadline())) {
            gradingService.finishExpired(record);
            throw BizException.conflict("考试时间已到，系统已自动交卷");
        }
        return sessionOf(record, paperService.requirePaper(record.getPaperId()));
    }

    /** 答案自动暂存：每题一次 upsert，超时后定时任务用暂存答案判卷。 */
    @Transactional
    public void saveAnswer(Long recordId, Long questionId, String answer, Long studentId) {
        ExamRecord record = requireOwnRecord(recordId, studentId);
        if (!"ONGOING".equals(record.getStatus())) {
            throw BizException.conflict("该场考试已结束，不能继续作答");
        }
        if (record.getDeadline() != null && LocalDateTime.now().isAfter(record.getDeadline())) {
            gradingService.finishExpired(record);
            throw BizException.conflict("考试时间已到，系统已自动交卷");
        }
        Integer fullScore = findQuestionScore(record.getPaperId(), questionId);
        ExamAnswer existing = answerMapper.selectOne(Wrappers.<ExamAnswer>lambdaQuery()
                .eq(ExamAnswer::getRecordId, recordId)
                .eq(ExamAnswer::getQuestionId, questionId));
        if (existing == null) {
            ExamAnswer row = new ExamAnswer();
            row.setRecordId(recordId);
            row.setQuestionId(questionId);
            row.setAnswer(answer);
            row.setScore(0);
            row.setFullScore(fullScore);
            row.setCorrect(false);
            row.setGraded(false);
            answerMapper.insert(row);
        } else {
            existing.setAnswer(answer);
            answerMapper.updateById(existing);
        }
    }

    public GradingService.SubmitSummary submit(SubmitRequest request, Long studentId) {
        return gradingService.submit(request, studentId);
    }

    public ExamResult result(Long recordId, Long requesterId, boolean teacher) {
        ExamRecord record = gradingService.requireRecord(recordId);
        if (!teacher && !record.getUserId().equals(requesterId)) {
            throw BizException.forbidden("只能查看自己的成绩");
        }
        if ("ONGOING".equals(record.getStatus())) {
            throw BizException.conflict("考试尚未交卷");
        }
        ExamPaper paper = paperService.requirePaper(record.getPaperId());
        List<AnswerDetail> answers = gradingService.answersOf(record);
        return new ExamResult(record.getId(), record.getStatus(), record.getTotalScore(),
                record.getObjectiveScore(), record.getSubjectiveScore(), record.getPassed(),
                paper.getPassScore(), record.getSubmitTime(), record.getDurationSeconds(),
                gradingService.summary(record).pendingManual(), answers);
    }

    private ExamRecord requireOwnRecord(Long recordId, Long studentId) {
        ExamRecord record = gradingService.requireRecord(recordId);
        if (!record.getUserId().equals(studentId)) {
            throw BizException.forbidden("无权操作他人的考试记录");
        }
        return record;
    }

    private Integer findQuestionScore(Long paperId, Long questionId) {
        Map<Long, Integer> scores = new HashMap<>();
        for (QuestionInPaper question : paperService.questionsOf(paperId)) {
            scores.put(question.getQuestionId(), question.getItemScore());
        }
        Integer score = scores.get(questionId);
        if (score == null) {
            throw BizException.badRequest("题目不属于本场考试");
        }
        return score;
    }
}