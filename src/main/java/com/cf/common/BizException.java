package com.cf.common;

/**
 * 业务异常：在 Service 层发现“业务规则不满足”时直接 throw 它。
 *
 * <p>例如：占卜球数量不足、CDKEY已被兑换、用户名已存在……</p>
 *
 * <p>它会被 {@link GlobalExceptionHandler} 捕获，并自动转换成
 * {@code {"code":1, "message":"异常里的文字"}} 返回给前端，
 * 这样业务代码就不用到处写 if/else 拼返回值了。</p>
 *
 * <p>继承 RuntimeException 表示它是“非受检异常”，调用方可以不写 try/catch。</p>
 */
public class BizException extends RuntimeException {

    public BizException(String message) {
        super(message);
    }
}
