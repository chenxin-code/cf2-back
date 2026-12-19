package com.cf.controller;

import com.cf.common.ParamUtil;
import com.cf.common.Result;
import com.cf.service.AuthService;
import com.cf.service.CaptchaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Map;

/**
 * 账号接口：验证码、注册、登录、注销、改密、头像。
 *
 * <p>@RestController = @Controller + @ResponseBody，
 * 方法返回的对象会自动被转成 JSON 写回给前端。</p>
 *
 * <p>POST 接口统一用 @RequestBody Map&lt;String, Object&gt; 接收 JSON 参数，
 * 例如前端发送 {"username":"abc","password":"123456"}，这里就能用
 * ParamUtil.str(body, "username") 取出来。</p>
 */
@RestController
@RequestMapping("/api")
public class AuthController {

    @Autowired
    private AuthService authService;

    @Autowired
    private CaptchaService captchaService;

    /**
     * 获取图形验证码图片（公开接口，不需要登录）。
     * 前端这样用：&lt;img src="/api/captcha?t=时间戳" /&gt;
     */
    @GetMapping("/captcha")
    public void captcha(HttpSession session, HttpServletResponse response) throws IOException {
        captchaService.writeCaptcha(session, response);
    }

    /** 用户登录：POST /api/auth/login  { username, password, yzm } */
    @PostMapping("/auth/login")
    public Result<Map<String, Object>> login(@RequestBody Map<String, Object> body, HttpSession session) {
        Map<String, Object> user = authService.login(
                ParamUtil.str(body, "username"),
                ParamUtil.str(body, "password"),
                ParamUtil.str(body, "yzm"),
                session);
        return Result.ok("登录成功!正在跳转至首页......", user);
    }

    /** 用户注销：POST /api/auth/logout */
    @PostMapping("/auth/logout")
    public Result<Object> logout(HttpSession session) {
        authService.logout(session);
        return Result.msg("注销用户成功!");
    }

    /** 当前登录用户的信息（前端刷新页面后用它恢复登录状态）：GET /api/auth/me */
    @GetMapping("/auth/me")
    public Result<Map<String, Object>> me(HttpSession session) {
        return Result.ok(authService.me(session));
    }

    /** 用户注册：POST /api/auth/register  { username, password1, password2, yzm } */
    @PostMapping("/auth/register")
    public Result<Object> register(@RequestBody Map<String, Object> body, HttpSession session) {
        String message = authService.register(
                ParamUtil.str(body, "username"),
                ParamUtil.str(body, "password1"),
                ParamUtil.str(body, "password2"),
                ParamUtil.str(body, "yzm"),
                session);
        return Result.msg(message);
    }

    /** 注册页检查用户名是否可用：GET /api/auth/checkusername?username=xxx */
    @GetMapping("/auth/checkusername")
    public Result<Map<String, Object>> checkUsername(@RequestParam(value = "username", required = false) String username) {
        return Result.ok(authService.checkUsername(username));
    }

    /** 修改密码：POST /api/auth/updatePassword  { password0, password1, password2, yzm } */
    @PostMapping("/auth/updatePassword")
    public Result<Object> updatePassword(@RequestBody Map<String, Object> body, HttpSession session) {
        String message = authService.updatePassword(
                ParamUtil.str(body, "password0"),
                ParamUtil.str(body, "password1"),
                ParamUtil.str(body, "password2"),
                ParamUtil.str(body, "yzm"),
                session);
        return Result.msg(message);
    }

    /**
     * 上传头像：POST /api/auth/avatar
     * 请求格式是 multipart/form-data，文件字段名是 file。
     */
    @PostMapping("/auth/avatar")
    public Result<Map<String, Object>> uploadAvatar(@RequestParam("file") MultipartFile file, HttpSession session) {
        return Result.ok("上传头像成功！", authService.uploadAvatar(file, session));
    }
}
