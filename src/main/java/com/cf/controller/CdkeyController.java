package com.cf.controller;

import com.cf.common.ParamUtil;
import com.cf.common.Result;
import com.cf.common.SessionUtil;
import com.cf.service.CdkeyService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpSession;
import java.util.Map;

/**
 * 前台 CDKEY 兑换接口（需要普通用户登录，由 AuthInterceptor 统一校验）。
 */
@RestController
@RequestMapping("/api/cdkey")
public class CdkeyController {

    @Autowired
    private CdkeyService cdkeyService;

    /** 凭 CDKEY 兑换 QB：POST /api/cdkey/redeem  { cdkey, yzm } */
    @PostMapping("/redeem")
    public Result<Map<String, Object>> redeem(@RequestBody Map<String, Object> body, HttpSession session) {
        Map<String, Object> data = cdkeyService.redeem(
                SessionUtil.userId(session),
                SessionUtil.username(session),
                ParamUtil.str(body, "cdkey"),
                ParamUtil.str(body, "yzm"),
                session);
        return Result.ok("兑换成功！获得" + data.get("qb") + "QB", data);
    }
}
