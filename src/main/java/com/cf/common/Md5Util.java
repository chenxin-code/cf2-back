package com.cf.common;

import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;

/**
 * 密码加密工具类。
 *
 * <p>老项目（PHP）的密码是加了“混淆码 LOGIN_KEY”之后做 MD5 再存进数据库的。
 * 因为新项目的 cf2 库是从老数据库 cf 完整复制来的，所以 Java 这边必须算出完全一样的密文，
 * 否则老用户（包括管理员）就无法登录了。</p>
 *
 * <p>老项目的规则：</p>
 * <ul>
 *   <li>普通用户：password = md5(明文密码 + LOGIN_KEY)</li>
 *   <li>后台管理员：password = md5(md5(md5(LOGIN_KEY + 明文密码)))</li>
 * </ul>
 *
 * <p>MD5 的结果是 32 位小写十六进制字符串，例如 “123456” 加密后是一串固定的字母数字。</p>
 */
public class Md5Util {

    /**
     * 老项目 Conf/config.php 里的 LOGIN_KEY（混淆码）。
     * 迁移新后端时保持原值不变，才能和 cf2 库里已有的密码对上。
     */
    public static final String LOGIN_KEY = "ls1gyhzc45g4";

    private Md5Util() {
    }

    /** 对任意字符串做 MD5，返回 32 位小写十六进制 */
    public static String md5(String text) {
        return DigestUtils.md5DigestAsHex(text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 计算普通用户密码的密文：md5(明文 + LOGIN_KEY)
     *
     * @param plainPassword 用户输入的明文密码
     * @return 存进 cf2_user.password 的密文
     */
    public static String encryptUserPassword(String plainPassword) {
        return md5(plainPassword + LOGIN_KEY);
    }

    /**
     * 计算后台管理员密码的密文：md5(md5(md5(LOGIN_KEY + 明文)))
     *
     * @param plainPassword 管理员输入的明文密码
     * @return 与 cf2_manager.password 比较的密文
     */
    public static String encryptAdminPassword(String plainPassword) {
        return md5(md5(md5(LOGIN_KEY + plainPassword)));
    }
}
