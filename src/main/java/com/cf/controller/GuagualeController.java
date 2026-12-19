package com.cf.controller;

import com.cf.common.PageResult;
import com.cf.common.ParamUtil;
import com.cf.common.Result;
import com.cf.common.SessionUtil;
import com.cf.service.GuagualeService;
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
 * 刮刮乐活动接口。
 */
@RestController
@RequestMapping("/api/guaguale")
public class GuagualeController {

    @Autowired
    private GuagualeService guagualeService;

    /** 刮刮乐页面初始化数据：GET /api/guaguale */
    @GetMapping("")
    public Result<Map<String, Object>> index(HttpSession session) {
        return Result.ok(guagualeService.index(SessionUtil.userId(session)));
    }

    /** 充值（买刮刮卡送CF点）：POST /api/guaguale/pay  { qb: 10 | 100 } */
    @PostMapping("/pay")
    public Result<Object> pay(@RequestBody Map<String, Object> body, HttpSession session) {
        String message = guagualeService.pay(
                SessionUtil.userId(session),
                SessionUtil.username(session),
                ParamUtil.intVal(body, "qb"));
        return Result.msg(message);
    }

    /** 刮卡抽奖：POST /api/guaguale/guaka  { obj: "sishen" | "wuying" | ... } */
    @PostMapping("/guaka")
    public Result<Map<String, Object>> guaka(@RequestBody Map<String, Object> body, HttpSession session) {
        Map<String, Object> data = guagualeService.guaka(
                SessionUtil.userId(session),
                SessionUtil.username(session),
                ParamUtil.str(body, "obj"));
        return Result.ok(data);
    }

    /** 积分兑换永久武器：POST /api/guaguale/exchange  { key: "sishen" | ... } */
    @PostMapping("/exchange")
    public Result<Object> exchange(@RequestBody Map<String, Object> body, HttpSession session) {
        String message = guagualeService.exchange(
                SessionUtil.userId(session),
                SessionUtil.username(session),
                ParamUtil.str(body, "key"));
        return Result.msg(message);
    }

    /** 我的充值记录（分页）：GET /api/guaguale/records/chongzhi?page=1 */
    @GetMapping("/records/chongzhi")
    public Result<PageResult> chongzhiRecords(@RequestParam(value = "page", required = false) Integer page,
                                              HttpSession session) {
        return Result.ok(guagualeService.chongzhiRecords(SessionUtil.userId(session), page));
    }

    /** 我的刮卡记录（分页）：GET /api/guaguale/records/guaka?page=1 */
    @GetMapping("/records/guaka")
    public Result<PageResult> guakaRecords(@RequestParam(value = "page", required = false) Integer page,
                                           HttpSession session) {
        return Result.ok(guagualeService.guakaRecords(SessionUtil.userId(session), page));
    }

    /** 我的兑换记录（分页）：GET /api/guaguale/records/duihuan?page=1 */
    @GetMapping("/records/duihuan")
    public Result<PageResult> duihuanRecords(@RequestParam(value = "page", required = false) Integer page,
                                             HttpSession session) {
        return Result.ok(guagualeService.duihuanRecords(SessionUtil.userId(session), page));
    }

    /** 全站中奖公告：GET /api/guaguale/gonggao */
    @GetMapping("/gonggao")
    public Result<List<Map<String, Object>>> gonggao() {
        return Result.ok(guagualeService.gonggao());
    }
}
