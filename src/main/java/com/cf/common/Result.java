package com.cf.common;

/**
 * 统一响应结果（所有接口都返回这个格式的 JSON）。
 *
 * <p>JSON 长这样：</p>
 * <pre>
 * { "code": 0, "message": "成功", "data": { ... } }
 * </pre>
 *
 * <p>约定：</p>
 * <ul>
 *   <li>code = 0   请求成功，前端从 data 里取数据</li>
 *   <li>code = 1   业务失败（比如“占卜球数量不足!”），message 是给用户看的提示</li>
 *   <li>code = 401 未登录（或账号被封禁），前端跳转到登录页</li>
 *   <li>code = 500 服务器内部异常</li>
 * </ul>
 *
 * <p>泛型 &lt;T&gt; 表示 data 里可以装任意类型的数据（Map、List、字符串等）。</p>
 *
 * @param <T> data 字段的类型
 */
public class Result<T> {

    /** 业务状态码，见类注释 */
    private int code;

    /** 提示信息，失败时前端可以直接展示给用户 */
    private String message;

    /** 真正的数据 */
    private T data;

    public Result() {
    }

    public Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    /** 成功并且不返回数据 */
    public static <T> Result<T> ok() {
        return new Result<T>(0, "成功", null);
    }

    /** 成功并携带数据 */
    public static <T> Result<T> ok(T data) {
        return new Result<T>(0, "成功", data);
    }

    /** 成功，同时自定义提示语（比如“点赞成功!获得30qb”） */
    public static <T> Result<T> ok(String message, T data) {
        return new Result<T>(0, message, data);
    }

    /** 成功，只返回一句提示语、不带数据（比如“修改密码成功”） */
    public static <T> Result<T> msg(String message) {
        return new Result<T>(0, message, null);
    }

    /** 业务失败：code = 1 */
    public static <T> Result<T> fail(String message) {
        return new Result<T>(1, message, null);
    }

    /** 自定义状态码（比如 401 未登录、500 服务器异常） */
    public static <T> Result<T> of(int code, String message) {
        return new Result<T>(code, message, null);
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }
}
