package com.happy.exception;


import com.happy.result.GlobalResult;
import com.happy.result.SystemErrorType;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import javax.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 创建全局异常处理器模板：实现统一异常处理
 * 对网关层的限流无效。
 * RequestRateLimiter 是 Gateway 层的过滤器，它在请求到达你应用的 Spring MVC 层之前就已经拦截并返回了响应。
 * 换句话说：这个异常根本没有进入你的 common-web 模块的 @ControllerAdvice！
 */
@RestControllerAdvice
public class GlobalExceptionHandler {
    /**
     * 处理所有未捕获的 Exception
     */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public GlobalResult<?> handleException(Exception e, HttpServletRequest request) {
        // 可以记录日志：log.error("请求 {} 发生异常", request.getRequestURI(), e);
        return GlobalResult.error(SystemErrorType.SYSTEM_ERROR);
    }

    /**
     * 处理自定义业务异常
     */
    @ExceptionHandler(BusinessException.class)
    public GlobalResult<?> handleBusinessException(BusinessException e) {
        return GlobalResult.error(e.getCode(), e.getMessage());
    }

    /**
     * 处理参数校验异常（@Validated）
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public GlobalResult<?> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        List<FieldError> fieldErrors = e.getBindingResult().getFieldErrors();
        StringBuilder sb = new StringBuilder();
        for (FieldError fieldError : fieldErrors) {
            sb.append(fieldError.getDefaultMessage()).append("; ");
        }
        return GlobalResult.error(SystemErrorType.PARAMS_ERROR.getCode(), sb.toString());
    }

    /**
     * 处理 BindException（如 @Valid on @RequestParam）
     */
    @ExceptionHandler(BindException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public GlobalResult<?> handleBindException(BindException e) {
        List<FieldError> fieldErrors = e.getBindingResult().getFieldErrors();
        StringBuilder sb = new StringBuilder();
        for (FieldError fieldError : fieldErrors) {
            sb.append(fieldError.getDefaultMessage()).append("; ");
        }
        return GlobalResult.error(SystemErrorType.PARAMS_ERROR.getCode(), sb.toString());
    }

    /**
     * 处理空指针等特定异常（可选，可合并到 Exception）
     */
    @ExceptionHandler(NullPointerException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public GlobalResult<?> handleNPE(NullPointerException e) {
        return GlobalResult.error(SystemErrorType.SYSTEM_ERROR.getCode(), "空指针异常");
    }


    // 可继续添加其他异常处理...
}
