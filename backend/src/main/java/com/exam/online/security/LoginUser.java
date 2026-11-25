package com.exam.online.security;

/**
 * 登录态主体，SecurityContext 中保存的对象，controller 通过 SecurityUtils 获取。
 */
public record LoginUser(Long id, String username, String realName, String role) {
}