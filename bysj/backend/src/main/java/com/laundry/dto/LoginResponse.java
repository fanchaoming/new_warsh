package com.laundry.dto;

public class LoginResponse {
    private String token;
    private Long userId;
    private String username;
    private String role;
//想一下，为什么回复类需要这些get和set方法，回复类定义一个构造函数不就行了
    public LoginResponse(String token, Long userId, String username, String role) {
        this.token = token;
        this.userId = userId;
        this.username = username;
        this.role = role;
    }
//在fastapi里就一个数据库类一个pydantic类一个response类，
    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
}
