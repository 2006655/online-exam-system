package com.exam.online.task;

import com.exam.online.entity.ExamRecord;
import com.exam.online.mapper.RecordMapper;
import com.exam.online.service.GradingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * 超时交卷扫描。每 30 秒扫描一次到期未交的考试记录，
 * 用 Redis 短锁避免多实例重复处理（单机部署时同样起到去重作用）。
 */
@Component
public class ExamTimeoutTask {

    private static final Logger log = LoggerFactory.getLogger(ExamTimeoutTask.class);
    private static final String LOCK_PREFIX = "exam:timeout-lock:";

    private final RecordMapper recordMapper;
    private final GradingService gradingService;
    private final StringRedisTemplate redis;

    public ExamTimeoutTask(RecordMapper recordMapper, GradingService gradingService,
                           StringRedisTemplate redis) {
        this.recordMapper = recordMapper;
        this.gradingService = gradingService;
        this.redis = redis;
    }

    @Scheduled(fixedDelay = 30_000, initialDelay = 10_000)
    public void submitExpiredRecords() {
        List<ExamRecord> expired = recordMapper.selectExpiredOngoing(50);
        if (expired.isEmpty()) {
            return;
        }
        for (ExamRecord record : expired) {
            String lockKey = LOCK_PREFIX + record.getId();
            Boolean locked = redis.opsForValue().setIfAbsent(lockKey, "1", Duration.ofMinutes(2));
            if (!Boolean.TRUE.equals(locked)) {
                continue;
            }
            try {
                gradingService.finishExpired(record);
            } catch (Exception e) {
                log.error("超时自动交卷失败: recordId={}", record.getId(), e);
            }
        }
        log.info("超时交卷扫描完成，处理 {} 条", expired.size());
    }
}