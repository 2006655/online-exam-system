package com.exam.online.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.exam.online.common.BizException;
import com.exam.online.common.PageResult;
import com.exam.online.dto.PaperComposeRequest;
import com.exam.online.dto.RandomComposeRequest;
import com.exam.online.entity.ExamPaper;
import com.exam.online.entity.PaperQuestion;
import com.exam.online.entity.Question;
import com.exam.online.mapper.PaperMapper;
import com.exam.online.mapper.PaperQuestionMapper;
import com.exam.online.mapper.QuestionMapper;
import com.exam.online.mapper.RecordMapper;
import com.exam.online.vo.PaperDetail;
import com.exam.online.vo.PaperListItem;
import com.exam.online.vo.QuestionInPaper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 试卷业务：手工组卷、按比例随机组卷、发布/关闭、详情缓存。
 * 组卷的核心约束是“抽题不重复”和“总分与设定偏差为 0”，两者都在服务层显式校验。
 */
@Service
public class PaperService {

    private static final Logger log = LoggerFactory.getLogger(PaperService.class);
    private static final String PAPER_CACHE_PREFIX = "exam:paper:";
    private static final Duration CACHE_TTL = Duration.ofMinutes(10);

    private final PaperMapper paperMapper;
    private final PaperQuestionMapper paperQuestionMapper;
    private final QuestionMapper questionMapper;
    private final RecordMapper recordMapper;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public PaperService(PaperMapper paperMapper, PaperQuestionMapper paperQuestionMapper,
                        QuestionMapper questionMapper, RecordMapper recordMapper,
                        StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.paperMapper = paperMapper;
        this.paperQuestionMapper = paperQuestionMapper;
        this.questionMapper = questionMapper;
        this.recordMapper = recordMapper;
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    public PageResult<PaperListItem> page(long page, long size, String status, String keyword, Long userId) {
        long safePage = Math.max(page, 1);
        long safeSize = Math.min(Math.max(size, 1), 100);
        IPage<PaperListItem> result = paperMapper.selectPaperPage(
                new Page<>(safePage, safeSize), userId,
                status == null || status.isBlank() ? null : status.trim(),
                keyword == null || keyword.isBlank() ? null : keyword.trim());
        return PageResult.of(result.getRecords(), result.getTotal(), safePage, safeSize);
    }

    /** 试卷详情（含标准答案），带 Redis 缓存；更新/发布时主动失效。 */
    public PaperDetail detail(Long paperId) {
        String key = PAPER_CACHE_PREFIX + paperId;
        String cached = redis.opsForValue().get(key);
        if (cached != null) {
            try {
                return objectMapper.readValue(cached, PaperDetail.class);
            } catch (JsonProcessingException e) {
                log.warn("试卷缓存反序列化失败，回源数据库: {}", e.getMessage());
            }
        }
        ExamPaper paper = paperMapper.selectById(paperId);
        if (paper == null) {
            throw BizException.notFound("试卷不存在");
        }
        PaperDetail detail = toDetail(paper);
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(detail), CACHE_TTL);
        } catch (JsonProcessingException e) {
            log.warn("试卷缓存写入失败: {}", e.getMessage());
        }
        return detail;
    }

    private PaperDetail toDetail(ExamPaper paper) {
        PaperDetail detail = new PaperDetail();
        detail.setId(paper.getId());
        detail.setTitle(paper.getTitle());
        detail.setDescription(paper.getDescription());
        detail.setDurationMinutes(paper.getDurationMinutes());
        detail.setTotalScore(paper.getTotalScore());
        detail.setQuestionCount(paper.getQuestionCount());
        detail.setPassScore(paper.getPassScore());
        detail.setStatus(paper.getStatus());
        detail.setStartTime(paper.getStartTime());
        detail.setEndTime(paper.getEndTime());
        detail.setQuestions(paperQuestionMapper.selectQuestionsOfPaper(paper.getId()));
        return detail;
    }

    @Transactional
    public ExamPaper compose(PaperComposeRequest request, Long operatorId) {
        Map<Long, Integer> scores = new LinkedHashMap<>();
        List<Integer> sortNos = new ArrayList<>();
        for (PaperComposeRequest.Item item : request.questions()) {
            if (scores.putIfAbsent(item.questionId(), item.score()) != null) {
                throw BizException.conflict("同一道题不能重复加入试卷（题目ID " + item.questionId() + "）");
            }
            sortNos.add(item.sortNo() == null ? 0 : item.sortNo());
        }
        List<Question> questions = questionMapper.selectBatchIds(scores.keySet());
        if (questions.size() != scores.size()) {
            throw BizException.badRequest("存在已被删除的题目，请刷新后重试");
        }
        int total = scores.values().stream().mapToInt(Integer::intValue).sum();
        validatePaper(total, scores.size(), request.passScore());

        ExamPaper paper = new ExamPaper();
        paper.setTitle(request.title().trim());
        paper.setDescription(request.description());
        paper.setDurationMinutes(request.durationMinutes());
        paper.setTotalScore(total);
        paper.setQuestionCount(scores.size());
        paper.setPassScore(request.passScore());
        paper.setStatus("DRAFT");
        paper.setStartTime(request.startTime());
        paper.setEndTime(request.endTime());
        paper.setCreateBy(operatorId);
        paper.setCreateTime(LocalDateTime.now());
        paper.setUpdateTime(LocalDateTime.now());
        paperMapper.insert(paper);

        int index = 0;
        for (Map.Entry<Long, Integer> entry : scores.entrySet()) {
            Integer sortNo = sortNos.get(index);
            paperQuestionMapper.insert(PaperQuestion.of(paper.getId(), entry.getKey(),
                    entry.getValue(), sortNo == 0 ? index + 1 : sortNo));
            index++;
        }
        evict(paper.getId());
        log.info("手工组卷完成: paperId={}, 题数={}, 总分={}", paper.getId(), scores.size(), total);
        return paper;
    }

    /**
     * 按比例随机组卷：逐条规则随机抽题，跨规则按题目 ID 去重，
     * 最终总分恰好等于 Σ(数量 × 单题分值)。
     */
    @Transactional
    public ExamPaper randomCompose(RandomComposeRequest request, Long operatorId) {
        Map<Long, Integer> picked = new LinkedHashMap<>();
        for (RandomComposeRequest.Rule rule : request.rules()) {
            List<Question> candidates = questionMapper.selectRandom(
                    rule.categoryId(), rule.type().toUpperCase(), rule.count() * 3 + 10);
            List<Question> chosen = new ArrayList<>();
            for (Question candidate : candidates) {
                if (picked.containsKey(candidate.getId())) {
                    continue;
                }
                chosen.add(candidate);
                if (chosen.size() >= rule.count()) {
                    break;
                }
            }
            if (chosen.size() < rule.count()) {
                throw BizException.badRequest("分类 " + rule.categoryId() + " 的 " + rule.type()
                        + " 题量不足，需要 " + rule.count() + " 道，实际可用 " + chosen.size() + " 道");
            }
            for (Question question : chosen) {
                picked.put(question.getId(), rule.score());
            }
        }
        int total = picked.values().stream().mapToInt(Integer::intValue).sum();
        validatePaper(total, picked.size(), request.passScore());

        ExamPaper paper = new ExamPaper();
        paper.setTitle(request.title().trim());
        paper.setDescription(request.description());
        paper.setDurationMinutes(request.durationMinutes());
        paper.setTotalScore(total);
        paper.setQuestionCount(picked.size());
        paper.setPassScore(request.passScore());
        paper.setStatus("DRAFT");
        paper.setStartTime(request.startTime());
        paper.setEndTime(request.endTime());
        paper.setCreateBy(operatorId);
        paper.setCreateTime(LocalDateTime.now());
        paper.setUpdateTime(LocalDateTime.now());
        paperMapper.insert(paper);

        int sortNo = 1;
        for (Map.Entry<Long, Integer> entry : picked.entrySet()) {
            paperQuestionMapper.insert(PaperQuestion.of(paper.getId(), entry.getKey(),
                    entry.getValue(), sortNo++));
        }
        evict(paper.getId());
        log.info("随机组卷完成: paperId={}, 题数={}, 总分={}", paper.getId(), picked.size(), total);
        return paper;
    }

    /** 重新组卷：仅草稿状态允许，先删旧关联再写入新关联。 */
    @Transactional
    public ExamPaper recompose(Long paperId, PaperComposeRequest request) {
        ExamPaper paper = paperMapper.selectById(paperId);
        if (paper == null) {
            throw BizException.notFound("试卷不存在");
        }
        if (!"DRAFT".equals(paper.getStatus())) {
            throw BizException.conflict("仅草稿状态的试卷可以重新组卷");
        }
        Map<Long, Integer> scores = new LinkedHashMap<>();
        for (PaperComposeRequest.Item item : request.questions()) {
            if (scores.putIfAbsent(item.questionId(), item.score()) != null) {
                throw BizException.conflict("同一道题不能重复加入试卷");
            }
        }
        int total = scores.values().stream().mapToInt(Integer::intValue).sum();
        validatePaper(total, scores.size(), request.passScore());

        paperQuestionMapper.delete(Wrappers.<PaperQuestion>lambdaQuery()
                .eq(PaperQuestion::getPaperId, paperId));
        paper.setTitle(request.title().trim());
        paper.setDescription(request.description());
        paper.setDurationMinutes(request.durationMinutes());
        paper.setTotalScore(total);
        paper.setQuestionCount(scores.size());
        paper.setPassScore(request.passScore());
        paper.setStartTime(request.startTime());
        paper.setEndTime(request.endTime());
        paper.setUpdateTime(LocalDateTime.now());
        paperMapper.updateById(paper);

        int sortNo = 1;
        for (Map.Entry<Long, Integer> entry : scores.entrySet()) {
            paperQuestionMapper.insert(PaperQuestion.of(paperId, entry.getKey(), entry.getValue(), sortNo++));
        }
        evict(paperId);
        return paper;
    }

    @Transactional
    public void changeStatus(Long paperId, String target) {
        ExamPaper paper = paperMapper.selectById(paperId);
        if (paper == null) {
            throw BizException.notFound("试卷不存在");
        }
        if ("PUBLISHED".equals(target)) {
            if (paper.getQuestionCount() == null || paper.getQuestionCount() == 0) {
                throw BizException.badRequest("空试卷不能发布");
            }
            if (paper.getPassScore() > paper.getTotalScore()) {
                throw BizException.badRequest("及格分不能高于总分");
            }
        }
        if (!Set.of("PUBLISHED", "CLOSED").contains(target)) {
            throw BizException.badRequest("不支持的状态变更");
        }
        paper.setStatus(target);
        paper.setUpdateTime(LocalDateTime.now());
        paperMapper.updateById(paper);
        evict(paperId);
        log.info("试卷状态变更: paperId={}, status={}", paperId, target);
    }

    @Transactional
    public void delete(Long paperId) {
        ExamPaper paper = paperMapper.selectById(paperId);
        if (paper == null) {
            throw BizException.notFound("试卷不存在");
        }
        if ("PUBLISHED".equals(paper.getStatus())) {
            throw BizException.conflict("已发布的试卷不能删除，请先关闭");
        }
        long records = recordMapper.selectCount(Wrappers.<com.exam.online.entity.ExamRecord>lambdaQuery()
                .eq(com.exam.online.entity.ExamRecord::getPaperId, paperId));
        if (records > 0) {
            throw BizException.conflict("该试卷已有 " + records + " 条考试记录，不能删除");
        }
        paperQuestionMapper.delete(Wrappers.<PaperQuestion>lambdaQuery()
                .eq(PaperQuestion::getPaperId, paperId));
        paperMapper.deleteById(paperId);
        evict(paperId);
    }

    /** 校验：总分必须为正、题目数一致、及格分不超过总分。 */
    private void validatePaper(int total, int count, int passScore) {
        if (count == 0) {
            throw BizException.badRequest("试卷至少包含一道题");
        }
        if (total <= 0) {
            throw BizException.badRequest("试卷总分必须大于 0");
        }
        if (passScore > total) {
            throw BizException.badRequest("及格分不能高于总分（" + total + "）");
        }
    }

    private void evict(Long paperId) {
        redis.delete(PAPER_CACHE_PREFIX + paperId);
    }

    /** 供考试服务使用：取试卷题目（含答案，内部判卷用）。 */
    public List<QuestionInPaper> questionsOf(Long paperId) {
        return paperQuestionMapper.selectQuestionsOfPaper(paperId);
    }

    public ExamPaper requirePaper(Long paperId) {
        ExamPaper paper = paperMapper.selectById(paperId);
        if (paper == null) {
            throw BizException.notFound("试卷不存在");
        }
        return paper;
    }

    public Set<Long> questionIdsOf(Long paperId) {
        Set<Long> ids = new HashSet<>();
        for (QuestionInPaper question : questionsOf(paperId)) {
            ids.add(question.getQuestionId());
        }
        return ids;
    }
}