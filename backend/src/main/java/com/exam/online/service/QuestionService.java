package com.exam.online.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.exam.online.common.BizException;
import com.exam.online.common.PageResult;
import com.exam.online.dto.ImportResult;
import com.exam.online.dto.QuestionSaveRequest;
import com.exam.online.entity.ImportTask;
import com.exam.online.entity.Question;
import com.exam.online.entity.QuestionCategory;
import com.exam.online.mapper.CategoryMapper;
import com.exam.online.mapper.ImportTaskMapper;
import com.exam.online.mapper.PaperQuestionMapper;
import com.exam.online.mapper.QuestionMapper;
import com.exam.online.storage.FileStorageService;
import com.exam.online.vo.QuestionListItem;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.DigestUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 题目业务：题库 CRUD、题干去重、Excel/CSV 批量导入。
 * 导入性能的关键在于“一次校验 + 批量插入”，而不是逐行往返数据库。
 */
@Service
public class QuestionService {

    private static final Logger log = LoggerFactory.getLogger(QuestionService.class);
    private static final Set<String> TYPES = Set.of("SINGLE", "MULTIPLE", "JUDGE", "FILL", "SHORT");
    private static final int BATCH_SIZE = 500;
    private static final int MAX_ERROR_MESSAGES = 20;

    private final QuestionMapper questionMapper;
    private final CategoryMapper categoryMapper;
    private final PaperQuestionMapper paperQuestionMapper;
    private final ImportTaskMapper importTaskMapper;
    private final FileStorageService storageService;
    private final ObjectMapper objectMapper;

    public QuestionService(QuestionMapper questionMapper, CategoryMapper categoryMapper,
                           PaperQuestionMapper paperQuestionMapper, ImportTaskMapper importTaskMapper,
                           FileStorageService storageService, ObjectMapper objectMapper) {
        this.questionMapper = questionMapper;
        this.categoryMapper = categoryMapper;
        this.paperQuestionMapper = paperQuestionMapper;
        this.importTaskMapper = importTaskMapper;
        this.storageService = storageService;
        this.objectMapper = objectMapper;
    }

    public PageResult<QuestionListItem> page(long page, long size, Long categoryId, String type,
                                             Integer difficulty, String keyword) {
        long safePage = Math.max(page, 1);
        long safeSize = Math.min(Math.max(size, 1), 100);
        IPage<QuestionListItem> result = questionMapper.selectPageList(
                new Page<>(safePage, safeSize), categoryId,
                blankToNull(type), difficulty, blankToNull(keyword));
        return PageResult.of(result.getRecords(), result.getTotal(), safePage, safeSize);
    }

    public Question detail(Long id) {
        Question question = questionMapper.selectById(id);
        if (question == null) {
            throw BizException.notFound("题目不存在");
        }
        question.setImageUrl(storageService.presignedUrl(question.getImageUrl()));
        return question;
    }

    @Transactional
    public Question create(QuestionSaveRequest request, Long operatorId) {
        Long categoryId = requireCategory(request.categoryId());
        String stem = normalizeStem(request.stem());
        String hash = hash(stem);
        ensureStemUnique(hash, null);
        Question question = buildEntity(request, categoryId, stem, hash, operatorId);
        questionMapper.insert(question);
        return question;
    }

    @Transactional
    public Question update(Long id, QuestionSaveRequest request) {
        Question existing = questionMapper.selectById(id);
        if (existing == null) {
            throw BizException.notFound("题目不存在");
        }
        Long categoryId = requireCategory(request.categoryId());
        String stem = normalizeStem(request.stem());
        String hash = hash(stem);
        ensureStemUnique(hash, id);
        Question question = buildEntity(request, categoryId, stem, hash, existing.getCreateBy());
        question.setId(id);
        questionMapper.updateById(question);
        return questionMapper.selectById(id);
    }

    @Transactional
    public void delete(Long id) {
        if (questionMapper.selectById(id) == null) {
            throw BizException.notFound("题目不存在");
        }
        long used = paperQuestionMapper.selectCount(Wrappers.<com.exam.online.entity.PaperQuestion>lambdaQuery()
                .eq(com.exam.online.entity.PaperQuestion::getQuestionId, id));
        if (used > 0) {
            throw BizException.conflict("该题目已被 " + used + " 份试卷引用，无法删除");
        }
        // 题目表未启用逻辑删除：唯一索引需要保持简单，删除前已校验试卷引用
        questionMapper.deleteById(id);
    }

