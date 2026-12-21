package com.cf.controller;

import com.cf.common.PageResult;
import com.cf.common.ParamUtil;
import com.cf.common.Result;
import com.cf.service.AdminUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 后台管理：用户、仓库、以及四个活动（占卜/刮刮乐/生财宝箱/轮回抽奖）的用户数据列表。
 *
 * <p>所有筛选列表都是 GET 请求，查询条件直接拼在 URL 上，
 * 例如：GET /api/admin/users?username=张&loginroot=允许&page=1
 * Spring 会把所有查询参数装进 @RequestParam Map&lt;String, String&gt; params 里。</p>
 */
@RestController
@RequestMapping("/api/admin")
public class AdminUserController {

    @Autowired
    private AdminUserService adminUserService;

    /** 用户列表（分页+筛选）：GET /api/admin/users */
    @GetMapping("/users")
    public Result<PageResult> users(@RequestParam Map<String, String> params) {
        return Result.ok(adminUserService.users(params));
    }

    /**
     * 切换用户权限开关：POST /api/admin/users/toggle  { userid, field }
     * field 只能是 loginroot（登录权限）、dianzanroot（点赞权限）、chatroot（聊天权限）。
     */
    @PostMapping("/users/toggle")
    public Result<Object> toggle(@RequestBody Map<String, Object> body) {
        String message = adminUserService.toggleRoot(
                ParamUtil.intVal(body, "userid"),
                ParamUtil.str(body, "field"));
        return Result.msg(message);
    }

    /** 仓库列表（分页+筛选）：GET /api/admin/depots */
    @GetMapping("/depots")
    public Result<PageResult> depots(@RequestParam Map<String, String> params) {
        return Result.ok(adminUserService.depots(params));
    }

    /** 查看指定用户的完整仓库：GET /api/admin/depots/{userid} */
    @GetMapping("/depots/{userid}")
    public Result<Map<String, Object>> depot(@PathVariable("userid") Integer userid) {
        return Result.ok(adminUserService.depot(userid));
    }

    /** 占卜用户数据列表（分页+筛选）：GET /api/admin/zhanbu */
    @GetMapping("/zhanbu")
    public Result<PageResult> zhanbu(@RequestParam Map<String, String> params) {
        return Result.ok(adminUserService.zhanbuList(params));
    }

    /** 刮刮乐用户数据列表（分页+筛选）：GET /api/admin/guaguale */
    @GetMapping("/guaguale")
    public Result<PageResult> guaguale(@RequestParam Map<String, String> params) {
        return Result.ok(adminUserService.guagualeList(params));
    }

    /** 生财宝箱用户数据列表（分页+筛选）：GET /api/admin/baoxiang */
    @GetMapping("/baoxiang")
    public Result<PageResult> baoxiang(@RequestParam Map<String, String> params) {
        return Result.ok(adminUserService.baoxiangList(params));
    }

    /** 轮回抽奖用户数据列表（分页+筛选）：GET /api/admin/lunhui */
    @GetMapping("/lunhui")
    public Result<PageResult> lunhui(@RequestParam Map<String, String> params) {
        return Result.ok(adminUserService.lunhuiList(params));
    }
}
