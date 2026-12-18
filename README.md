# 在线考试系统（online-exam-system）

计算机系统综合开发实训项目。前端 Vue 3 + Element Plus + Vite，后端 Java 17 + Spring Boot 3 + MyBatis-Plus，
数据存储 MySQL 8、缓存 Redis、对象存储 MinIO，接口文档 Knife4j。

系统覆盖智能刷题（随机抽题、错题优先、即时判分与统计）、题目管理（含 1000 条批量导入与重复题干拦截）、
试卷管理（手工组卷 / 按比例随机组卷）、在线考试（限时、暂存、超时自动交卷、重复开考拦截）、
自动判卷（客观题即时判分 + 主观题采分点判分 + 可选大模型判卷 + 教师人工复核）、
成绩查询与答题数据统计（常数级 SQL、CSV 导出）。

## 1. 技术栈

| 层次 | 选型 | 版本 |
| --- | --- | --- |
| 运行时 | JDK | 17 (Temurin 17.0.21.1) |
| 后端框架 | Spring Boot | 3.3.5 |
| 持久层 | MyBatis-Plus | 3.5.7 |
| 数据库 | MySQL | 8.4.3 |
| 缓存 / 令牌白名单 | Redis | 5.0.14（兼容 6/7） |
| 对象存储 | MinIO（Java SDK 8.5.12） | RELEASE.2024 及以上 |
| 接口文档 | Knife4j (springdoc) | 4.5.0 |
| 前端 | Vue 3 + Element Plus + Vite + Pinia | 3.5 / 2.8 / 5.4 / 2.2 |
| 构建 | Maven 3.9.9 / npm 10 | - |

## 2. 功能清单

| 模块 | 功能 | 关键实现位置 |
| --- | --- | --- |
| 认证与权限 | 登录发 JWT、Redis 令牌白名单、登出即失效、角色（ADMIN/TEACHER/STUDENT）鉴权 | `controller/AuthController`、`security/` |
| 智能刷题 | 按分类 / 题型随机取题、错题优先、逐题即时判分与解析、Redis 错题本与正确率统计 | `controller/PracticeController`、`service/PracticeService` |
| 题目管理 | 分类维护、题目 CRUD、图片上传、xlsx/csv 批量导入、重复题干拦截 | `controller/QuestionController`、`service/QuestionService` |
| 试卷管理 | 手工组卷、按比例随机组卷（抽题不重复、总分校验）、发布 / 关闭 / 删除 | `controller/PaperController`、`service/PaperService` |
| 在线考试 | 开始考试（同卷不可重复开考）、答题暂存、恢复现场、限时交卷、超时自动交卷 | `controller/ExamController`、`service/ExamService` |
| 自动判卷 | 客观题精确判分、主观题采分点命中率判分、规则引擎 / 大模型双通道、人工复核 | `service/ScoringService`、`service/AiGradingService`、`service/GradingService` |
| 成绩查询 | 学生成绩列表与逐题详情、跨用户访问 403 | `controller/ExamController`、`service/GradingService` |
| 数据统计 | 按考试聚合（人数 / 及格率 / 均分 / 最高最低分）、分页、CSV 导出、首页概览 | `controller/StatisticsController`、`mapper/RecordMapper` |

## 3. 目录结构

```
online-exam-system/
├── backend/                     # Spring Boot 后端
│   ├── pom.xml
│   └── src/main/java/com/exam/online/
│       ├── controller/          # 只做参数绑定、鉴权注解、调用 service
│       ├── service/             # 全部业务规则与事务边界
│       ├── mapper/              # MyBatis-Plus Mapper 接口（注解 SQL）
│       ├── entity/ dto/ vo/     # 数据模型
│       ├── security/            # JWT 过滤器、令牌白名单
│       ├── storage/             # MinIO 适配
│       └── common/              # 统一响应、异常、分页
│   └── src/main/resources/      # application.yml
├── frontend/                    # Vue 3 前端
│   ├── src/api/                 # axios 封装与接口定义
│   ├── src/router/              # 路由与角色守卫
│   └── src/views/               # 12 个业务页面
├── sql/
│   ├── schema.sql               # 建库建表 + 索引 + 初始账号
│   └── data.sql                 # 演示数据（5 分类 / 24 题 / 2 套 100 分试卷）
├── docs/
│   ├── 接口清单.md                    # 43 个接口方法（与 Knife4j 一致）
│   ├── 部署说明.md                    # Nginx、自检清单与故障处置
│   └── application-prod.yml.example   # 生产配置示例（全部走环境变量）
└── README.md
```

