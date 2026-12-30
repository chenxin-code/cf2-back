package com.cf.controller;

import com.cf.common.ParamUtil;
import com.cf.common.Result;
import com.cf.service.ChatService;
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
 * 后台站长聊天室接口：拉取聊天消息、以“站长”身份发消息。
 *
 * <p>聊天室的数据读和普通用户那边是同一张表、同一套查询（复用 ChatService），
 * 区别只是站长消息 userid = -1、is_zhanzhang = 1，且不过滤敏感词。</p>
 */
@RestController
@RequestMapping("/api/admin/chat")
public class AdminChatController {

    @Autowired
    private ChatService chatService;

    /** 拉取 id 大于 maxId 的新消息：GET /api/admin/chat/messages?maxId=0 */
    @GetMapping("/messages")
    public Result<List<Map<String, Object>>> messages(
            @RequestParam(value = "maxId", required = false, defaultValue = "0") Long maxId) {
        return Result.ok(chatService.messages(maxId == null ? 0L : maxId));
    }

    /** 已兑换的 CDKEY 状态：GET /api/admin/chat/cdkey-status（与前台聊天室共用一套查询） */
    @GetMapping("/cdkey-status")
    public Result<List<Map<String, Object>>> cdkeyStatus() {
        return Result.ok(chatService.redeemedCdkeys());
    }

    /** 站长发送聊天消息：POST /api/admin/chat/send  { msg } */
    @PostMapping("/send")
    public Result<Object> send(@RequestBody Map<String, Object> body) {
        String message = chatService.sendAdminMessage(ParamUtil.str(body, "msg"));
        return Result.msg(message);
    }
}
