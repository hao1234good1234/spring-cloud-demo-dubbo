package com.happy.dto;

import lombok.Data;
// 这个类用来接收登录请求的 JSON 数据 用来接收前端传来的用户名密码

@Data
public class LoginRequest {
    private String username;
    private String password;
    private String userid;
}