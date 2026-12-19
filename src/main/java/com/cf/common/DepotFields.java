package com.cf.common;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * cf2_depot（游戏仓库）表里所有“道具数量列”的白名单。
 *
 * <p>仓库表的设计是“一个道具一列”：huoqilin 列存火麒麟数量，sishen 列存死神数量……
 * 所以更新某个道具时，SQL 里需要把列名拼进去，例如：</p>
 * <pre>
 *   UPDATE cf2_depot SET huoqilin = huoqilin + 1, count = count + 1 WHERE userid = ?
 * </pre>
 *
 * <p>因为 SQL 的列名不能用 ? 占位符传参，只能拼字符串。
 * 为了防止有人伪造参数造成 SQL 注入，所有来自前端/数据库的列名
 * 必须先在这个白名单里查一下，合法才允许拼进 SQL。</p>
 */
public class DepotFields {

    /** 允许动态拼接的道具列名（与数据库 cf2_depot 表的列完全一致） */
    private static final Set<String> COLUMNS = new HashSet<String>(Arrays.asList(
            "shenpanzhe", "ling", "fuchouzhe", "huoqilin", "qilin", "wuying", "heiwushi",
            "wangzhezhixin", "leishen", "heilong", "heiqishi", "sishen", "qianbian",
            "meiguijingling", "wangzhezhipo", "jinniuzuo", "tianxiezuo", "anjin94", "anjing11",
            "huangjinsl", "tianlong", "huimie", "jiguang", "wangzhezhili", "wangzhezhinu",
            "lielong", "zhengfuzhe", "panlong", "canglei", "xiuluo", "wangzhezhihun",
            "tianchengzuo", "tulong", "longxiao", "qingtian", "qilinci", "longlin",
            "anjinyingzhua", "jinzhuan", "huangjinjinggun", "ganjiangmoye", "wuweizhimao",
            "shenhaijuqian", "qinggang", "shenglizhiguang"
    ));

    private DepotFields() {
    }

    /** 判断某个字段是不是合法的道具列名 */
    public static boolean isWeaponColumn(String column) {
        return column != null && COLUMNS.contains(column);
    }

    /**
     * 校验列名，不合法就抛业务异常。
     * 所有要拼进 SQL 的列名，拼之前都必须调用它。
     */
    public static String requireColumn(String column) {
        if (!isWeaponColumn(column)) {
            throw new BizException("非法操作");
        }
        return column;
    }
}
