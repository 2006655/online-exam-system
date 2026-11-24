-- =====================================================================
-- 在线考试系统 初始化数据（演示 / 验收用）
-- 依赖 schema.sql 执行完毕后运行： mysql -u root -p exam_system < data.sql
-- 测试账号：admin/admin123（管理员）、teacher/teacher123（教师）、
--           student/student123、student2/student123、student3/student123（学生）
-- 注意：密码为 BCrypt 散列，仅用于教学演示环境，生产环境必须强制修改。
-- =====================================================================

USE exam_system;

SET NAMES utf8mb4;

-- 用户
INSERT INTO sys_user (id, username, password, real_name, role, status) VALUES
  (1, 'admin', '$2a$10$EgHFWU9rIvf2nrcElfOtueqVdjO6cGWjDHlBddTyD/TLNEDR4RxKu', '系统管理员', 'ADMIN', 1),
  (2, 'teacher', '$2a$10$Wz8x1JCo29zeU25UdQANYu7XZdJBfElObOXVMdr62sSHURHJb0WAm', '张老师', 'TEACHER', 1),
  (3, 'student', '$2a$10$eMR7WVddLtssi5MwzHq18OnNEj0sEeaAmSeaxWy/xVk4BC6hocNJq', '李同学', 'STUDENT', 1),
  (4, 'student2', '$2a$10$sdaEB3.dVpdoKMSpcKcyeu19LerKvhmTLWZblY6iixhCm03himw.e', '王同学', 'STUDENT', 1),
  (5, 'student3', '$2a$10$MmuuPqntpVxOOjXbLklb8eBcnwe6hbMw8P6nht47cnKb7UkVIcYge', '赵同学', 'STUDENT', 1);

-- 题目分类
INSERT INTO question_category (id, name, parent_id, sort_no) VALUES
  (1, 'Java 基础', 0, 1),
  (2, '数据库原理', 0, 2),
  (3, '计算机网络', 0, 3),
  (4, '软件工程', 0, 4),
  (5, '数据结构', 0, 5);

