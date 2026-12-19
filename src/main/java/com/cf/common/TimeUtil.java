package com.cf.common;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * 时间相关的小工具。
 *
 * <p>数据库里的所有时间字段都是 int 类型，存的是“Unix 时间戳”：
 * 从 1970-01-01 00:00:00 UTC 到现在的秒数（比如 1700000000）。
 * 老项目是这么存的，新项目不改表结构，所以继续沿用秒级时间戳。</p>
 */
public class TimeUtil {

    private TimeUtil() {
    }

    /** 当前时间的时间戳（秒） */
    public static int now() {
        return (int) (System.currentTimeMillis() / 1000L);
    }

    /**
     * 把 “yyyy-MM-dd” 格式的日期字符串解析成时间戳（秒）。
     *
     * @param day      日期字符串，例如 "2026-12-19"
     * @param endOfDay true 取当天 23:59:59；false 取当天 00:00:00
     * @return 时间戳；解析失败返回 null
     */
    public static Integer parseDay(String day, boolean endOfDay) {
        if (!ParamUtil.hasText(day)) {
            return null;
        }
        String text = day.trim();
        // 前端日期控件如果带了时间部分，只取日期那一段
        if (text.length() > 10) {
            text = text.substring(0, 10);
        }
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd");
        // 关闭宽松模式，避免 "2026-13-45" 这种非法日期被自动换算
        fmt.setLenient(false);
        try {
            Date date = fmt.parse(text);
            long millis = date.getTime();
            if (endOfDay) {
                millis += (24L * 60 * 60 * 1000 - 1000); // 加上 23:59:59
            }
            return (int) (millis / 1000L);
        } catch (ParseException e) {
            return null;
        }
    }
}