    /**
     * 批量导入。支持 .xlsx 与 .csv，列顺序固定为：
     * 题型, 题干, 选项A, 选项B, 选项C, 选项D, 答案, 解析, 难度, 分值, 分类, 关键词
     */
    @Transactional
    public ImportResult importQuestions(MultipartFile file, Long defaultCategoryId, Long operatorId) {
        long start = System.currentTimeMillis();
        if (file == null || file.isEmpty()) {
            throw BizException.badRequest("请选择要导入的文件");
        }
        String filename = file.getOriginalFilename() == null ? "import" : file.getOriginalFilename();
        String lower = filename.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".xlsx") && !lower.endsWith(".csv")) {
            throw BizException.badRequest("仅支持 .xlsx 或 .csv 文件");
        }
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException e) {
            throw BizException.badRequest("读取文件失败");
        }
        List<List<String>> rows = lower.endsWith(".csv") ? readCsv(content) : readXlsx(content);
        if (rows.size() <= 1) {
            throw BizException.badRequest("文件中没有可导入的数据行");
        }

        Map<String, Long> categoryIds = loadCategoryIds();
        if (defaultCategoryId != null && !categoryIds.containsValue(defaultCategoryId)) {
            throw BizException.badRequest("指定的默认分类不存在");
        }

        List<Question> candidates = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        int duplicate = 0;
        Set<String> seenHash = new HashSet<>();
        LocalDateTime now = LocalDateTime.now();

        for (int i = 1; i < rows.size(); i++) {
            List<String> cells = rows.get(i);
            int lineNo = i + 1;
            if (isBlankRow(cells)) {
                continue;
            }
            try {
                Question question = parseRow(cells, categoryIds, defaultCategoryId, operatorId, now);
                if (!seenHash.add(question.getStemHash())) {
                    duplicate++;
                    continue;
                }
                candidates.add(question);
            } catch (IllegalArgumentException e) {
                if (errors.size() < MAX_ERROR_MESSAGES) {
                    errors.add("第 " + lineNo + " 行：" + e.getMessage());
                }
            }
        }

        // 与库中已有题干比对：每 500 条一条 IN 查询，避免 N 次查询
        Set<String> existing = new HashSet<>();
        for (int from = 0; from < candidates.size(); from += BATCH_SIZE) {
            List<Question> chunk = candidates.subList(from, Math.min(from + BATCH_SIZE, candidates.size()));
            existing.addAll(questionMapper.selectExistingHashes(
                    chunk.stream().map(Question::getStemHash).toList()));
        }
        List<Question> toInsert = new ArrayList<>();
        for (Question question : candidates) {
            if (existing.contains(question.getStemHash())) {
                duplicate++;
            } else {
                toInsert.add(question);
            }
        }
        for (int from = 0; from < toInsert.size(); from += BATCH_SIZE) {
            questionMapper.batchInsert(toInsert.subList(from, Math.min(from + BATCH_SIZE, toInsert.size())));
        }

        int failCount = rows.size() - 1 - toInsert.size() - duplicate;
        long cost = System.currentTimeMillis() - start;

        ImportTask task = new ImportTask();
        task.setFileName(filename);
        task.setTotalCount(rows.size() - 1);
        task.setSuccessCount(toInsert.size());
        task.setFailCount(Math.max(failCount, 0) + duplicate);
        task.setStatus(errors.isEmpty() && duplicate == 0 ? "SUCCESS" : "PARTIAL");
        task.setMessage(errors.isEmpty() ? null : String.join("；", errors));
        task.setCostMillis(cost);
        task.setCreateBy(operatorId);
        task.setCreateTime(now);
        try {
            // 原始文件归档到 MinIO，失败不影响导入结果
            task.setObjectName(storageService.upload(content, filename, file.getContentType(), "imports").objectName());
        } catch (RuntimeException e) {
            log.warn("导入文件归档失败（不影响导入结果）: {}", e.getMessage());
        }
        importTaskMapper.insert(task);

        log.info("题目导入完成: 文件={}, 总行={}, 成功={}, 重复={}, 失败={}, 耗时={}ms",
                filename, task.getTotalCount(), toInsert.size(), duplicate, failCount, cost);
        return new ImportResult(task.getId(), task.getTotalCount(), toInsert.size(),
                Math.max(failCount, 0), duplicate, cost, errors);
    }

    private Question parseRow(List<String> cells, Map<String, Long> categoryIds,
                              Long defaultCategoryId, Long operatorId, LocalDateTime now) {
        String type = cell(cells, 0).toUpperCase(Locale.ROOT);
        if (!TYPES.contains(type)) {
            throw new IllegalArgumentException("题型不合法（应为 SINGLE/MULTIPLE/JUDGE/FILL/SHORT）");
        }
        String stem = normalizeStem(cell(cells, 1));
        if (stem.isBlank()) {
            throw new IllegalArgumentException("题干为空");
        }
        if (stem.length() > 1000) {
            throw new IllegalArgumentException("题干超过 1000 字");
        }
        List<QuestionSaveRequest.Option> options = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            String text = cell(cells, 2 + i);
            if (!text.isBlank()) {
                options.add(new QuestionSaveRequest.Option(String.valueOf((char) ('A' + i)), text));
            }
        }
        if (("SINGLE".equals(type) || "MULTIPLE".equals(type)) && options.size() < 2) {
            throw new IllegalArgumentException("选择题至少需要两个选项");
        }
        String answer = cell(cells, 6);
        if (answer.isBlank()) {
            throw new IllegalArgumentException("答案为空");
        }
        String categoryName = cell(cells, 10);
        Long categoryId = categoryName.isBlank() ? defaultCategoryId : categoryIds.get(categoryName);
        if (categoryId == null) {
            throw new IllegalArgumentException("分类不存在：" + categoryName);
        }
        int difficulty = parseInt(cell(cells, 8), 3, 1, 5, "难度");
        int score = parseInt(cell(cells, 9), 5, 1, 100, "分值");

        Question question = new Question();
        question.setCategoryId(categoryId);
        question.setType(type);
        question.setStem(stem);
        question.setOptions(options.isEmpty() ? null : writeJson(options));
        question.setAnswer(normalizeAnswer(type, answer));
        question.setAnalysis(cell(cells, 7));
        question.setKeywords(cell(cells, 11));
        question.setDifficulty(difficulty);
        question.setScore(score);
        question.setStemHash(hash(stem));
        question.setCreateBy(operatorId);
        question.setCreateTime(now);
        question.setUpdateTime(now);
        return question;
    }

    private Question buildEntity(QuestionSaveRequest request, Long categoryId, String stem,
                                 String hash, Long operatorId) {
        String type = request.type().toUpperCase(Locale.ROOT);
        if (!TYPES.contains(type)) {
            throw BizException.badRequest("题型不合法");
        }
        List<QuestionSaveRequest.Option> options = request.options() == null ? List.of() : request.options();
        if (("SINGLE".equals(type) || "MULTIPLE".equals(type)) && options.size() < 2) {
            throw BizException.badRequest("选择题至少需要两个选项");
        }
        Question question = new Question();
        question.setCategoryId(categoryId);
        question.setType(type);
        question.setStem(stem);
        question.setOptions(options.isEmpty() ? null : writeJson(options));
        question.setAnswer(normalizeAnswer(type, request.answer()));
        question.setAnalysis(request.analysis());
        question.setKeywords(request.keywords());
        question.setDifficulty(request.difficulty() == null ? 3 : request.difficulty());
        question.setScore(request.score());
        question.setStemHash(hash);
        question.setImageUrl(request.imageUrl());
        question.setCreateBy(operatorId);
        question.setCreateTime(LocalDateTime.now());
        question.setUpdateTime(LocalDateTime.now());
        return question;
    }

    private Long requireCategory(Long categoryId) {
        QuestionCategory category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw BizException.badRequest("分类不存在");
        }
        return categoryId;
    }

    private void ensureStemUnique(String hash, Long excludeId) {
        Question existing = questionMapper.selectOne(Wrappers.<Question>lambdaQuery()
                .eq(Question::getStemHash, hash));
        if (existing != null && (excludeId == null || !existing.getId().equals(excludeId))) {
            throw BizException.conflict("题库中已存在相同题干（题目ID " + existing.getId() + "）");
        }
    }

    /** 题干规范化：全角空格转半角、压缩空白并转小写，保证“同一题干不同空格”也能拦截。 */
    public static String normalizeStem(String stem) {
        if (stem == null) {
            return "";
        }
        return stem.replace('\u3000', ' ')
                .replaceAll("\\s+", " ")
                .trim()
                .toLowerCase(Locale.ROOT);
    }

    public static String hash(String normalizedStem) {
        return DigestUtils.md5DigestAsHex(normalizedStem.getBytes(StandardCharsets.UTF_8));
    }

    /** 答案规范化：多选按字母排序、判断统一为 T/F、去空白。 */
    public static String normalizeAnswer(String type, String answer) {
        if (answer == null) {
            return "";
        }
        String trimmed = answer.replaceAll("\\s+", "").replace("，", ",");
        if ("MULTIPLE".equals(type)) {
            return trimmed.toUpperCase(Locale.ROOT).chars().sorted()
                    .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                    .toString();
        }
        if ("JUDGE".equals(type)) {
            String lower = trimmed.toLowerCase(Locale.ROOT);
            if (lower.equals("对") || lower.equals("正确") || lower.equals("true") || lower.equals("t")
                    || lower.equals("1") || lower.equals("a")) {
                return "T";
            }
            return "F";
        }
        if ("SINGLE".equals(type)) {
            return trimmed.toUpperCase(Locale.ROOT);
        }
        return trimmed;
    }

    private Map<String, Long> loadCategoryIds() {
        Map<String, Long> map = new HashMap<>();
        for (QuestionCategory category : categoryMapper.selectList(null)) {
            map.put(category.getName(), category.getId());
        }
        return map;
    }

    private List<List<String>> readCsv(byte[] content) {
        List<List<String>> rows = new ArrayList<>();
        String text = new String(content, StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        for (String line : text.split("\\r?\\n")) {
            if (line.isBlank()) {
                continue;
            }
            rows.add(parseCsvLine(line));
        }
        return rows;
    }

    private List<String> parseCsvLine(String line) {
        List<String> values = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if ((c == ',' || c == '\t') && !quoted) {
                values.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        values.add(current.toString().trim());
        return values;
    }

    private List<List<String>> readXlsx(byte[] content) {
        List<List<String>> rows = new ArrayList<>();
        DataFormatter formatter = new DataFormatter();
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(content))) {
            Sheet sheet = workbook.getSheetAt(0);
            for (Row row : sheet) {
                List<String> cells = new ArrayList<>();
                for (int c = 0; c < 12; c++) {
                    Cell cell = row.getCell(c);
                    cells.add(cell == null ? "" : formatter.formatCellValue(cell).trim());
                }
                rows.add(cells);
            }
        } catch (IOException e) {
            throw BizException.badRequest("Excel 解析失败：" + e.getMessage());
        }
        return rows;
    }

    private boolean isBlankRow(List<String> cells) {
        return cells.stream().allMatch(String::isBlank);
    }

    private static String cell(List<String> cells, int index) {
        return index < cells.size() ? cells.get(index).trim() : "";
    }

    private static int parseInt(String value, int defaultValue, int min, int max, String field) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            int parsed = Integer.parseInt(value.replace(".0", ""));
            if (parsed < min || parsed > max) {
                throw new IllegalArgumentException(field + "应在 " + min + "-" + max + " 之间");
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(field + "格式错误：" + value);
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw BizException.badRequest("选项格式错误");
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** 导入模板（CSV）内容，供前端下载。 */
    public String importTemplate() {
        return "题型,题干,选项A,选项B,选项C,选项D,答案,解析,难度,分值,分类,关键词\n"
                + "SINGLE,Java 中用于定义常量的关键字是？,class,final,static,void,B,"
                + "final 修饰的变量不可再次赋值,2,5,Java基础,\n"
                + "JUDGE,HTTP 是无状态协议。, , , , ,T,HTTP 本身不保存会话状态,1,5,计算机网络,\n";
    }
}