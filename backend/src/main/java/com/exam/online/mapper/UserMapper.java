package com.exam.online.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.exam.online.entity.User;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserMapper extends BaseMapper<User> {
}