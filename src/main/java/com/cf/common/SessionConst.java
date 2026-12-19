package com.cf.common;

/**
 * Session（会话）里用到的属性名常量。
 *
 * <p>“Session”可以理解为服务器给每个浏览器准备的一个小抽屉：
 * 用户登录成功后，服务器把用户信息放进抽屉；之后浏览器每次请求都带着
 * 会话编号（Cookie 里的 JSESSIONID），服务器就能从抽屉里认出是谁。</p>
 *
 * <p>把 key 定义成常量，避免手写字符串写错。</p>
 */
public class SessionConst {

    /** 普通用户登录后，在 session 里的属性名（沿用老项目的名字 ok） */
    public static final String USER = "ok";

    /** 后台管理员登录后，在 session 里的属性名（沿用老项目的名字 yes） */
    public static final String ADMIN = "yes";

    /** 图形验证码答案（存的是用户输入数字的 MD5）的属性名 */
    public static final String CAPTCHA = "verify";

    private SessionConst() {
    }
}
