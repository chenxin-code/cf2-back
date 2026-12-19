package com.cf.controller;

import com.cf.common.PageResult;
import com.cf.common.ParamUtil;
import com.cf.common.Result;
import com.cf.common.SessionUtil;
import com.cf.service.ShopService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpSession;
import java.util.Map;

/**
 * 游戏商城接口。
 */
@RestController
@RequestMapping("/api/shop")
public class ShopController {

    @Autowired
    private ShopService shopService;

    /** 商城首页数据：GET /api/shop */
    @GetMapping("")
    public Result<Map<String, Object>> shopIndex(HttpSession session) {
        return Result.ok(shopService.shopIndex(SessionUtil.userId(session)));
    }

    /** 购买商品：POST /api/shop/buy  { goodsid, payType: "qb" | "cfdian" } */
    @PostMapping("/buy")
    public Result<Object> buy(@RequestBody Map<String, Object> body, HttpSession session) {
        String message = shopService.buy(
                SessionUtil.userId(session),
                SessionUtil.username(session),
                ParamUtil.intVal(body, "goodsid"),
                ParamUtil.str(body, "payType"));
        return Result.msg(message);
    }

    /** 我的购买记录（分页）：GET /api/shop/records?page=1 */
    @GetMapping("/records")
    public Result<PageResult> records(@RequestParam(value = "page", required = false) Integer page,
                                      HttpSession session) {
        return Result.ok(shopService.myRecords(SessionUtil.userId(session), page));
    }
}
