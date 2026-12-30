package com.cf.controller;

import com.cf.common.ParamUtil;
import com.cf.common.Result;
import com.cf.common.SessionUtil;
import com.cf.service.ChatService;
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
 * 聊天室接口（普通用户）。
 */
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    @Autowired
    private ChatService chatService;

    /**
     * 聊天室页面说明：GET /api/chat/info
     * 返回 { notice: "聊天室说明" }（对应 cf2_notice.noticeid = 7）。
     */
    @GetMapping("/info")
    public Result<Map<String, Object>> info() {
        return Result.ok(chatService.pageInfo());
    }

    /**
     * 拉取聊天消息：GET /api/chat/messages?maxId=0
     * 前端把已经拿到的最大消息 id 作为 maxId 传上来，只返回比它更新的消息。
     */
    @GetMapping("/messages")
    public Result<List<Map<String, Object>>> messages(
            @RequestParam(value = "maxId", required = false, defaultValue = "0") Long maxId) {
        return Result.ok(chatService.messages(maxId == null ? 0L : maxId));
    }

    /**
     * 已兑换的 CDKEY 状态：GET /api/chat/cdkey-status
     * 聊天室轮询时用来把已加载的 CDKEY 发放消息补上「已兑换」标记（不再发兑换通知消息）。
     */
    @GetMapping("/cdkey-status")
    public Result<List<Map<String, Object>>> cdkeyStatus() {
        return Result.ok(chatService.redeemedCdkeys());
    }

    /** 发送聊天消息：POST /api/chat/send  { msg } */
    @PostMapping("/send")
    public Result<Object> send(@RequestBody Map<String, Object> body, HttpSession session) {
        String message = chatService.sendUserMessage(
                SessionUtil.userId(session), SessionUtil.username(session), ParamUtil.str(body, "msg"));
        return Result.msg(message);
    }
}
