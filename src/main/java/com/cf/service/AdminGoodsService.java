package com.cf.service;

import com.cf.common.BizException;
import com.cf.common.ParamUtil;
import com.cf.common.WeaponGrade;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static com.cf.common.ParamUtil.map;

/**
 * 后台管理：商品增删改查（列表 / 新增 / 编辑 / 删除）、修改折扣、进货（增加库存）。
 */
@Service
public class AdminGoodsService {

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    /**
     * 全部商品（按商品ID倒序，新添加的在前）。
     * 传了 keyword 就按商品名称模糊搜索。
     */
    public List<Map<String, Object>> goods(String keyword) {
        if (keyword != null && !keyword.trim().isEmpty()) {
            return jdbc.queryForList(
                    "SELECT * FROM cf2_goods WHERE goodsname LIKE :keyword ORDER BY goodsid DESC",
                    map("keyword", "%" + keyword.trim() + "%"));
        }
        return jdbc.queryForList("SELECT * FROM cf2_goods ORDER BY goodsid DESC", map());
    }

    /**
     * 新增商品。
     *
     * @param body 前端提交的商品表单（goodsname / qb / cfdian / zhekou / desc / logo / number / grade）
     * @return 成功提示语，例如“新增商品「火麒麟」成功！”
     */
    @Transactional
    public String create(Map<String, Object> body) {
        Map<String, Object> form = validateForm(body);
        jdbc.update("INSERT INTO cf2_goods (goodsname, qb, cfdian, zhekou, `desc`, logo, number, grade) "
                        + "VALUES (:goodsname, :qb, :cfdian, :zhekou, :desc, :logo, :number, :grade)",
                form);
        return "新增商品「" + form.get("goodsname") + "」成功！";
    }

    /**
     * 编辑商品（整条商品信息都会被表单里的新值覆盖）。
     *
     * @param body 前端提交的商品表单，比新增多一个 goodsid
     * @return 成功提示语，例如“修改商品「火麒麟」成功！”
     */
    @Transactional
    public String update(Map<String, Object> body) {
        Integer goodsid = ParamUtil.intVal(body, "goodsid");
        if (goodsid == null) {
            throw new BizException("请选择商品");
        }
        Map<String, Object> form = validateForm(body);

        Integer exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM cf2_goods WHERE goodsid = :goodsid",
                map("goodsid", goodsid), Integer.class);
        if (exists == null || exists == 0) {
            throw new BizException("商品不存在");
        }

        form.put("goodsid", goodsid);
        jdbc.update("UPDATE cf2_goods SET goodsname = :goodsname, qb = :qb, "
                        + "cfdian = :cfdian, zhekou = :zhekou, `desc` = :desc, logo = :logo, number = :number, "
                        + "grade = :grade WHERE goodsid = :goodsid",
                form);
        return "修改商品「" + form.get("goodsname") + "」成功！";
    }

    /**
     * 删除商品。
     *
     * @param goodsid 商品 ID
     * @return 成功提示语，例如“已删除商品「火麒麟」”
     */
    @Transactional
    public String delete(Integer goodsid) {
        if (goodsid == null) {
            throw new BizException("请选择商品");
        }
        List<String> rows = jdbc.queryForList(
                "SELECT goodsname FROM cf2_goods WHERE goodsid = :goodsid",
                map("goodsid", goodsid), String.class);
        if (rows.isEmpty()) {
            throw new BizException("商品不存在");
        }
        jdbc.update("DELETE FROM cf2_goods WHERE goodsid = :goodsid", map("goodsid", goodsid));
        return "已删除商品「" + rows.get(0) + "」";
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
     * @return 提示语，例如：“火麒麟×10件进货成功！当前火麒麟库存量：12件”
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

    /**
     * 校验新增 / 编辑商品提交的表单，返回整理好、可以直接拼进 SQL 的字段 Map。
     * 新增和编辑共用这一套规则，保证两边校验口径一致。
     *
     * <p>校验里的上限都是数据库列类型的上限（tinyint / smallint / mediumint / varchar），
     * 提前拦下来提示给管理员，避免直接抛数据库异常。</p>
     */
    private Map<String, Object> validateForm(Map<String, Object> body) {
        // 商品名称：必填，最长 30 个字（varchar(30)）
        String goodsname = ParamUtil.str(body, "goodsname");
        goodsname = goodsname == null ? "" : goodsname.trim();
        if (goodsname.isEmpty()) {
            throw new BizException("请填写商品名称");
        }
        if (goodsname.length() > 30) {
            throw new BizException("商品名称不能超过 30 个字");
        }

        // QB 价格：0~32767（smallint，0 表示可以免费领取）
        Integer qb = ParamUtil.intVal(body, "qb");
        if (qb == null || qb < 0 || qb > 32767) {
            throw new BizException("QB 价格需为 0~32767 的整数");
        }

        // CF点 价格：0~8388607（mediumint）；折扣价按百位取整，所以原价必须是 100 的整数倍
        Integer cfdian = ParamUtil.intVal(body, "cfdian");
        if (cfdian == null || cfdian < 0 || cfdian > 8388607) {
            throw new BizException("CF点 价格需为 0~8388607 的整数");
        }
        if (cfdian % 100 != 0) {
            throw new BizException("CF点 价格需为 100 的整数倍");
        }

        // 折扣：10 = 原价、9 = 9折、8 = 8折
        Integer zhekou = ParamUtil.intVal(body, "zhekou");
        if (zhekou == null || (zhekou != 8 && zhekou != 9 && zhekou != 10)) {
            throw new BizException("折扣只能是原价、9折或8折");
        }

        // 描述：选填（数据库列名是 desc，是 SQL 关键字，拼 SQL 时要加反引号）
        String desc = ParamUtil.str(body, "desc");
        desc = desc == null ? "" : desc.trim();

        // 图片链接：支持 http(s):// 外链，或站内 / 开头的路径（如 /images/xxx.png）
        String logo = ParamUtil.str(body, "logo");
        logo = logo == null ? "" : logo.trim();
        if (logo.isEmpty()) {
            throw new BizException("请填写商品图片链接");
        }
        if (!logo.startsWith("http://") && !logo.startsWith("https://") && !logo.startsWith("/")) {
            throw new BizException("图片链接需以 http://、https:// 或 / 开头");
        }
        if (logo.length() > 500) {
            throw new BizException("图片链接不能超过 500 个字符");
        }

        // 库存：0~255（tinyint unsigned）
        Integer number = ParamUtil.intVal(body, "number");
        if (number == null || number < 0 || number > 255) {
            throw new BizException("库存需为 0~255 的整数");
        }

        // 品级：普通 / 英雄 / 王者 / 传说；没传（老客户端）时默认“英雄”，传了非法值直接提示
        String grade = ParamUtil.str(body, "grade");
        grade = grade == null ? "" : grade.trim();
        if (grade.isEmpty()) {
            grade = WeaponGrade.DEFAULT;
        } else if (!WeaponGrade.isValid(grade)) {
            throw new BizException("品级只能是普通、英雄、王者或传说");
        }

        return map("goodsname", goodsname, "qb", qb, "cfdian", cfdian,
                "zhekou", zhekou, "desc", desc, "logo", logo, "number", number, "grade", grade);
    }
}
