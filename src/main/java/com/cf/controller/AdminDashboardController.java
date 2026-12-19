package com.cf.controller;

import com.cf.common.Result;
import com.cf.service.AdminDashboardService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 后台首页（数据概览）接口。
 */
@RestController
@RequestMapping("/api/admin/dashboard")
public class AdminDashboardController {

    @Autowired
    private AdminDashboardService adminDashboardService;

    /** 后台首页统计数据：GET /api/admin/dashboard */
    @GetMapping("")
    public Result<Map<String, Object>> dashboard() {
        return Result.ok(adminDashboardService.dashboard());
    }
}