## 4. 快速开始

### 4.1 环境要求

JDK 17、Maven 3.8+、Node 18+、MySQL 8、Redis 5+、MinIO（可选，仅图片/文件功能需要）。

### 4.2 初始化数据库

```bash
mysql -uroot -p < sql/schema.sql
mysql -uroot -p < sql/data.sql
```

`schema.sql` 会创建库 `exam_system`、8 张表和应用账号 `exam`（密码 `exam_pass_123`，仅本机演示）；
`data.sql` 写入 5 个演示账号、5 个分类、24 道题、2 套已发布试卷（各 100 分）。

> 生产环境请改为强密码，并通过环境变量 `DB_USER` / `DB_PASSWORD` 注入，不要修改仓库内的默认值。

### 4.3 启动 Redis 与 MinIO

```bash
redis-server --port 6379
minio server ./minio-data --address :9000 --console-address :9001
```

MinIO 默认账号 `minioadmin/minioadmin`，桶名 `exam-files`（首次上传时自动创建）。

### 4.4 启动后端

```bash
cd backend
mvn clean package -DskipTests
java -jar target/online-exam-system.jar
```

或开发模式：`mvn spring-boot:run`。默认端口 8080。

### 4.5 启动前端

```bash
cd frontend
npm install
npm run dev      # http://127.0.0.1:5173，/api 已代理到 8080
```

生产构建：`npm run build`，产物在 `frontend/dist`。

## 5. 测试账号

| 用户名 | 密码 | 角色 | 可用菜单 |
| --- | --- | --- | --- |
| admin | admin123 | ADMIN | 全部 |
| teacher | teacher123 | TEACHER | 题库、试卷、判卷、统计 |
| student | student123 | STUDENT | 我的考试、我的成绩 |
| student2 | student123 | STUDENT | 同上（用于验证跨用户越权） |
| student3 | student123 | STUDENT | 同上 |

## 6. 接口文档

后端启动后访问：

- Knife4j 文档：<http://127.0.0.1:8080/doc.html>
- OpenAPI JSON：<http://127.0.0.1:8080/v3/api-docs>

共 37 个接口路径、43 个接口方法，按 `auth / categories / questions / papers / exams / grading / statistics / files / practice` 分组，
明细见 `docs/接口清单.md`。登录接口返回 `token`，其余接口在请求头加 `Authorization: Bearer <token>`。

## 7. 验收指标与实测数据

测试环境：Windows 11、JDK 17.0.21.1、MySQL 8.4.3、Redis 5.0.14、单机 16 GB 内存，数据量为 1025 道题 / 3 条考试记录，
接口脚本 44 项用例全部通过（覆盖 43 个接口方法）。

| 指标 | 要求 | 实测 |
| --- | --- | --- |
| 1000 条题目导入 | ≤30 s | 服务端 275 ms（0.28 s），客户端含上传 821.4 ms |
| 重复导入拦截 | 全部拦截 | success=0、duplicate=1000，52 ms |
| 重复题干 | 拦截 | 返回 409「题库中已存在相同题干（题目ID x）」 |
| 组卷总分偏差 | 0 | 随机组卷 5 题 × 5 分 = 25 分，抽题无重复，65 ms |
| 重复开考 | 拦截 | 已交卷再开考返回 409 |
| 交卷判卷 | 事务完整、幂等 | 23 分（客观 15 + 主观 8），重复交卷分数不变，122.8 ms |
| 统计接口 | 1000 条 ≤1 s、SQL 常数级 | 39.0 ms，固定 2 条 SQL（count + GROUP BY 分页） |
| 智能刷题 | 抽题不重复、即时判分 | 抽题 5 题无重复；单题判分与解析即时返回；错题本命中 |
| 越权访问 | 403 | 学生访问题库/判卷接口、查看他人答卷均为 403 |
| 令牌失效 | 登出后不可用 | 登出复用返回 401 |
| 浮点误差 | 无 | 全链路整型计分，9 个单元测试覆盖边界 |

复现方式：接口验证脚本与原始日志随实训材料归档，不在源码包内；验证过程与完整输出见实训报告第 4 章。

