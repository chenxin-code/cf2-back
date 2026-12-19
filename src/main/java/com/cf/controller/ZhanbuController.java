package com.cf.controller;

import com.cf.common.PageResult;
import com.cf.common.ParamUtil;
import com.cf.common.Result;
import com.cf.common.SessionUtil;
import com.cf.service.ZhanbuService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpSession;
import java.util.List;
import java.util.Map;

/**
 * 占卜活动接口。
 *
 * <p>Controller 层只做三件事：从请求里取参数、调用 Service 干活、把结果包成 Result 返回。
 * 真正的业务逻辑都在 {@link ZhanbuService} 里。</p>
 */
@RestController
@RequestMapping("/api/zhanbu")
public class ZhanbuController {

    @Autowired
    private ZhanbuService zhanbuService;

    /** 占卜页面初始化数据：GET /api/zhanbu */
    @GetMapping("")
    public Result<Map<String, Object>> index(HttpSession session) {
        return Result.ok(zhanbuService.index(SessionUtil.userId(session)));
    }

    /** 购买占卜球：POST /api/zhanbu/buy  { qb: 10 | 100 } */
    @PostMapping("/buy")
    public Result<Object> buy(@RequestBody Map<String, Object> body, HttpSession session) {
        String message = zhanbuService.buy(
                SessionUtil.userId(session),
                SessionUtil.username(session),
                ParamUtil.intVal(body, "qb"));
        return Result.msg(message);
    }

    /** 翻牌抽奖：POST /api/zhanbu/fanpai  { weapon: "huoqilin", card: 1 | 2 | 3 } */
    @PostMapping("/fanpai")
    public Result<Map<String, Object>> fanpai(@RequestBody Map<String, Object> body, HttpSession session) {
        Map<String, Object> data = zhanbuService.fanpai(
                SessionUtil.userId(session),
                SessionUtil.username(session),
                ParamUtil.str(body, "weapon"),
                ParamUtil.intVal(body, "card"));
        return Result.ok(data);
    }

    /** 我的翻牌记录（分页）：GET /api/zhanbu/records?page=1 */
    @GetMapping("/records")
    public Result<PageResult> records(@RequestParam(value = "page", required = false) Integer page,
                                      HttpSession session) {
        return Result.ok(zhanbuService.records(SessionUtil.userId(session), page));
    }

    /** 我的占卜球购买记录（分页）：GET /api/zhanbu/buyRecords?page=1 */
    @GetMapping("/buyRecords")
    public Result<PageResult> buyRecords(@RequestParam(value = "page", required = false) Integer page,
                                         HttpSession session) {
        return Result.ok(zhanbuService.buyRecords(SessionUtil.userId(session), page));
    }

    /** 全站中奖公告：GET /api/zhanbu/gonggao */
    @GetMapping("/gonggao")
    public Result<List<Map<String, Object>>> gonggao() {
        return Result.ok(zhanbuService.gonggao());
    }
}