-- 题目（stem_hash = MD5(规范化题干)，与 QuestionService.normalizeStem 一致）
INSERT INTO question (id, category_id, type, stem, options, answer, analysis, keywords, difficulty, score, stem_hash, create_by) VALUES
  (1, 1, 'SINGLE', 'Java 中用于定义常量的关键字是？', '[{"key": "A", "content": "class"}, {"key": "B", "content": "final"}, {"key": "C", "content": "static"}, {"key": "D", "content": "void"}]', 'B', 'final 修饰的变量只能赋值一次，用于定义常量。', NULL, 2, 5, 'dac714ff9cdb53db28cd1f9bc8799f6c', 2),
  (2, 1, 'SINGLE', '下列选项中，不属于 Java 基本数据类型的是？', '[{"key": "A", "content": "int"}, {"key": "B", "content": "boolean"}, {"key": "C", "content": "String"}, {"key": "D", "content": "double"}]', 'C', 'String 是引用类型，其本质是 java.lang.String 类。', NULL, 1, 5, 'ec4e53c92eab4360e38ec2ce96ae312e', 2),
  (3, 1, 'MULTIPLE', '下列属于 Java 面向对象三大特征的是？', '[{"key": "A", "content": "封装"}, {"key": "B", "content": "继承"}, {"key": "C", "content": "多态"}, {"key": "D", "content": "编译"}]', 'A,B,C', '面向对象三大特征是封装、继承、多态，编译属于语言处理过程。', NULL, 1, 10, '9b76da14f25bce7c4b84573860fe0a14', 2),
  (4, 1, 'JUDGE', 'Java 中的 String 是不可变对象，任何修改都会产生新的对象。', NULL, 'T', 'String 内部字符数组被 final 修饰，拼接会生成新对象。', NULL, 2, 5, '652b7908fdb8e24fa8b37a15a1ab2c7f', 2),
  (5, 1, 'FILL', 'Java 中通过 ____ 关键字实现类的继承。', NULL, 'extends', '类继承使用 extends，接口实现使用 implements。', NULL, 1, 5, 'c5a6e709ed1955e1543aac4a7a826c98', 2),
  (6, 1, 'SHORT', '简述 Java 接口与抽象类的主要区别。', NULL, '接口只定义行为规范，抽象类可包含成员变量、构造方法与已实现方法；一个类可实现多个接口但只能继承一个抽象类。', '考察点：从成员变量、构造方法、方法实现、继承数量四个维度对比。', '多继承,抽象方法,成员变量,构造方法,默认方法', 3, 20, '1ccccf42347cddbe665c7b849385482c', 2),
  (7, 1, 'SINGLE', '下列集合类中，属于线程安全实现的是？', '[{"key": "A", "content": "ArrayList"}, {"key": "B", "content": "HashMap"}, {"key": "C", "content": "Vector"}, {"key": "D", "content": "LinkedList"}]', 'C', 'Vector 的方法使用 synchronized 修饰，属于早期线程安全集合。', NULL, 2, 5, '7c907cdde07328818e9769a1832e4de9', 2),
  (8, 1, 'MULTIPLE', '关于 JVM 垃圾回收，下列说法正确的有？', '[{"key": "A", "content": "不可达对象可以被回收"}, {"key": "B", "content": "调用 System.gc() 会立即完成回收"}, {"key": "C", "content": "分代回收包含新生代与老年代"}, {"key": "D", "content": "GC 一定会导致全部线程停顿"}]', 'A,C', 'System.gc() 只是建议 JVM 回收；并非所有收集器都会全停顿。', NULL, 4, 10, '72f80f6527a21ed9c24a38a6c4ed1b8c', 2),
  (9, 2, 'SINGLE', 'MySQL InnoDB 存储引擎默认的事务隔离级别是？', '[{"key": "A", "content": "READ UNCOMMITTED"}, {"key": "B", "content": "READ COMMITTED"}, {"key": "C", "content": "REPEATABLE READ"}, {"key": "D", "content": "SERIALIZABLE"}]', 'C', 'InnoDB 默认隔离级别为可重复读，通过 MVCC 与间隙锁避免幻读。', NULL, 2, 15, 'e459dafb3d79076c9fe09c38662dcbac', 2),
  (10, 2, 'MULTIPLE', '事务的 ACID 特性包括？', '[{"key": "A", "content": "原子性"}, {"key": "B", "content": "一致性"}, {"key": "C", "content": "隔离性"}, {"key": "D", "content": "持久性"}]', 'A,B,C,D', 'ACID 指原子性、一致性、隔离性、持久性。', NULL, 1, 10, 'acfd5ea8cfdde7c66c72fab25fc61ba5', 2),
  (11, 2, 'JUDGE', 'MySQL 的唯一索引允许多行取值为 NULL。', NULL, 'T', '唯一索引只约束非 NULL 值的唯一性，多行 NULL 不冲突。', NULL, 3, 5, '2f418e2f8b7e9c120c27be9bbfaa607d', 2),
  (12, 2, 'FILL', 'SQL 中对查询结果去重需要使用 ____ 关键字。', NULL, 'DISTINCT', 'SELECT DISTINCT 用于对结果集去重。', NULL, 1, 5, '9e7fee33ebf33928f2cd2088f26f5f17', 2),
  (13, 2, 'SHORT', '简述数据库索引失效的常见场景。', NULL, '对索引列使用函数或表达式、隐式类型转换、前导模糊匹配、使用不等于或 OR 连接非索引列、联合索引未遵循最左前缀等都会导致索引失效。', '考察点：是否能用 EXPLAIN 验证索引命中情况。', '函数,类型转换,前导模糊,最左前缀,不等于', 4, 30, '87b125616bee57a1dbef61a59af88338', 2),
  (14, 2, 'SINGLE', '查看 MySQL 执行计划应使用下列哪条语句？', '[{"key": "A", "content": "SHOW INDEX"}, {"key": "B", "content": "EXPLAIN"}, {"key": "C", "content": "DESCRIBE TABLE"}, {"key": "D", "content": "SHOW STATUS"}]', 'B', 'EXPLAIN 用于输出查询执行计划，可用于分析索引命中情况。', NULL, 2, 10, 'e23dadd3928384af4a23af943e50f489', 2),
  (15, 3, 'SINGLE', 'HTTP 状态码 403 表示的含义是？', '[{"key": "A", "content": "资源未找到"}, {"key": "B", "content": "禁止访问"}, {"key": "C", "content": "服务器内部错误"}, {"key": "D", "content": "临时重定向"}]', 'B', '403 Forbidden 表示服务器理解请求但拒绝执行，常用于权限不足。', NULL, 1, 5, '5cde7eab560f37cc70f0bb0838becca2', 2),
  (16, 3, 'JUDGE', 'HTTPS 协议默认使用 443 端口。', NULL, 'T', 'HTTP 默认 80，HTTPS 默认 443。', NULL, 1, 5, '5c3894ccd161c3f09bc785c9ecf484f5', 2),
  (17, 3, 'MULTIPLE', 'TCP 三次握手的主要目的包括？', '[{"key": "A", "content": "同步双方初始序列号"}, {"key": "B", "content": "确认双方收发能力正常"}, {"key": "C", "content": "协商接收窗口大小"}, {"key": "D", "content": "协商对称加密密钥"}]', 'A,B,C', '加密密钥协商由 TLS 完成，不属于 TCP 握手。', NULL, 3, 10, '0cad5fcbbf3f30ce0befcda555c9ec87', 2),
  (18, 3, 'FILL', 'DNS 服务默认使用的端口号是 ____。', NULL, '53', 'DNS 使用 UDP/TCP 53 端口。', NULL, 1, 5, 'd721250f535822cb8287019e85a8cbf5', 2),
  (19, 4, 'SINGLE', '敏捷开发中常见的迭代周期长度是？', '[{"key": "A", "content": "1-4 周"}, {"key": "B", "content": "3-6 个月"}, {"key": "C", "content": "1 年"}, {"key": "D", "content": "3 年"}]', 'A', '敏捷迭代通常为 1-4 周的短周期。', NULL, 1, 5, '8f7cf10360bb947ec48415669be2bc13', 2),
  (20, 4, 'SHORT', '简述分层架构中 controller、service、mapper 三层各自的职责边界。', NULL, 'controller 负责协议转换与参数校验，不写业务规则；service 承载业务规则、事务边界与跨表编排；mapper 只负责数据访问，不包含业务判断。', '考察点：三层职责边界是否清晰，业务规则是否下沉到 service。', '参数校验,业务规则,事务,数据访问,分层', 3, 15, '9a7b8144d10e2d426aaa7a78198f0cd3', 2),
  (21, 4, 'JUDGE', '单元测试应尽量不依赖数据库、网络等外部资源。', NULL, 'T', '单元测试应保持独立、可重复，外部依赖通常以桩或内存实现替代。', NULL, 2, 5, 'a2ab2d16a7dbf2c5a5d3fd376b994538', 2),
  (22, 5, 'SINGLE', '具有 n 个结点的完全二叉树的深度为？', '[{"key": "A", "content": "log2(n)"}, {"key": "B", "content": "⌊log2(n)⌋+1"}, {"key": "C", "content": "n/2"}, {"key": "D", "content": "n-1"}]', 'B', '完全二叉树深度为 ⌊log2(n)⌋+1。', NULL, 3, 5, 'ed409b6a05ecbeeff5552093fd5de5ec', 2),
  (23, 5, 'MULTIPLE', '下列排序算法中平均时间复杂度为 O(n log n) 的有？', '[{"key": "A", "content": "快速排序"}, {"key": "B", "content": "归并排序"}, {"key": "C", "content": "冒泡排序"}, {"key": "D", "content": "堆排序"}]', 'A,B,D', '冒泡排序平均复杂度为 O(n^2)。', NULL, 3, 10, 'b7a17590276dea4f421e089db73c59e0', 2),
  (24, 5, 'FILL', '栈的存取特点是 ____。', NULL, '先进后出', '栈遵循后进先出（先进后出）原则。', NULL, 1, 5, '68080d6fc21180723ca493bbef0bbf35', 2);

