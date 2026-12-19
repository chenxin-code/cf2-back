package com.cf.common;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 从请求参数 Map 里安全取值的工具方法。
 *
 * <p>前端 POST 过来的 JSON 会被 Spring 解析成 Map&lt;String, Object&gt;，
 * 但 get() 拿到的可能是 null，或者数字类型不确定（Integer/Long/Double），
 * 直接强转容易报错，所以统一用这里的方法取值。</p>
 */
public class ParamUtil {

    private ParamUtil() {
    }

    /** 取字符串；不存在时返回 null（不 trim，保持用户输入的原始内容） */
    public static String str(Map<String, Object> map, String key) {
        if (map == null) {
            return null;
        }
        Object v = map.get(key);
        return v == null ? null : String.valueOf(v);
    }

    /** 取整数；不存在或不是数字时返回 null */
    public static Integer intVal(Map<String, Object> map, String key) {
        if (map == null) {
            return null;
        }
        Object v = map.get(key);
        if (v == null) {
            return null;
        }
        if (v instanceof Number) {
            return ((Number) v).intValue();
        }
        try {
            return Integer.valueOf(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ---------------------------------------------------------------------
    // 下面两个方法专门给“GET 请求的查询参数（Map<String, String>）”用。
    // 后台的筛选列表接口参数很多，Controller 直接用 @RequestParam Map<String, String> params
    // 一次收下所有查询条件，再用 q() / qInt() 按键取值。
    // （Java 的泛型擦除导致不能和上面的 str(Map<String,Object>) 重载，所以另起名字）
    // ---------------------------------------------------------------------

    /** 从查询参数里取字符串（会去掉首尾空格）；不存在时返回 null */
    public static String q(Map<String, String> params, String key) {
        if (params == null) {
            return null;
        }
        String v = params.get(key);
        return v == null ? null : v.trim();
    }

    /** 从查询参数里取整数；不存在或不是数字时返回 null */
    public static Integer qInt(Map<String, String> params, String key) {
        String v = q(params, key);
        if (v == null || v.isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(v);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 字符串是否为 null 或空串（""） */
    public static boolean isEmpty(String s) {
        return s == null || s.isEmpty();
    }

    /** 字符串是否有实际内容（不是 null、也不是空串） */
    public static boolean hasText(String s) {
        return s != null && !s.isEmpty();
    }

    /**
     * 快速构造一个 Map，按 “键1, 值1, 键2, 值2, ...” 的顺序传入。
     * 例如：map("userid", 1, "username", "张三")
     * 返回 LinkedHashMap（保持插入顺序），方便拼 SQL 命名参数。
     */
    public static Map<String, Object> map(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            map.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return map;
    }

    /** 把 Object 安全地转成 Integer（数据库查出来的数字可能是 Integer/Long/BigDecimal 等） */
    public static Integer toInt(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        try {
            return Integer.valueOf(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 判断字符串是否全是空白字符（空格、制表符、换行等）。
     * 对应老 PHP 代码里的 ctype_space()，用来拦截“只输入空格”的情况。
     */
    public static boolean isSpaceOnly(String s) {
        if (s == null || s.isEmpty()) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            if (!Character.isWhitespace(s.charAt(i))) {
                return false;
            }
        }
        return true;
    }
}
