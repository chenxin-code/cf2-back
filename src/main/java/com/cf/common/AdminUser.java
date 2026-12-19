package com.cf.common;

import java.io.Serializable;

/**
 * 登录成功的后台管理员信息，会保存到 HttpSession 里。
 *
 * <p>字段对应 cf2_manager 表：managerid、managername。</p>
 */
public class AdminUser implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 管理员 ID（对应 cf2_manager.managerid） */
    private Integer managerid;

    /** 管理员账号名 */
    private String managername;

    public AdminUser() {
    }

    public AdminUser(Integer managerid, String managername) {
        this.managerid = managerid;
        this.managername = managername;
    }

    public Integer getManagerid() {
        return managerid;
    }

    public void setManagerid(Integer managerid) {
        this.managerid = managerid;
    }

    public String getManagername() {
        return managername;
    }

    public void setManagername(String managername) {
        this.managername = managername;
    }
}
