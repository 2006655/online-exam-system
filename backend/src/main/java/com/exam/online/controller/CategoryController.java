package com.exam.online.controller;

import com.exam.online.common.Result;
import com.exam.online.entity.QuestionCategory;
import com.exam.online.service.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "02-题目分类")
@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    public record CategoryRequest(String name, Long parentId, Integer sortNo) {
    }

    @Operation(summary = "分类列表")
    @GetMapping
    public Result<List<QuestionCategory>> list() {
        return Result.ok(categoryService.list());
    }

    @Operation(summary = "新增分类（教师/管理员）")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @PostMapping
    public Result<QuestionCategory> create(@RequestBody CategoryRequest request) {
        return Result.ok(categoryService.create(request.name(), request.parentId(), request.sortNo()));
    }

    @Operation(summary = "修改分类（教师/管理员）")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody CategoryRequest request) {
        categoryService.update(id, request.name(), request.parentId(), request.sortNo());
        return Result.ok();
    }

    @Operation(summary = "删除分类（教师/管理员）")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return Result.ok();
    }
}