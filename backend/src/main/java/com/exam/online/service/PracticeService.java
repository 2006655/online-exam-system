package com.exam.online.service;

import com.exam.online.common.BizException;
import com.exam.online.entity.Question;
import com.exam.online.mapper.QuestionMapper;
import com.exam.online.vo.PracticeFeedback;
import com.exam.online.vo.PracticeQuestion;
import com.exam.online.vo.PracticeStats;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 智能刷题：错题优先抽题、单题即时判分、错题本与正确率统计。
 *
 * 刷题数据是过程性数据，丢失不影响成绩，因此错题本（Set）与统计（Hash）放在 Redis，
 * 不新增数据表：既避免为过程数据改动 8 张表的交付口径，也避免高频单题写入挤占主库。
 * 判分复用 ScoringService，与考试判分同一套规则，保证同一道题在两处得分一致。
 */
@Service
public class PracticeService {

    private static final String WRONG_KEY_PREFIX = "practice:wrong:";
    private static final String STAT_KEY_PREFIX = "practice:stat:";
    private static final int MAX_COUNT = 20;
    private static final int DEFAULT_FULL_SCORE = 5;

    private final QuestionMapper questionMapper;
    private final StringRedisTemplate redis;

    public PracticeService(QuestionMapper questionMapper, StringRedisTemplate redis) {
        this.questionMapper = questionMapper;
        this.redis = redis;
    }

    /**
     * 抽题：勾选“错题优先”时先取该用户错题本中符合筛选条件的题目，不足部分随机补齐。
     * 返回结果不含标准答案与解析，避免通过接口直接取答案。
     */
    public List<PracticeQuestion> pick(Long categoryId, String type, int count, boolean wrongFirst,
                                       Long userId) {
        int safeCount = Math.min(Math.max(count, 1), MAX_COUNT);
        String normalizedType = type == null || type.isBlank() ? null : type.trim().toUpperCase();
        LinkedHashMap<Long, PracticeQuestion> picked = new LinkedHashMap<>();

        if (wrongFirst) {
            List<Long> wrongIds = wrongQuestionIds(userId);
            if (!wrongIds.isEmpty()) {
                List<Question> wrongQuestions = questionMapper.selectBatchIds(wrongIds);
                Collections.shuffle(wrongQuestions);
                for (Question question : wrongQuestions) {
                    if (picked.size() >= safeCount) {
                        break;
                    }
                    if (matches(question, categoryId, normalizedType)) {
                        picked.put(question.getId(), toVo(question, true));
                    }
                }
            }
        }

        int remain = safeCount - picked.size();
        if (remain > 0) {
            List<Question> candidates = questionMapper.selectRandomForPractice(
                    categoryId, normalizedType, picked.keySet(), remain);
            for (Question question : candidates) {
                picked.putIfAbsent(question.getId(), toVo(question, false));
            }
        }
        if (picked.isEmpty()) {
            throw BizException.notFound("当前筛选条件下没有可练习的题目");
        }
        return new ArrayList<>(picked.values());
    }

    /** 单题作答：即时判分，错题入错题本、答对则移出，并累计个人统计。 */
    public PracticeFeedback answer(Long questionId, String answer, Long userId) {
        Question question = questionMapper.selectById(questionId);
        if (question == null) {
            throw BizException.notFound("题目不存在");
        }
        String submitted = answer == null ? "" : answer.trim();
        if (submitted.isEmpty()) {
            throw BizException.badRequest("答案不能为空");
        }
        int fullScore = question.getScore() == null ? DEFAULT_FULL_SCORE : question.getScore();
        ScoringService.ScoreResult result = ScoringService.isObjective(question.getType())
                ? ScoringService.scoreObjective(question.getType(), question.getAnswer(), submitted, fullScore)
                : ScoringService.scoreSubjective(question.getKeywords(), submitted, fullScore);

        if (result.correct()) {
            redis.opsForSet().remove(WRONG_KEY_PREFIX + userId, String.valueOf(questionId));
        } else {
            redis.opsForSet().add(WRONG_KEY_PREFIX + userId, String.valueOf(questionId));
        }
        String statKey = STAT_KEY_PREFIX + userId;
        redis.opsForHash().increment(statKey, "answered", 1);
        if (result.correct()) {
            redis.opsForHash().increment(statKey, "correct", 1);
        }
        return new PracticeFeedback(question.getId(), result.correct(), result.score(), fullScore,
                question.getAnswer(), question.getAnalysis(), result.comment(), stats(userId));
    }

    /** 个人刷题统计：正确率用整数百分比，避免前端再做一次除法取整。 */
    public PracticeStats stats(Long userId) {
        Map<Object, Object> values = redis.opsForHash().entries(STAT_KEY_PREFIX + userId);
        long answered = parseLong(values.get("answered"));
        long correct = parseLong(values.get("correct"));
        int accuracy = answered == 0 ? 0 : (int) (correct * 100 / answered);
        return new PracticeStats(answered, correct, accuracy, (long) wrongQuestionIds(userId).size());
    }

    private List<Long> wrongQuestionIds(Long userId) {
        Set<String> members = redis.opsForSet().members(WRONG_KEY_PREFIX + userId);
        if (members == null || members.isEmpty()) {
            return List.of();
        }
        List<Long> ids = new ArrayList<>(members.size());
        for (String member : members) {
            try {
                ids.add(Long.valueOf(member));
            } catch (NumberFormatException ignored) {
                // 脏数据直接跳过，不影响本次抽题
            }
        }
        return ids;
    }

    private static boolean matches(Question question, Long categoryId, String type) {
        if (categoryId != null && !categoryId.equals(question.getCategoryId())) {
            return false;
        }
        return type == null || type.equals(question.getType());
    }

    private static PracticeQuestion toVo(Question question, boolean fromWrongBook) {
        PracticeQuestion vo = new PracticeQuestion();
        vo.setQuestionId(question.getId());
        vo.setCategoryId(question.getCategoryId());
        vo.setType(question.getType());
        vo.setStem(question.getStem());
        vo.setOptions(question.getOptions());
        vo.setImageUrl(question.getImageUrl());
        vo.setDifficulty(question.getDifficulty());
        vo.setScore(question.getScore());
        vo.setFromWrongBook(fromWrongBook);
        return vo;
    }

    private static long parseLong(Object value) {
        if (value == null) {
            return 0L;
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}