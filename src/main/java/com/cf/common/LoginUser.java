package com.cf.common;

import java.io.Serializable;

/**
 * 登录成功的普通用户信息，会保存到 HttpSession 里。
 *
 * <p>只需要存 userid 和 username 两个字段就够了，
 * 其它数据（头像、QB 余额）每次用时现查数据库，保证是最新的。</p>
 */
public class LoginUser implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户 ID（对应 cf2_user.userid） */
    private Integer userid;

    /** 用户名 */
    private String username;

    public LoginUser() {
    }

    public LoginUser(Integer userid, String username) {
        this.userid = userid;
        this.username = username;
    }

    public Integer getUserid() {
        return userid;
    }

    public void setUserid(Integer userid) {
        this.userid = userid;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }
}
