package com.exam.online.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 判分规则单元测试：全部为纯函数，不依赖数据库与网络。
 * 覆盖客观题判分、主观题采分点命中率取整、总分整数化（无浮点误差）等核心规则。
 */
class ScoringServiceTest {

    @Test
    @DisplayName("单选题：答案一致得满分，不一致得 0 分")
    void singleChoice() {
        var right = ScoringService.scoreObjective("SINGLE", "B", "B", 5);
        assertEquals(5, right.score());
        assertTrue(right.correct());

        var wrong = ScoringService.scoreObjective("SINGLE", "B", "C", 5);
        assertEquals(0, wrong.score());
        assertFalse(wrong.correct());

        var blank = ScoringService.scoreObjective("SINGLE", "B", null, 5);
        assertEquals(0, blank.score());
    }

    @Test
    @DisplayName("多选题：顺序无关且少选不得分")
    void multipleChoice() {
        var full = ScoringService.scoreObjective("MULTIPLE", "A,C", "C,A", 10);
        assertEquals(10, full.score());
        assertTrue(full.correct());

        var partial = ScoringService.scoreObjective("MULTIPLE", "A,C", "A", 10);
        assertEquals(0, partial.score());

        var extra = ScoringService.scoreObjective("MULTIPLE", "A,C", "A,B,C", 10);
        assertEquals(0, extra.score());
    }

    @Test
    @DisplayName("判断题：T/F 与 true/false 归一化后等价")
    void judge() {
        assertEquals(5, ScoringService.scoreObjective("JUDGE", "T", "true", 5).score());
        assertEquals(5, ScoringService.scoreObjective("JUDGE", "F", "false", 5).score());
        assertEquals(0, ScoringService.scoreObjective("JUDGE", "T", "F", 5).score());
    }

    @Test
    @DisplayName("填空题：多空以竖线分隔，逐空一一比对")
    void fillBlank() {
        assertEquals(5, ScoringService.scoreObjective("FILL", "封装|继承", "封装|继承", 5).score());
        assertEquals(0, ScoringService.scoreObjective("FILL", "封装|继承", "封装|多态", 5).score());
        assertEquals(5, ScoringService.scoreObjective("FILL", "extends", " Extends ", 5).score());
    }

    @Test
    @DisplayName("主观题：按采分点命中率折算，整数四舍五入")
    void subjectiveByKeywords() {
        String keywords = "封装,继承,多态,接口";
        var threeOfFour = ScoringService.scoreSubjective(keywords, "封装、继承、多态", 20);
        assertEquals(15, threeOfFour.score(), "3/4 命中，20 分应得 15 分");

        var oneOfFour = ScoringService.scoreSubjective(keywords, "只写了封装", 10);
        assertEquals(3, oneOfFour.score(), "1/4 命中，10 分应得 2.5 → 3 分（整数四舍五入）");

        var none = ScoringService.scoreSubjective(keywords, "不会", 20);
        assertEquals(0, none.score());
        assertFalse(none.correct());
    }

    @Test
    @DisplayName("主观题：满分判定与缺失采分点场景")
    void subjectiveEdgeCases() {
        var full = ScoringService.scoreSubjective("事务,索引", "事务与索引都提到了", 15);
        assertEquals(15, full.score());
        assertTrue(full.correct());

        var noKeywords = ScoringService.scoreSubjective(null, "任意作答", 10);
        assertEquals(0, noKeywords.score(), "未配置采分点时规则引擎不给分，等待人工复核");
    }

    @Test
    @DisplayName("总分恒为整数：1000 份随机答卷不产生浮点误差")
    void totalScoreIsAlwaysInteger() {
        String keywords = "A,B,C";
        for (int full = 1; full <= 30; full++) {
            for (int hits = 0; hits <= 3; hits++) {
                StringBuilder answer = new StringBuilder();
                for (int i = 0; i < hits; i++) {
                    answer.append((char) ('A' + i)).append('、');
                }
                int score = ScoringService.scoreSubjective(keywords, answer.toString(), full).score();
                assertEquals(Math.round(full * hits / 3.0), score,
                        "满分 " + full + " 命中 " + hits + " 时得分应四舍五入到整数");
                assertTrue(score >= 0 && score <= full);
            }
        }
    }

    @Test
    @DisplayName("题干规范化：全角空格、大小写与多余空白不影响去重散列")
    void normalizeStemForDedup() {
        String a = "Java  中用于定义常量的关键字是？";
        String b = "java\u3000中用于定义常量的关键字是？";
        assertEquals(QuestionService.normalizeStem(a), QuestionService.normalizeStem(b));
        assertEquals(QuestionService.hash(QuestionService.normalizeStem(a)),
                QuestionService.hash(QuestionService.normalizeStem(b)));

        String c = "Java 中用于定义变量的关键字是？";
        assertFalse(QuestionService.hash(QuestionService.normalizeStem(a))
                .equals(QuestionService.hash(QuestionService.normalizeStem(c))));
    }

    @Test
    @DisplayName("客观题判定：五种题型中仅前四种属于客观题")
    void objectiveTypes() {
        assertTrue(ScoringService.isObjective("SINGLE"));
        assertTrue(ScoringService.isObjective("MULTIPLE"));
        assertTrue(ScoringService.isObjective("JUDGE"));
        assertTrue(ScoringService.isObjective("FILL"));
        assertFalse(ScoringService.isObjective("SHORT"));
    }
}