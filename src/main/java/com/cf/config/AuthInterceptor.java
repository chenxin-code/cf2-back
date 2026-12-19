package com.cf.config;

import com.cf.common.LoginUser;
import com.cf.common.Result;
import com.cf.common.SessionConst;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.PrintWriter;

/**
 * 登录拦截器：在进入 Controller 之前统一检查“有没有登录”。
 *
 * <p>逻辑分两类：</p>
 * <ul>
 *   <li>/api/admin/** 开头的后台接口：必须管理员已登录（session 里有 yes）</li>
 *   <li>其它 /api/** 接口：必须普通用户已登录（session 里有 ok）</li>
 * </ul>
 *
 * <p>没登录时不会真正执行接口，而是直接返回
 * {@code {"code":401,"message":"你还没有登录!","data":null}}，
 * 前端看到 code=401 就会跳回登录页。</p>
 *
 * <p>哪些接口不需要登录？在 {@link WebConfig} 里用 excludePathPatterns 排除了：
 * 验证码、登录、注册、检查用户名、管理员登录、上传文件访问。</p>
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        // 浏览器的跨域预检请求（OPTIONS）不做登录校验
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        HttpSession session = request.getSession(false); // false：没有会话时不要新建
        String uri = request.getRequestURI();

        // ---------- 1. 后台接口：校验管理员登录 ----------
        if (uri.startsWith("/api/admin/")) {
            if (session == null || session.getAttribute(SessionConst.ADMIN) == null) {
                return writeNotLogin(response, "你还没有登录!");
            }
            return true; // 放行
        }

        // ---------- 2. 普通接口：校验用户登录 ----------
        if (session == null || session.getAttribute(SessionConst.USER) == null) {
            return writeNotLogin(response, "你还没有登录!");
        }
        LoginUser user = (LoginUser) session.getAttribute(SessionConst.USER);

        // 每次都查一下 loginroot：如果后台管理员刚刚把该用户设为“禁止登录”，立刻踢下线
        Integer loginroot = queryLoginRoot(user.getUserid());
        if (loginroot != null && loginroot == 0) {
            session.invalidate(); // 销毁会话
            return writeNotLogin(response, "你的账号已被后台管理员设置为禁止登录，系统已强制注销");
        }
        return true; // 放行
    }

    /** 查询用户的登录权限：1 允许，0 禁止 */
    private Integer queryLoginRoot(Integer userid) {
        try {
            return jdbcTemplate.queryForObject(
                    "SELECT loginroot FROM cf2_user WHERE userid = ?", Integer.class, userid);
        } catch (Exception e) {
            // 查不到（用户被删了之类）就当作允许，让后续接口自己处理
            return 1;
        }
    }

    /** 向前端输出统一的“未登录”JSON，并中断本次请求 */
    private boolean writeNotLogin(HttpServletResponse response, String message) throws Exception {
        response.setContentType("application/json;charset=UTF-8");
        PrintWriter writer = response.getWriter();
        writer.write(objectMapper.writeValueAsString(Result.of(401, message)));
        writer.flush();
        return false; // 返回 false 表示不再往下执行接口
    }
}
