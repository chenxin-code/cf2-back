package com.cf.controller;

import com.cf.common.ParamUtil;
import com.cf.common.Result;
import com.cf.service.AdminNoticeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 后台管理：公告 / 活动说明 / 告示的查询与修改。
 */
@RestController
@RequestMapping("/api/admin/notices")
public class AdminNoticeController {

    @Autowired
    private AdminNoticeService adminNoticeService;

    /** 全部公告：GET /api/admin/notices */
    @GetMapping("")
    public Result<List<Map<String, Object>>> list() {
        return Result.ok(adminNoticeService.list());
    }

    /** 修改公告内容：POST /api/admin/notices/update  { noticeid, content } */
    @PostMapping("/update")
    public Result<Object> update(@RequestBody Map<String, Object> body) {
        String message = adminNoticeService.update(
                ParamUtil.intVal(body, "noticeid"),
                ParamUtil.str(body, "content"));
        return Result.msg(message);
    }
}
