package com.exam.online.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.exam.online.common.BizException;
import com.exam.online.entity.QuestionCategory;
import com.exam.online.mapper.CategoryMapper;
import com.exam.online.mapper.QuestionMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 题目分类业务：维护树形结构的分类，删除前校验子分类与题目引用。
 */
@Service
public class CategoryService {

    private final CategoryMapper categoryMapper;
    private final QuestionMapper questionMapper;

    public CategoryService(CategoryMapper categoryMapper, QuestionMapper questionMapper) {
        this.categoryMapper = categoryMapper;
        this.questionMapper = questionMapper;
    }

    public List<QuestionCategory> list() {
        return categoryMapper.selectList(Wrappers.<QuestionCategory>lambdaQuery()
                .orderByAsc(QuestionCategory::getParentId)
                .orderByAsc(QuestionCategory::getSortNo)
                .orderByAsc(QuestionCategory::getId));
    }

    @Transactional
    public QuestionCategory create(String name, Long parentId, Integer sortNo) {
        String trimmed = requireName(name);
        Long effectiveParent = parentId == null ? 0L : parentId;
        if (effectiveParent != 0L && categoryMapper.selectById(effectiveParent) == null) {
            throw BizException.badRequest("父分类不存在");
        }
        ensureNameUnique(trimmed, effectiveParent, null);
        QuestionCategory category = new QuestionCategory();
        category.setName(trimmed);
        category.setParentId(effectiveParent);
        category.setSortNo(sortNo == null ? 0 : sortNo);
        category.setCreateTime(LocalDateTime.now());
        category.setUpdateTime(LocalDateTime.now());
        categoryMapper.insert(category);
        return category;
    }

    @Transactional
    public void update(Long id, String name, Long parentId, Integer sortNo) {
        QuestionCategory existing = categoryMapper.selectById(id);
        if (existing == null) {
            throw BizException.notFound("分类不存在");
        }
        String trimmed = requireName(name);
        Long effectiveParent = parentId == null ? existing.getParentId() : parentId;
        if (id.equals(effectiveParent)) {
            throw BizException.badRequest("父分类不能是自身");
        }
        ensureNameUnique(trimmed, effectiveParent, id);
        existing.setName(trimmed);
        existing.setParentId(effectiveParent);
        existing.setSortNo(sortNo == null ? existing.getSortNo() : sortNo);
        existing.setUpdateTime(LocalDateTime.now());
        categoryMapper.updateById(existing);
    }

    @Transactional
    public void delete(Long id) {
        if (categoryMapper.selectById(id) == null) {
            throw BizException.notFound("分类不存在");
        }
        Long children = categoryMapper.selectCount(Wrappers.<QuestionCategory>lambdaQuery()
                .eq(QuestionCategory::getParentId, id));
        if (children > 0) {
            throw BizException.conflict("存在子分类，无法删除");
        }
        long questions = questionMapper.countByCategory(id);
        if (questions > 0) {
            throw BizException.conflict("该分类下仍有 " + questions + " 道题目，无法删除");
        }
        categoryMapper.deleteById(id);
    }

    private String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw BizException.badRequest("分类名称不能为空");
        }
        String trimmed = name.trim();
        if (trimmed.length() > 50) {
            throw BizException.badRequest("分类名称不能超过 50 个字符");
        }
        return trimmed;
    }

    private void ensureNameUnique(String name, Long parentId, Long excludeId) {
        Long count = categoryMapper.selectCount(Wrappers.<QuestionCategory>lambdaQuery()
                .eq(QuestionCategory::getName, name)
                .eq(QuestionCategory::getParentId, parentId)
                .ne(excludeId != null, QuestionCategory::getId, excludeId));
        if (count > 0) {
            throw BizException.conflict("同级下已存在同名分类");
        }
    }
}