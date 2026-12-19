package com.cf.controller;

import com.cf.common.PageResult;
import com.cf.common.Result;
import com.cf.common.SessionUtil;
import com.cf.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpSession;
import java.util.Map;

/**
 * 用户侧通用接口：首页数据、点赞、游戏仓库、账号统计。
 */
@RestController
@RequestMapping("/api")
public class UserController {

    @Autowired
    private UserService userService;

    /** 首页数据：GET /api/home/index */
    @GetMapping("/home/index")
    public Result<Map<String, Object>> homeIndex(HttpSession session) {
        return Result.ok(userService.homeIndex(SessionUtil.userId(session)));
    }

    /**
     * 点赞：POST /api/home/dianzan
     * 返回 { message, qbGained, qb }，message 是要展示给用户的提示语。
     */
    @PostMapping("/home/dianzan")
    public Result<Map<String, Object>> dianzan(HttpSession session) {
        Map<String, Object> data = userService.dianzan(SessionUtil.userId(session));
        return Result.ok(String.valueOf(data.get("message")), data);
    }

    /** 我的点赞记录（分页）：GET /api/home/dianzan/records?page=1 */
    @GetMapping("/home/dianzan/records")
    public Result<PageResult> dianzanRecords(@RequestParam(value = "page", required = false) Integer page,
                                             HttpSession session) {
        return Result.ok(userService.dianzanRecords(SessionUtil.userId(session), page));
    }

    /** 我的资产统计：GET /api/user/stats */
    @GetMapping("/user/stats")
    public Result<Map<String, Object>> stats(HttpSession session) {
        return Result.ok(userService.stats(SessionUtil.userId(session)));
    }

    /** 我的游戏仓库：GET /api/depot/me */
    @GetMapping("/depot/me")
    public Result<Map<String, Object>> myDepot(HttpSession session) {
        return Result.ok(userService.getDepot(SessionUtil.userId(session)));
    }

    /**
     * 查看指定用户的游戏仓库：GET /api/depot/user/{userid}
     * 聊天室里点击其他用户的头像时，用来弹出对方的仓库。
     */
    @GetMapping("/depot/user/{userid}")
    public Result<Map<String, Object>> userDepot(@PathVariable("userid") Integer userid) {
        return Result.ok(userService.getDepot(userid));
    }
}
