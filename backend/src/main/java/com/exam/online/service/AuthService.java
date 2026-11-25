package com.exam.online.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.exam.online.common.BizException;
import com.exam.online.dto.LoginRequest;
import com.exam.online.dto.LoginResponse;
import com.exam.online.entity.User;
import com.exam.online.mapper.UserMapper;
import com.exam.online.security.JwtService;
import com.exam.online.security.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 认证业务：登录、注销、当前用户信息。
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserMapper userMapper, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public LoginResponse login(LoginRequest request) {
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery()
                .eq(User::getUsername, request.username().trim()));
        // 统一提示，避免通过错误信息枚举用户名
        if (user == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            throw BizException.unauthorized("用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw BizException.forbidden("账号已停用，请联系管理员");
        }
        JwtService.IssuedToken issued = jwtService.issue(user);
        log.info("用户登录成功: {} ({})", user.getUsername(), user.getRole());
        return new LoginResponse(issued.token(), "Bearer", issued.expiresIn(),
                new LoginResponse.UserInfo(user.getId(), user.getUsername(),
                        user.getRealName(), user.getRole()));
    }

    public void logout(String token) {
        if (token != null) {
            jwtService.revoke(token);
        }
    }

    public LoginResponse.UserInfo currentUser() {
        var user = SecurityUtils.currentUser();
        return new LoginResponse.UserInfo(user.id(), user.username(), user.realName(), user.role());
    }
}