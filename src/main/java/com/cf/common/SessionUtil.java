package com.cf.common;

import javax.servlet.http.HttpSession;

/**
 * 从 Session 里快速取当前登录用户的工具方法。
 */
public class SessionUtil {

    private SessionUtil() {
    }

    /** 取当前登录的普通用户对象（拦截器已保证一定存在） */
    public static LoginUser user(HttpSession session) {
        return (LoginUser) session.getAttribute(SessionConst.USER);
    }

    /** 取当前登录普通用户的 userid */
    public static Integer userId(HttpSession session) {
        LoginUser u = user(session);
        return u == null ? null : u.getUserid();
    }

    /** 取当前登录普通用户的用户名 */
    public static String username(HttpSession session) {
        LoginUser u = user(session);
        return u == null ? null : u.getUsername();
    }

    /** 取当前登录的管理员对象 */
    public static AdminUser admin(HttpSession session) {
        return (AdminUser) session.getAttribute(SessionConst.ADMIN);
    }
}
