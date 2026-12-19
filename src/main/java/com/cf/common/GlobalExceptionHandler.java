package com.cf.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器：统一“兜底”所有 Controller 里抛出的异常。
 *
 * <p>@RestControllerAdvice 会监听所有 @RestController 抛出的异常，
 * 根据异常类型进入下面不同的 @ExceptionHandler 方法。</p>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 业务异常（我们自己主动抛出的）：把异常信息原样返回给前端，code = 1。
     */
    @ExceptionHandler(BizException.class)
    public Result<Object> handleBiz(BizException e) {
        return Result.fail(e.getMessage());
    }

    /**
     * 其它所有没预料到的异常：记录到日志，给前端返回友好的提示，code = 500。
     * 这样不会把 Java 的报错堆栈直接暴露给用户。
     */
    @ExceptionHandler(Exception.class)
    public Result<Object> handleOther(Exception e) {
        // 在控制台打印完整堆栈，方便开发者排查问题
        log.error("服务器发生未处理的异常", e);
        return Result.of(500, "服务器开小差了，请稍后再试");
    }
}
