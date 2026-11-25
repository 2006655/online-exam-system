package com.exam.online.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 批量导入任务，用于记录导入规模与耗时证据。
 */
@Data
@TableName("import_task")
public class ImportTask {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String fileName;

    private String objectName;

    private Integer totalCount;

    private Integer successCount;

    private Integer failCount;

    /** SUCCESS / PARTIAL / FAILED */
    private String status;

    private String message;

    private Long costMillis;

    private Long createBy;

    private LocalDateTime createTime;
}