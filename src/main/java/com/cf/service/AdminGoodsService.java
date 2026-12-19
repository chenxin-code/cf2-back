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
 * 后台管理：商品列表、修改折扣、进货（增加库存）。
 */
@Service
public class AdminGoodsService {

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    /** 全部商品（按商品ID升序） */
    public List<Map<String, Object>> goods() {
        return jdbc.queryForList("SELECT * FROM cf2_goods ORDER BY goodsid ASC", map());
    }

    /**
     * 修改商品折扣。
     * 折扣在数据库里是 tinyint：10 = 原价、9 = 9折、8 = 8折。
     * 如果设置的和当前一样，返回“无效修改！”（与老项目一致）。
     *
     * @return 成功提示语 "修改成功！"
     */
    @Transactional
    public String updateZhekou(Integer goodsid, Integer zhekou) {
        if (goodsid == null) {
            throw new BizException("请选择商品");
        }
        if (zhekou == null || (zhekou != 8 && zhekou != 9 && zhekou != 10)) {
            throw new BizException("折扣只能是 8、9 或 10");
        }

        // 1. 查当前折扣
        List<Integer> rows = jdbc.queryForList(
                "SELECT zhekou FROM cf2_goods WHERE goodsid = :goodsid",
                map("goodsid", goodsid), Integer.class);
        if (rows.isEmpty()) {
            throw new BizException("商品不存在");
        }
        Integer current = rows.get(0);
        if (current != null && current.intValue() == zhekou.intValue()) {
            throw new BizException("无效修改！");
        }

        // 2. 更新折扣
        int updated = jdbc.update("UPDATE cf2_goods SET zhekou = :zhekou WHERE goodsid = :goodsid",
                map("zhekou", zhekou, "goodsid", goodsid));
        if (updated <= 0) {
            throw new BizException("修改失败！");
        }
        return "修改成功！";
    }

    /**
     * 进货：给某个商品增加库存数量。
     *
     * @param goodsid 商品 ID
     * @param x       进货件数（正整数）
     * @return 与老项目格式一致的提示语，例如：“火麒麟（永久）×10件进货成功！当前火麒麟（永久）库存量：12件”
     */
    @Transactional
    public String jinHuo(Integer goodsid, Integer x) {
        if (goodsid == null) {
            throw new BizException("请选择商品");
        }
        if (x == null || x <= 0) {
            throw new BizException("进货数量必须是正整数");
        }

        // 1. 锁定商品行，避免并发进货时读到旧库存
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM cf2_goods WHERE goodsid = :goodsid FOR UPDATE", map("goodsid", goodsid));
        if (rows.isEmpty()) {
            throw new BizException("商品不存在");
        }
        String goodsname = String.valueOf(rows.get(0).get("goodsname"));

        // 2. 库存增加
        int updated = jdbc.update("UPDATE cf2_goods SET number = number + :x WHERE goodsid = :goodsid",
                map("x", x, "goodsid", goodsid));
        if (updated <= 0) {
            throw new BizException(goodsname + "×" + x + "件进货失败！");
        }

        // 3. 查最新库存并拼提示语
        Integer number = jdbc.queryForObject(
                "SELECT number FROM cf2_goods WHERE goodsid = :goodsid", map("goodsid", goodsid), Integer.class);
        return goodsname + "×" + x + "件进货成功！当前" + goodsname + "库存量：" + number + "件";
    }

    /** 根据商品ID查商品名称（后台进货前弹窗确认用的接口） */
    public String goodsName(Integer goodsid) {
        if (goodsid == null) {
            throw new BizException("请选择商品");
        }
        List<String> rows = jdbc.queryForList(
                "SELECT goodsname FROM cf2_goods WHERE goodsid = :goodsid",
                map("goodsid", goodsid), String.class);
        if (rows.isEmpty()) {
            throw new BizException("商品不存在");
        }
        return rows.get(0);
    }
}
