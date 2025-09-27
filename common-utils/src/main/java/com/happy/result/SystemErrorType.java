package com.happy.result;


public enum SystemErrorType implements ErrorType {
    // 通用错误
    SYSTEM_ERROR(500, "系统繁忙，请稍后再试"),
    PARAMS_ERROR(400, "参数错误"),
    AUTH_ERROR(401, "认证失败"),
    FORBIDDEN(403, "无权限访问"),
    NOT_FOUND(404, "资源不存在"),
    METHOD_NOT_ALLOWED(405, "请求方法不支持"),
    UNAUTHORIZED(401, "未授权访问"),
    INVALID_TOKEN(401, "无效或过期token"),
    MISSING_TOKEN(401, "缺少授权信息"),
    ROUTE_NOT_FOUND(500, "找不到路由"),
    USERNAME_NOT_FOUND(401, "用户名不存在"),
    PASSWORD_ERROR(401, "密码错误"),
    USER_NOT_ROLE(403, "用户没有分配任何角色"),
    RATE_LIMIT_EXCEEDED(429, "请求过于频繁，请稍后再试");
    private final Integer code;
    private final String message;

    SystemErrorType(Integer code, String message) {
        this.code = code;
        this.message = message;
    }

    @Override
    public Integer getCode() {
        return code;
    }

    @Override
    public String getMessage() {
        return message;
    }
}

