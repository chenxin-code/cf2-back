package com.cf.common;

/**
 * 敏感词（非法词汇）黑名单，规则和老项目保持一致。
 *
 * <p>老项目里有两份不同的黑名单：</p>
 * <ul>
 *   <li>注册 / 检查用户名时：命中任意一个词就禁止使用该用户名</li>
 *   <li>聊天发言时：命中任意一个词就用 "**" 替换掉（而不是禁止发送）</li>
 * </ul>
 */
public class BadWords {

    /** 用户名黑名单（来自老项目 LoginAction 的注册 / checkusername 校验） */
    private static final String[] USERNAME_BAD_WORDS = {
            "SB", "sb", "Sb", "sB", "傻", "日", "猪", "狗", "草", "操", "你妈", "你妹",
            "艹", "二", "死", "滚", "杀", "贱", "崽", "呆", "搞", "逼", "比", "窝囊",
            "白痴", "弱智", "蠢货", "骗", "烂", "垃圾", "差", "爱", "菊", "阴", "警察",
            "站长", "毒", "屎", "密码", "裸", "太监", "火葬场", "插", "基", "造人", "色情",
            "公安", "恋", "吹箫", "撸", "打飞机", "射", "硬", "自慰", "习近平", "毛泽东",
            "周恩来", "马化腾", "呵呵", "刷枪", "2货", "2B", "2b", "作者"
    };

    /** 聊天室发言黑名单（来自老项目聊天发送接口的过滤列表） */
    private static final String[] CHAT_BAD_WORDS = {
            "SB", "sb", "Sb", "sB", "傻", "日", "猪", "狗", "草", "操", "你妈", "你妹",
            "艹", "二", "死", "滚", "杀", "贱", "崽", "呆", "搞", "逼", "比", "窝囊",
            "白痴", "弱智", "蠢货", "骗", "烂", "垃圾", "差", "菊", "阴", "警察", "毒",
            "屎", "裸", "太监", "火葬场", "插", "基", "造人", "色情", "公安", "恋",
            "吹箫", "撸", "打飞机", "射", "硬", "自慰", "习近平", "毛泽东", "周恩来",
            "马化腾", "刷枪", "2货", "2B", "2b"
    };

    private BadWords() {
    }

    /** 用户名是否包含非法词汇 */
    public static boolean containsUsernameBadWord(String text) {
        if (text == null) {
            return false;
        }
        for (String word : USERNAME_BAD_WORDS) {
            if (text.contains(word)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 把聊天内容里出现的所有非法词汇替换成 "**"。
     * 例如 "你个SB" 会变成 "你个**"。
     */
    public static String filterChatMessage(String text) {
        String result = text;
        for (String word : CHAT_BAD_WORDS) {
            result = result.replace(word, "**");
        }
        return result;
    }
}
