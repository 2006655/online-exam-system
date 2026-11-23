-- =====================================================================
-- 在线考试系统 数据库初始化脚本
-- 环境：MySQL 8.0+  字符集：utf8mb4
-- 说明：脚本可重复执行（先 DROP 再 CREATE），仅用于本地/教学环境。
-- 执行方式： mysql -u root -p < schema.sql
-- =====================================================================

DROP DATABASE IF EXISTS exam_system;
CREATE DATABASE exam_system DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE exam_system;

-- 用户表
CREATE TABLE sys_user (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username    VARCHAR(50)  NOT NULL COMMENT '登录名',
    password    VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码散列',
    real_name   VARCHAR(50)  NOT NULL COMMENT '姓名',
    role        VARCHAR(20)  NOT NULL COMMENT '角色：ADMIN/TEACHER/STUDENT',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
    deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username),
    KEY idx_user_role (role)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='用户表';

-- 题目分类表
CREATE TABLE question_category (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    name        VARCHAR(50) NOT NULL COMMENT '分类名称',
    parent_id   BIGINT      NOT NULL DEFAULT 0 COMMENT '父分类，0 为根',
    sort_no     INT         NOT NULL DEFAULT 0 COMMENT '排序号',
    deleted     TINYINT     NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_category_name (name, parent_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='题目分类表';

-- 题目表（题干散列唯一，用于重复题干拦截）
CREATE TABLE question (
    id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    category_id BIGINT        NOT NULL COMMENT '所属分类',
    type        VARCHAR(20)   NOT NULL COMMENT 'SINGLE/MULTIPLE/JUDGE/FILL/SHORT',
    stem        VARCHAR(1000) NOT NULL COMMENT '题干',
    options     JSON          NULL COMMENT '选项：[{"key":"A","content":"..."}]',
    answer      VARCHAR(500)  NOT NULL COMMENT '标准答案',
    analysis    VARCHAR(1000) NULL COMMENT '解析',
    keywords    VARCHAR(255)  NULL COMMENT '主观题采分关键词，逗号分隔',
    difficulty  TINYINT       NOT NULL DEFAULT 3 COMMENT '难度 1-5',
    score       INT           NOT NULL DEFAULT 5 COMMENT '默认分值（整数，避免浮点误差）',
    stem_hash   CHAR(32)      NOT NULL COMMENT '去重散列 MD5(规范化题干)',
    image_url   VARCHAR(500)  NULL COMMENT '题干图片 URL（MinIO）',
    create_by   BIGINT        NULL COMMENT '创建人',
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_question_stem_hash (stem_hash),
    KEY idx_question_category (category_id),
    KEY idx_question_type (type)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='题目表';

-- 试卷表
CREATE TABLE exam_paper (
    id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    title            VARCHAR(100) NOT NULL COMMENT '试卷标题',
    description      VARCHAR(500) NULL COMMENT '说明',
    duration_minutes INT          NOT NULL COMMENT '考试时长（分钟）',
    total_score      INT          NOT NULL DEFAULT 0 COMMENT '总分',
    question_count   INT          NOT NULL DEFAULT 0 COMMENT '题目数',
    pass_score       INT          NOT NULL DEFAULT 60 COMMENT '及格分',
    status           VARCHAR(20)  NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/PUBLISHED/CLOSED',
    start_time       DATETIME     NULL COMMENT '开放开始时间',
    end_time         DATETIME     NULL COMMENT '开放结束时间',
    create_by        BIGINT       NULL COMMENT '创建人',
    deleted          TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    create_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_paper_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='试卷表';

-- 试卷题目关联表（唯一约束保证同一试卷不重复抽题）
CREATE TABLE exam_paper_question (
    id          BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    paper_id    BIGINT NOT NULL COMMENT '试卷ID',
    question_id BIGINT NOT NULL COMMENT '题目ID',
    score       INT    NOT NULL COMMENT '该题在本卷分值（整数）',
    sort_no     INT    NOT NULL DEFAULT 0 COMMENT '题序',
    PRIMARY KEY (id),
    UNIQUE KEY uk_paper_question (paper_id, question_id),
    KEY idx_pq_question (question_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='试卷题目关联表';

-- 考试记录表（同一考生同一试卷仅一条，数据库层面阻止重复开考）
CREATE TABLE exam_record (
    id               BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    paper_id         BIGINT      NOT NULL COMMENT '试卷ID',
    user_id          BIGINT      NOT NULL COMMENT '考生ID',
    status           VARCHAR(20) NOT NULL DEFAULT 'ONGOING' COMMENT 'ONGOING/SUBMITTED/GRADING/FINISHED',
    start_time       DATETIME    NOT NULL COMMENT '开考时间',
    deadline         DATETIME    NOT NULL COMMENT '交卷截止时间',
    submit_time      DATETIME    NULL COMMENT '交卷时间',
    objective_score  INT         NOT NULL DEFAULT 0 COMMENT '客观题得分',
    subjective_score INT         NOT NULL DEFAULT 0 COMMENT '主观题得分',
    total_score      INT         NOT NULL DEFAULT 0 COMMENT '总分',
    passed           TINYINT     NOT NULL DEFAULT 0 COMMENT '是否及格',
    duration_seconds INT         NOT NULL DEFAULT 0 COMMENT '用时（秒）',
    auto_graded      TINYINT     NOT NULL DEFAULT 1 COMMENT '1自动判卷 0人工复核',
    graded_by        BIGINT      NULL COMMENT '判卷人（学生ID为0表示系统）',
    graded_time      DATETIME    NULL COMMENT '判卷时间',
    create_time      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_record_paper_user (paper_id, user_id),
    KEY idx_record_user (user_id),
    KEY idx_record_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='考试记录表';

-- 答题明细表
CREATE TABLE exam_answer (
    id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    record_id   BIGINT        NOT NULL COMMENT '考试记录ID',
    question_id BIGINT        NOT NULL COMMENT '题目ID',
    answer      VARCHAR(2000) NULL COMMENT '考生作答',
    score       INT           NOT NULL DEFAULT 0 COMMENT '本题得分',
    full_score  INT           NOT NULL COMMENT '本题满分',
    correct     TINYINT       NOT NULL DEFAULT 0 COMMENT '是否正确/达标',
    graded      TINYINT       NOT NULL DEFAULT 0 COMMENT '是否已判分',
    comment     VARCHAR(500)  NULL COMMENT '判卷说明',
    PRIMARY KEY (id),
    UNIQUE KEY uk_answer_record_question (record_id, question_id),
    KEY idx_answer_record (record_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='答题明细表';

-- 批量导入任务表
CREATE TABLE import_task (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    file_name     VARCHAR(200) NOT NULL COMMENT '原始文件名',
    object_name   VARCHAR(300) NULL COMMENT 'MinIO 对象名',
    total_count   INT          NOT NULL DEFAULT 0 COMMENT '解析总条数',
    success_count INT          NOT NULL DEFAULT 0 COMMENT '成功条数',
    fail_count    INT          NOT NULL DEFAULT 0 COMMENT '失败/重复条数',
    status        VARCHAR(20)  NOT NULL COMMENT 'SUCCESS/PARTIAL/FAILED',
    message       VARCHAR(500) NULL COMMENT '失败原因摘要',
    cost_millis   BIGINT       NOT NULL DEFAULT 0 COMMENT '耗时（毫秒）',
    create_by     BIGINT       NULL COMMENT '操作人',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_import_user (create_by)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='批量导入任务表';