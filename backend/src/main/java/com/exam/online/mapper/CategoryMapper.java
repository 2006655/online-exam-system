package com.exam.online.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.exam.online.entity.QuestionCategory;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CategoryMapper extends BaseMapper<QuestionCategory> {
}