-- 试卷
INSERT INTO exam_paper (id, title, description, duration_minutes, total_score, question_count, pass_score, status, start_time, end_time, create_by) VALUES
  (1, 'Java 程序设计期末模拟考试', '覆盖 Java 语法、面向对象、集合与 JVM 基础，含单选题、多选题、判断题、填空题与简答题。', 90, 100, 12, 60, 'PUBLISHED', NULL, NULL, 2),
  (2, '数据库与网络基础随堂测验', '覆盖 InnoDB 事务、索引优化与 TCP/IP 基础，用于随堂检验。', 30, 100, 10, 60, 'PUBLISHED', NULL, NULL, 2);

-- 试卷题目
INSERT INTO exam_paper_question (paper_id, question_id, score, sort_no) VALUES
  (1, 1, 5, 1),
  (1, 2, 5, 2),
  (1, 3, 10, 3),
  (1, 4, 5, 4),
  (1, 5, 5, 5),
  (1, 6, 20, 6),
  (1, 7, 5, 7),
  (1, 8, 10, 8),
  (1, 19, 5, 9),
  (1, 20, 15, 10),
  (1, 21, 5, 11),
  (1, 14, 10, 12),
  (2, 9, 15, 1),
  (2, 10, 10, 2),
  (2, 11, 5, 3),
  (2, 12, 5, 4),
  (2, 13, 30, 5),
  (2, 14, 10, 6),
  (2, 15, 5, 7),
  (2, 16, 5, 8),
  (2, 17, 10, 9),
  (2, 18, 5, 10);
