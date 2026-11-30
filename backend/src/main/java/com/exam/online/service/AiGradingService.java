package com.exam.online.service;

import com.exam.online.config.AiGradingProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * AI 自动判卷。
 * 默认使用本地规则引擎（采分点命中率），不产生外部调用；
 * 仅当 exam.ai.enabled=true 且提供 api-key 时调用 OpenAI 兼容接口，
 * 接口超时或返回非法 JSON 时自动回退规则引擎，保证交卷事务不因外部服务不可用而失败。
 */
@Service
public class AiGradingService {

    private static final Logger log = LoggerFactory.getLogger(AiGradingService.class);

    private final AiGradingProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public AiGradingService(AiGradingProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.getTimeoutSeconds() * 1000);
        factory.setReadTimeout(properties.getTimeoutSeconds() * 1000);
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    public record AiGradeResult(int score, String comment, String model, boolean llmUsed) {
    }

    public AiGradeResult gradeSubjective(String stem, String keywords, String standardAnswer,
                                         String studentAnswer, int fullScore) {
        ScoringService.ScoreResult rule = ScoringService.scoreSubjective(keywords, studentAnswer, fullScore);
        if (!properties.isEnabled()) {
            return new AiGradeResult(rule.score(), "规则引擎判卷｜" + rule.comment(), "rule-engine", false);
        }
        try {
            AiGradeResult llm = callLlm(stem, keywords, standardAnswer, studentAnswer, fullScore);
            return llm;
        } catch (Exception e) {
            log.warn("大模型判卷失败，回退规则引擎: {}", e.getMessage());
            return new AiGradeResult(rule.score(), "规则引擎判卷（大模型不可用）｜" + rule.comment(),
                    "rule-engine", false);
        }
    }

    private AiGradeResult callLlm(String stem, String keywords, String standardAnswer,
                                  String studentAnswer, int fullScore) throws Exception {
        String systemPrompt = "你是一名严谨的阅卷教师。只能输出 JSON，不要输出解释文字。";
        String userPrompt = """
                请为下面的主观题评分，返回 JSON：{"score": 整数分, "comment": "不超过100字的评分说明"}。
                满分：%d；采分关键词：%s；参考答案：%s；题目：%s；考生作答：%s。
                评分要求：score 必须是 0 到 %d 之间的整数。
                """.formatted(fullScore, keywords, standardAnswer, stem, studentAnswer, fullScore);
        Map<String, Object> body = Map.of(
                "model", properties.getModel(),
                "temperature", 0,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)));

        String response = restClient.post()
                .uri(properties.getBaseUrl().replaceAll("/$", "") + "/chat/completions")
                .header("Authorization", "Bearer " + properties.getApiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);

        JsonNode root = objectMapper.readTree(response);
        String content = root.path("choices").path(0).path("message").path("content").asText("");
        JsonNode payload = objectMapper.readTree(extractJson(content));
        int score = Math.max(0, Math.min(fullScore, payload.path("score").asInt(0)));
        String comment = payload.path("comment").asText("大模型判卷");
        return new AiGradeResult(score, "大模型判卷｜" + comment, properties.getModel(), true);
    }

    private String extractJson(String content) {
        int start = content.indexOf('{');
        int end = content.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IllegalStateException("模型返回内容不是 JSON");
        }
        return content.substring(start, end + 1);
    }
}