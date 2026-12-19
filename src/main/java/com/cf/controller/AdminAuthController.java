package com.cf.controller;

import com.cf.common.ParamUtil;
import com.cf.common.Result;
import com.cf.service.AuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpSession;
import java.util.Map;

/**
 * 后台管理员登录相关接口。
 *
 * <p>其中 /api/admin/login 在 WebConfig 里被排除在登录拦截器之外（否则没登录就没法登录了），
 * 另外两个接口需要已登录管理员身份，由 AuthInterceptor 统一校验。</p>
 */
@RestController
@RequestMapping("/api/admin")
public class AdminAuthController {

    @Autowired
    private AuthService authService;

    /** 管理员登录：POST /api/admin/login  { managername, password, yzm } */
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody Map<String, Object> body, HttpSession session) {
        Map<String, Object> admin = authService.adminLogin(
                ParamUtil.str(body, "managername"),
                ParamUtil.str(body, "password"),
                ParamUtil.str(body, "yzm"),
                session);
        return Result.ok("登录成功!正在跳转至后台首页......", admin);
    }

    /** 管理员注销：POST /api/admin/logout */
    @PostMapping("/logout")
    public Result<Object> logout(HttpSession session) {
        authService.adminLogout(session);
        return Result.msg("注销成功!");
    }

    /** 当前登录的管理员信息（后台页面刷新后恢复登录状态用）：GET /api/admin/me */
    @GetMapping("/me")
    public Result<Map<String, Object>> me(HttpSession session) {
        return Result.ok(authService.adminMe(session));
    }
}
