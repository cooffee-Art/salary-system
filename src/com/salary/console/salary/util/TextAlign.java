package com.salary.console.salary.util;

/**
 * 终端文本对齐工具。
 *
 * <p>Java 的 {@code String.length()} 按 char 计数，而中文/全角字符在终端中
 * 占两个字符宽度，直接用 {@code %-10s} 会导致表格错位。这里按"显示宽度"
 * 计算补空格，并统一提供左/右/居中对齐。</p>
 */
public final class TextAlign {

    private TextAlign() {
        // 工具类，禁止实例化
    }

    /** 计算字符串在等宽终端中的显示宽度（东亚宽字符按 2 计）。 */
    public static int displayWidth(String value) {
        if (value == null) {
            return 0;
        }
        int width = 0;
        for (int i = 0; i < value.length(); ) {
            int codePoint = value.codePointAt(i);
            width += isWide(codePoint) ? 2 : 1;
            i += Character.charCount(codePoint);
        }
        return width;
    }

    /** 左对齐：右侧补空格到指定显示宽度。 */
    public static String padRight(String value, int width) {
        String text = value == null ? "" : value;
        int padding = width - displayWidth(text);
        return padding <= 0 ? text : text + " ".repeat(padding);
    }

    /** 右对齐：左侧补空格到指定显示宽度。 */
    public static String padLeft(String value, int width) {
        String text = value == null ? "" : value;
        int padding = width - displayWidth(text);
        return padding <= 0 ? text : " ".repeat(padding) + text;
    }

    /** 居中对齐：两侧补空格到指定显示宽度（多余的一列放右侧）。 */
    public static String center(String value, int width) {
        String text = value == null ? "" : value;
        int padding = width - displayWidth(text);
        if (padding <= 0) {
            return text;
        }
        int left = padding / 2;
        int right = padding - left;
        return " ".repeat(left) + text + " ".repeat(right);
    }

    /** 判断是否为东亚宽字符（CJK、假名、韩文、全角符号等）。 */
    private static boolean isWide(int codePoint) {
        return (codePoint >= 0x1100 && codePoint <= 0x115F)
                || (codePoint >= 0x2E80 && codePoint <= 0xA4CF)
                || (codePoint >= 0xAC00 && codePoint <= 0xD7A3)
                || (codePoint >= 0xF900 && codePoint <= 0xFAFF)
                || (codePoint >= 0xFE30 && codePoint <= 0xFE6F)
                || (codePoint >= 0xFF00 && codePoint <= 0xFF60)
                || (codePoint >= 0xFFE0 && codePoint <= 0xFFE6)
                || (codePoint >= 0x20000 && codePoint <= 0x3FFFD);
    }
}
