package com.cf.service;

import com.cf.common.BizException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static com.cf.common.ParamUtil.map;

/**
 * 后台管理：公告 / 活动说明 / 告示的查询与修改。
 *
 * <p>cf2_notice 表固定有 8 行：
 * 1 首页公告、2 占卜说明、3 刮刮乐说明、4 生财宝箱说明、5 商城说明、6 站长公告、7 聊天室公告、8 轮回抽奖说明。</p>
 */
@Service
public class AdminNoticeService {

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    /** 全部公告（按 noticeid 升序，按固定编号顺序展示） */
    public List<Map<String, Object>> list() {
        return jdbc.queryForList("SELECT * FROM cf2_notice ORDER BY noticeid ASC", map());
    }

    /**
     * 修改公告内容。
     * 如果新内容和原来的一模一样，返回“无效修改！”（与老项目一致）。
     *
     * @return 成功提示语 "修改成功！"
     */
    @Transactional
    public String update(Integer noticeid, String content) {
        if (noticeid == null) {
            throw new BizException("请选择要修改的公告");
        }
        if (content == null) {
            throw new BizException("公告内容不能为空");
        }

        // 1. 查原内容
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT content FROM cf2_notice WHERE noticeid = :noticeid", map("noticeid", noticeid));
        if (rows.isEmpty()) {
            throw new BizException("公告不存在");
        }
        Object old = rows.get(0).get("content");
        String oldContent = old == null ? "" : String.valueOf(old);
        if (oldContent.equals(content)) {
            throw new BizException("无效修改！");
        }

        // 2. 更新内容
        int updated = jdbc.update("UPDATE cf2_notice SET content = :content WHERE noticeid = :noticeid",
                map("content", content, "noticeid", noticeid));
        if (updated <= 0) {
            throw new BizException("修改失败！");
        }
        return "修改成功！";
    }
}
