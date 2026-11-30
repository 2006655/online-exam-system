package com.exam.online.service;

import com.exam.online.common.BizException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 判分规则引擎：纯函数实现，不依赖数据库，便于单元测试覆盖边界。
 * 所有得分以整型计算，先加后除均为整数运算，杜绝 0.1+0.2 类的浮点误差。
 */
public final class ScoringService {

    private ScoringService() {
    }

    public record ScoreResult(int score, boolean correct, String comment) {
    }

    public static boolean isObjective(String type) {
        return "SINGLE".equals(type) || "MULTIPLE".equals(type)
                || "JUDGE".equals(type) || "FILL".equals(type);
    }

    /** 客观题判分：答案完全一致才得满分，否则 0 分（无半分，避免浮点偏差）。 */
    public static ScoreResult scoreObjective(String type, String standardAnswer,
                                             String studentAnswer, int fullScore) {
        String student = normalize(type, studentAnswer);
        if (student.isEmpty()) {
            return new ScoreResult(0, false, "未作答");
        }
        String standard = normalize(type, standardAnswer);
        if ("FILL".equals(type)) {
            String[] standardBlanks = splitBlanks(standard);
            String[] studentBlanks = splitBlanks(student);
            if (standardBlanks.length != studentBlanks.length) {
                return new ScoreResult(0, false, "填空数量不符");
            }
            for (int i = 0; i < standardBlanks.length; i++) {
                // 填空题按“忽略大小写、忽略首尾空白”比对：英文单词与关键字大小写不应影响得分。
                if (!standardBlanks[i].equalsIgnoreCase(studentBlanks[i])) {
                    return new ScoreResult(0, false, "第 " + (i + 1) + " 空错误");
                }
            }
            return new ScoreResult(fullScore, true, "全部填空正确");
        }
        if (standard.equals(student)) {
            return new ScoreResult(fullScore, true, "答案正确");
        }
        return new ScoreResult(0, false, "答案与标准答案不一致");
    }

    /**
     * 主观题按采分点评分：命中数 / 采分点总数 × 满分，四舍五入到整数分。
     * 采用整数运算 (full*hits + total/2) / total 实现四舍五入。
     */
    public static ScoreResult scoreSubjective(String keywords, String studentAnswer, int fullScore) {
        List<String> points = splitKeywords(keywords);
        if (points.isEmpty()) {
            return new ScoreResult(0, false, "未配置采分关键词，需人工判卷");
        }
        String answer = studentAnswer == null ? "" : studentAnswer.trim().toLowerCase(Locale.ROOT);
        if (answer.isEmpty()) {
            return new ScoreResult(0, false, "未作答");
        }
        int hits = 0;
        List<String> missed = new ArrayList<>();
        for (String point : points) {
            if (answer.contains(point.toLowerCase(Locale.ROOT))) {
                hits++;
            } else {
                missed.add(point);
            }
        }
        int score = points.isEmpty() ? 0 : (fullScore * hits + points.size() / 2) / points.size();
        String comment = "命中采分点 " + hits + "/" + points.size()
                + (missed.isEmpty() ? "" : "，未命中：" + String.join("、", missed));
        return new ScoreResult(score, hits == points.size(), comment);
    }

    /** 规范化：去空白、全角逗号转半角；多选按字母排序，判断统一为 T/F。 */
    public static String normalize(String type, String answer) {
        if (answer == null) {
            return "";
        }
        String trimmed = answer.replace('\u3000', ' ')
                .replaceAll("\\s+", "")
                .replace("，", ",")
                .replace("；", ";");
        if ("MULTIPLE".equals(type)) {
            char[] letters = trimmed.toUpperCase(Locale.ROOT).toCharArray();
            Arrays.sort(letters);
            return new String(letters);
        }
        if ("JUDGE".equals(type)) {
            String lower = trimmed.toLowerCase(Locale.ROOT);
            if (lower.equals("对") || lower.equals("正确") || lower.equals("t")
                    || lower.equals("true") || lower.equals("1") || lower.equals("a")) {
                return "T";
            }
            if (lower.equals("错") || lower.equals("错误") || lower.equals("f")
                    || lower.equals("false") || lower.equals("0") || lower.equals("b")) {
                return "F";
            }
            return lower;
        }
        if ("SINGLE".equals(type)) {
            return trimmed.toUpperCase(Locale.ROOT);
        }
        return trimmed;
    }

    public static List<String> splitKeywords(String keywords) {
        if (keywords == null || keywords.isBlank()) {
            return List.of();
        }
        return Arrays.stream(keywords.split("[,，;；]"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private static String[] splitBlanks(String answer) {
        return Arrays.stream(answer.split("[;|]"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toArray(String[]::new);
    }

    /** 供导入等场景复用：校验主观题是否有可用采分点。 */
    public static void requireKeywords(String keywords) {
        if (splitKeywords(keywords).isEmpty()) {
            throw BizException.badRequest("主观题必须配置采分关键词");
        }
    }
}