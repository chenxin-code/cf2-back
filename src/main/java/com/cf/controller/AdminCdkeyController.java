package com.cf.controller;

import com.cf.common.ParamUtil;
import com.cf.common.Result;
import com.cf.service.CdkeyService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 后台管理：CDKEY 生成接口（需要管理员登录，由 AuthInterceptor 统一校验）。
 *
 * <p>生成成功后会自动以“站长”身份把 CDKEY 发到聊天室。
 * 生成记录 / 兑换记录是只读列表，统一放在 /api/admin/records/cdkeyGenerate 和
 * /api/admin/records/cdkeyRedeem（见 AdminRecordController）。</p>
 */
@RestController
@RequestMapping("/api/admin/cdkey")
public class AdminCdkeyController {

    @Autowired
    private CdkeyService cdkeyService;

    /** 生成一枚 CDKEY：POST /api/admin/cdkey/generate  { qb }（100~1000，100 的整数倍） */
    @PostMapping("/generate")
    public Result<Map<String, Object>> generate(@RequestBody Map<String, Object> body) {
        Map<String, Object> data = cdkeyService.generate(ParamUtil.intVal(body, "qb"));
        return Result.ok("CDKEY生成成功！已自动以站长身份发送到聊天室", data);
    }
}
