package com.cf.controller;

import com.cf.common.ParamUtil;
import com.cf.common.Result;
import com.cf.service.AdminGoodsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 后台管理：商品列表、修改折扣、进货。
 */
@RestController
@RequestMapping("/api/admin/goods")
public class AdminGoodsController {

    @Autowired
    private AdminGoodsService adminGoodsService;

    /** 全部商品：GET /api/admin/goods */
    @GetMapping("")
    public Result<List<Map<String, Object>>> goods() {
        return Result.ok(adminGoodsService.goods());
    }

    /** 修改商品折扣：POST /api/admin/goods/zhekou  { goodsid, zhekou: 8 | 9 | 10 } */
    @PostMapping("/zhekou")
    public Result<Object> updateZhekou(@RequestBody Map<String, Object> body) {
        String message = adminGoodsService.updateZhekou(
                ParamUtil.intVal(body, "goodsid"),
                ParamUtil.intVal(body, "zhekou"));
        return Result.msg(message);
    }

    /** 进货（增加库存）：POST /api/admin/goods/jinhuo  { goodsid, x } */
    @PostMapping("/jinhuo")
    public Result<Object> jinHuo(@RequestBody Map<String, Object> body) {
        String message = adminGoodsService.jinHuo(
                ParamUtil.intVal(body, "goodsid"),
                ParamUtil.intVal(body, "x"));
        return Result.msg(message);
    }

    /** 查询商品名称：GET /api/admin/goods/name?goodsid=1 */
    @GetMapping("/name")
    public Result<String> name(@RequestParam(value = "goodsid", required = false) Integer goodsid) {
        return Result.ok(adminGoodsService.goodsName(goodsid));
    }
}
