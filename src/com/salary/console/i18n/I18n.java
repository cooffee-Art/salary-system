package com.salary.console.i18n;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/**
 * 全局双语入口。
 *
 * <p>语言包位于 resources/messages_zh.properties 和 messages_en.properties。
 * 所有面向用户的文本都必须通过 I18n.get(...) 获取，禁止在 Java 代码里硬编码中英文。</p>
 *
 * <p>用法：{@code I18n.get("menu.employee")}；切换语言：{@code I18n.setLocale(Locale.ENGLISH)}。
 * 这是全局静态状态，适合本项目的单线程控制台场景。</p>
 */
public final class I18n {

    /** 对应 resources/messages.properties 这一资源族（无语言后缀文件不要求存在）。 */
    private static final String BUNDLE_NAME = "messages";

    /** 当前界面语言；默认中文，启动界面会同时显示中英文。 */
    private static Locale locale = Locale.SIMPLIFIED_CHINESE;
    /** 当前 Locale 对应的 ResourceBundle 缓存；切换语言时重新加载。 */
    private static ResourceBundle bundle = load(locale);

    private I18n() {
    }

    /** 切换全局语言并立即重新加载语言包。 */
    public static void setLocale(Locale newLocale) {
        locale = newLocale;
        bundle = load(newLocale);
    }

    /** 返回当前语言，测试和界面分支判断使用。 */
    public static Locale getLocale() {
        return locale;
    }

    /** 是否为英文模式，供需要显示英文资源名称的分支使用。 */
    public static boolean isEnglish() {
        return "en".equalsIgnoreCase(locale.getLanguage());
    }

    /** 读取指定 key；缺失时返回 !key!，避免程序因单个文案缺失而崩溃。 */
    public static String get(String key) {
        try {
            return bundle.getString(key);
        } catch (MissingResourceException exception) {
            return "!" + key + "!";
        }
    }

    /** 读取带 {0}/{1} 占位符的文案，并用 MessageFormat 填充参数。 */
    public static String get(String key, Object... args) {
        if (args == null || args.length == 0) {
            return get(key);
        }
        return MessageFormat.format(get(key), args);
    }

    /** 加载指定 Locale 的资源包；语言文件整体缺失时回退英文。 */
    private static ResourceBundle load(Locale target) {
        try {
            return ResourceBundle.getBundle(BUNDLE_NAME, target);
        } catch (MissingResourceException exception) {
            return ResourceBundle.getBundle(BUNDLE_NAME, Locale.ENGLISH);
        }
    }
}