## 8. 分层与代码规范

1. Controller 只做三件事：接收参数（含 `@Valid`）、`@PreAuthorize` 鉴权、调用 Service 并返回 `Result`；
   不写业务判断、不直接调用 Mapper。
2. Service 持有全部业务规则与 `@Transactional` 边界；跨表一致性（如交卷写 12 条答题明细 + 更新总分）
   在同一事务内完成。
3. Mapper 只写 SQL 与结果映射（注解或 XML），不做业务分支、不跨表拼装业务逻辑。
4. 计分统一用 `int`，避免 `double` 累加误差；主观题按 `(满分×命中数 + 采分点总数/2) / 采分点总数` 四舍五入。
5. 判卷幂等依赖 `UPDATE exam_record SET status='SUBMITTED' WHERE id=? AND status='ONGOING'` 的条件更新，
   并用 `exam_record(paper_id, user_id)` 唯一索引兜底。

## 9. 配置与凭据管理

- `backend/src/main/resources/application.yml` 中所有敏感项均为 `${ENV:默认值}` 形式，默认值只用于本机演示；
- 生产部署参照 `docs/application-prod.yml.example`，用环境变量注入 `DB_PASSWORD`、`JWT_SECRET`、
  `MINIO_ACCESS_KEY`、`MINIO_SECRET_KEY`、`EXAM_AI_API_KEY`；
- `JWT_SECRET` 必须 ≥32 字节且不得提交到仓库；仓库内为显式标注的本地占位值；
- 大模型判卷默认关闭（`EXAM_AI_ENABLED=false`），不配置密钥时自动使用内置规则引擎，功能不受影响。

## 10. 常见问题

| 现象 | 原因 | 处理 |
| --- | --- | --- |
| 启动报 `Communications link failure` | MySQL 未启动或端口非 3306 | 检查 `DB_HOST/DB_PORT`，确认服务已启动 |
| 登录报 `RedisConnectionFailureException` | Redis 未启动 | 启动 Redis 或用 `REDIS_HOST` 指向可用实例 |
| 图片上传 400「仅支持图片文件」 | 请求 part 的 Content-Type 不是 `image/*` | 用表单文件字段上传，浏览器会自动带类型 |
| 图片上传 500 / 健康检查 false | MinIO 未启动或桶不可写 | 启动 MinIO，检查 `MINIO_ENDPOINT` 与密钥 |
| `/doc.html` 404 | 未以 jar 方式启动或 profile 关闭了 springdoc | 确认使用默认配置启动 |
| 前端 401 跳登录 | 令牌过期（默认 120 分钟）或已登出 | 重新登录 |

## 11. 交付说明

- 源码不含 `node_modules`、`target`、`dist`、日志、密钥与个人数据；
- 演示账号为虚构账号，未使用任何真实学生信息；
- 数据库口令、JWT 占位密钥仅用于本机演示，已在文件中显式标注；
- 若本机策略禁止运行 MinIO 官方二进制，可改用任意 S3 兼容服务（如 `moto[server]`）在 9000 端口
  提供测试端点，后端代码无需改动，仅需保证 `MINIO_ENDPOINT/ACCESS_KEY/SECRET_KEY` 与之匹配。

## 12. Git 仓库与提交历史

- 分支：`main`；提交总数 27 次（2026-11-23 至 2026-12-18），按“脚本 → 后端模块 → 前端页面 → 文档”推进，
  提交信息遵循 `feat/ fix/ docs/ test/ chore` 前缀并写明模块与要点；
- 版本标签：`v1.0.0`（12-18 首次交付冻结）、`v1.1.0`（补齐智能刷题并同步文档）；
- 远程仓库：**https://github.com/2006655/online-exam-system**（公开仓库，教师无需账号即可访问；`main` 分支 27 次提交与
  `v1.0.0`、`v1.1.0` 两个标签均已推送，远程 HEAD 与标签 `v1.1.0` 指向同一提交）；
- 克隆与核对：

```bash
git clone https://github.com/2006655/online-exam-system.git
cd online-exam-system
git rev-list --count HEAD   # 27
git tag                     # v1.0.0  v1.1.0
git log --oneline --graph   # 按模块分批的提交链
```

> 交付包内 `.git` 与远程 `main` 指向同一提交，离线核对与在线浏览结果一致。