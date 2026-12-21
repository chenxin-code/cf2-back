package com.cf.controller;

import com.cf.common.Result;
import com.cf.service.AdminRecordService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 后台管理：13 类流水记录的分页查询接口。
 *
 * <p>所有接口都是 GET，筛选条件放在 URL 查询参数里，例如：
 * GET /api/admin/records/goodsBuy?username=张&amp;zhekou=9折&amp;buytime1=2026-01-01&amp;page=1</p>
 *
 * <p>返回的数据结构：{ list, total, page, pageSize, totalPages, allTotal, percent }</p>
 */
@RestController
@RequestMapping("/api/admin/records")
public class AdminRecordController {

    @Autowired
    private AdminRecordService adminRecordService;

    /** 1. 商城购买记录：GET /api/admin/records/goodsBuy */
    @GetMapping("/goodsBuy")
    public Result<Map<String, Object>> goodsBuy(@RequestParam Map<String, String> params) {
        return Result.ok(adminRecordService.goodsBuy(params));
    }

    /** 2. 占卜购买记录：GET /api/admin/records/zhanbuGoumai */
    @GetMapping("/zhanbuGoumai")
    public Result<Map<String, Object>> zhanbuGoumai(@RequestParam Map<String, String> params) {
        return Result.ok(adminRecordService.zhanbuGoumai(params));
    }

    /** 3. 占卜翻牌记录：GET /api/admin/records/zhanbuFanpai */
    @GetMapping("/zhanbuFanpai")
    public Result<Map<String, Object>> zhanbuFanpai(@RequestParam Map<String, String> params) {
        return Result.ok(adminRecordService.zhanbuFanpai(params));
    }

    /** 4. 刮刮乐充值记录：GET /api/admin/records/guagualeChongzhi */
    @GetMapping("/guagualeChongzhi")
    public Result<Map<String, Object>> guagualeChongzhi(@RequestParam Map<String, String> params) {
        return Result.ok(adminRecordService.guagualeChongzhi(params));
    }

    /** 5. 刮刮乐刮卡记录：GET /api/admin/records/guagualeGuaka */
    @GetMapping("/guagualeGuaka")
    public Result<Map<String, Object>> guagualeGuaka(@RequestParam Map<String, String> params) {
        return Result.ok(adminRecordService.guagualeGuaka(params));
    }

    /** 6. 刮刮乐兑换记录：GET /api/admin/records/guagualeDuihuan */
    @GetMapping("/guagualeDuihuan")
    public Result<Map<String, Object>> guagualeDuihuan(@RequestParam Map<String, String> params) {
        return Result.ok(adminRecordService.guagualeDuihuan(params));
    }

    /** 7. 生财宝箱购买记录：GET /api/admin/records/baoxiangGoumai */
    @GetMapping("/baoxiangGoumai")
    public Result<Map<String, Object>> baoxiangGoumai(@RequestParam Map<String, String> params) {
        return Result.ok(adminRecordService.baoxiangGoumai(params));
    }

    /** 8. 生财宝箱开箱记录：GET /api/admin/records/baoxiangKaixiang */
    @GetMapping("/baoxiangKaixiang")
    public Result<Map<String, Object>> baoxiangKaixiang(@RequestParam Map<String, String> params) {
        return Result.ok(adminRecordService.baoxiangKaixiang(params));
    }

    /** 9. 点赞记录：GET /api/admin/records/dianzan */
    @GetMapping("/dianzan")
    public Result<Map<String, Object>> dianzan(@RequestParam Map<String, String> params) {
        return Result.ok(adminRecordService.dianzan(params));
    }

    /** 10. CDKEY生成记录：GET /api/admin/records/cdkeyGenerate */
    @GetMapping("/cdkeyGenerate")
    public Result<Map<String, Object>> cdkeyGenerate(@RequestParam Map<String, String> params) {
        return Result.ok(adminRecordService.cdkeyGenerate(params));
    }

    /** 11. CDKEY兑换记录：GET /api/admin/records/cdkeyRedeem */
    @GetMapping("/cdkeyRedeem")
    public Result<Map<String, Object>> cdkeyRedeem(@RequestParam Map<String, String> params) {
        return Result.ok(adminRecordService.cdkeyRedeem(params));
    }

    /** 12. 轮回抽奖购买记录：GET /api/admin/records/lunhuiGoumai */
    @GetMapping("/lunhuiGoumai")
    public Result<Map<String, Object>> lunhuiGoumai(@RequestParam Map<String, String> params) {
        return Result.ok(adminRecordService.lunhuiGoumai(params));
    }

    /** 13. 轮回抽奖中奖记录：GET /api/admin/records/lunhuiChoujiang */
    @GetMapping("/lunhuiChoujiang")
    public Result<Map<String, Object>> lunhuiChoujiang(@RequestParam Map<String, String> params) {
        return Result.ok(adminRecordService.lunhuiChoujiang(params));
    }
}
