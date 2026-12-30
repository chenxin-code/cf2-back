package com.cf.common;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 武器品级常量与校验工具。
 *
 * <p>品级从低到高依次为：普通 &lt; 英雄 &lt; 王者 &lt; 传说。</p>
 * <p>需求里“剩下的武器品级都是英雄”，所以所有没配置品级、或者品级值无法识别的武器，
 * 统一按 {@link #DEFAULT}（英雄）兜底。</p>
 */
public final class WeaponGrade {

    /** 普通 */
    public static final String NORMAL = "普通";
    /** 英雄 */
    public static final String HERO = "英雄";
    /** 王者 */
    public static final String KING = "王者";
    /** 传说 */
    public static final String LEGEND = "传说";

    /** 默认品级：英雄 */
    public static final String DEFAULT = HERO;

    /** 全部合法品级（从低到高），用于后台表单校验和文档展示 */
    public static final List<String> ALL = Collections.unmodifiableList(
            Arrays.asList(NORMAL, HERO, KING, LEGEND));

    /** 校验用的集合 */
    private static final Set<String> VALID = new LinkedHashSet<String>(ALL);

    private WeaponGrade() {
    }

    /** 判断品级字符串是否是合法的四种品级之一（允许前后有空格） */
    public static boolean isValid(String grade) {
        return grade != null && VALID.contains(grade.trim());
    }

    /**
     * 把任意品级值整理成合法品级：空值或无法识别时返回默认的“英雄”。
     * 用于仓库展示、商城展示等不需要报错、只需要一个稳妥默认值的场景。
     */
    public static String normalize(String grade) {
        if (grade == null) {
            return DEFAULT;
        }
        String trimmed = grade.trim();
        return VALID.contains(trimmed) ? trimmed : DEFAULT;
    }
}
