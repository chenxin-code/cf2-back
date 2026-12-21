package com.cf.controller;

import com.cf.common.PageResult;
import com.cf.common.ParamUtil;
import com.cf.common.Result;
import com.cf.common.SessionUtil;
import com.cf.service.LunhuiService;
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
 * 轮回抽奖活动接口。
 */
@RestController
@RequestMapping("/api/lunhui")
public class LunhuiController {

    @Autowired
    private LunhuiService lunhuiService;

    /** 轮回抽奖页面初始化数据：GET /api/lunhui */
    @GetMapping("")
    public Result<Map<String, Object>> index(HttpSession session) {
        return Result.ok(lunhuiService.index(SessionUtil.userId(session)));
    }

    /** 购买钥匙：POST /api/lunhui/buy  { qb: 10 | 100 } */
    @PostMapping("/buy")
    public Result<Object> buy(@RequestBody Map<String, Object> body, HttpSession session) {
        String message = lunhuiService.buy(
                SessionUtil.userId(session),
                SessionUtil.username(session),
                ParamUtil.intVal(body, "qb"));
        return Result.msg(message);
    }

    /** 自选格选武器：POST /api/lunhui/pick  { slot: 1 | 2, pickId: "C0748" } */
    @PostMapping("/pick")
    public Result<Map<String, Object>> pick(@RequestBody Map<String, Object> body, HttpSession session) {
        Map<String, Object> data = lunhuiService.pick(
                SessionUtil.userId(session),
                ParamUtil.intVal(body, "slot"),
                ParamUtil.str(body, "pickId"));
        return Result.ok(data);
    }

    /** 抽奖：POST /api/lunhui/draw */
    @PostMapping("/draw")
    public Result<Map<String, Object>> draw(HttpSession session) {
        Map<String, Object> data = lunhuiService.draw(
                SessionUtil.userId(session),
                SessionUtil.username(session));
        return Result.ok(data);
    }

    /** 开启新一轮（12 格全部抽完后可用）：POST /api/lunhui/reset */
    @PostMapping("/reset")
    public Result<Map<String, Object>> reset(HttpSession session) {
        return Result.ok(lunhuiService.reset(SessionUtil.userId(session)));
    }

    /** 我的钥匙购买记录（分页）：GET /api/lunhui/records/goumai?page=1 */
    @GetMapping("/records/goumai")
    public Result<PageResult> goumaiRecords(@RequestParam(value = "page", required = false) Integer page,
                                            HttpSession session) {
        return Result.ok(lunhuiService.goumaiRecords(SessionUtil.userId(session), page));
    }

    /** 我的中奖记录（分页）：GET /api/lunhui/records/choujiang?page=1 */
    @GetMapping("/records/choujiang")
    public Result<PageResult> choujiangRecords(@RequestParam(value = "page", required = false) Integer page,
                                               HttpSession session) {
        return Result.ok(lunhuiService.choujiangRecords(SessionUtil.userId(session), page));
    }

    /** 全站中奖公告：GET /api/lunhui/gonggao */
    @GetMapping("/gonggao")
    public Result<List<Map<String, Object>>> gonggao() {
        return Result.ok(lunhuiService.gonggao());
    }
}
