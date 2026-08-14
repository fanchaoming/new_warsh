package com.laundry.security;

import io.jsonwebtoken.Claims;
//该类用于将Claims对象转换成LoginUser对象
public class LoginUser {
    private Long userId;
    private String username;
    private String role;

    public LoginUser(Long userId, String username, String role) {
        this.userId = userId;
        this.username = username;
        this.role = role;
    }
//把Claims对象转换成LoginUser对象
    public static LoginUser fromClaims(Claims claims) {
        Long userId = ((Number) claims.get("userId")).longValue();
        String username = (String) claims.get("username");
        String role = (String) claims.get("role");
        return new LoginUser(userId, username, role);
    }

    public Long getUserId() { return userId; }
    public String getUsername() { return username; }
    public String getRole() { return role; }
}
