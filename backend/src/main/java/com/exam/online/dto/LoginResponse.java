package com.exam.online.dto;

public record LoginResponse(String token, String tokenType, long expiresIn, UserInfo user) {

    public record UserInfo(Long id, String username, String realName, String role) {
    }
}