package com.cf.controller;

import com.cf.common.PageResult;
import com.cf.common.ParamUtil;
import com.cf.common.Result;
import com.cf.common.SessionUtil;
import com.cf.service.BaoxiangService;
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
 * 生财宝箱活动接口。
 */
@RestController
@RequestMapping("/api/baoxiang")
public class BaoxiangController {

    @Autowired
    private BaoxiangService baoxiangService;

    /** 生财宝箱页面初始化数据：GET /api/baoxiang */
    @GetMapping("")
    public Result<Map<String, Object>> index(HttpSession session) {
        return Result.ok(baoxiangService.index(SessionUtil.userId(session)));
    }

    /** 购买钥匙：POST /api/baoxiang/buy  { qb: 10 | 100 } */
    @PostMapping("/buy")
    public Result<Object> buy(@RequestBody Map<String, Object> body, HttpSession session) {
        String message = baoxiangService.buy(
                SessionUtil.userId(session),
                SessionUtil.username(session),
                ParamUtil.intVal(body, "qb"));
        return Result.msg(message);
    }

    /** 开启宝箱：POST /api/baoxiang/open */
    @PostMapping("/open")
    public Result<Map<String, Object>> open(HttpSession session) {
        Map<String, Object> data = baoxiangService.open(
                SessionUtil.userId(session),
                SessionUtil.username(session));
        return Result.ok(data);
    }

    /** 我的钥匙购买记录（分页）：GET /api/baoxiang/records/goumai?page=1 */
    @GetMapping("/records/goumai")
    public Result<PageResult> goumaiRecords(@RequestParam(value = "page", required = false) Integer page,
                                            HttpSession session) {
        return Result.ok(baoxiangService.goumaiRecords(SessionUtil.userId(session), page));
    }

    /** 我的开箱记录（分页）：GET /api/baoxiang/records/kaixiang?page=1 */
    @GetMapping("/records/kaixiang")
    public Result<PageResult> kaixiangRecords(@RequestParam(value = "page", required = false) Integer page,
                                              HttpSession session) {
        return Result.ok(baoxiangService.kaixiangRecords(SessionUtil.userId(session), page));
    }

    /** 全站中奖公告：GET /api/baoxiang/gonggao */
    @GetMapping("/gonggao")
    public Result<List<Map<String, Object>>> gonggao() {
        return Result.ok(baoxiangService.gonggao());
    }
}
