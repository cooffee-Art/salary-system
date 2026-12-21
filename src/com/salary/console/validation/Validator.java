package com.salary.console.validation;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 员工、登录及账号模块复用的纯 Java 校验。
 *
 * <p>所有方法都是无状态静态方法，成功时返回规范化后的输入，失败时抛
 * {@link ValidationException}（只带 key/参数，语言由界面层决定）。</p>
 */
public final class Validator {
    private Validator() { }

    /**
     * 通用必填校验：去掉首尾空白后不能为空，按 Unicode code point 计算长度。
     *
     * @param fieldKey 字段名的语言包 key，用于错误提示
     * @return 规范化后的非空字符串
     */
    public static String required(String value, String fieldKey, int maxLength) {
        String normalized = value == null ? "" : value.strip();
        if (normalized.isEmpty()) throw new ValidationException("validation.fieldRequired", fieldKey);
        if (normalized.codePointCount(0, normalized.length()) > maxLength)
            throw new ValidationException("validation.tooLong", fieldKey, maxLength);
        return normalized;
    }

    /** 工号：必填，统一转大写后必须匹配 E + 3 位数字；小写 e 会自动规范化。 */
    public static String empNo(String value) {
        String normalized = required(value, "employee.empNo", 20).toUpperCase(Locale.ROOT);
        if (!normalized.matches("^E\\d{3}$")) {
            throw new ValidationException("validation.empNo.format");
        }
        return normalized;
    }

    /** 姓名：必填，只允许中文、英文字母、空格和间隔号。 */
    public static String name(String value) {
        String normalized = required(value, "employee.name", 50);
        if (!normalized.matches("^[\\u4e00-\\u9fa5a-zA-Z\\s·]+$")) {
            throw new ValidationException("validation.name.format");
        }
        return normalized;
    }

    /** 邮箱：必填，长度≤100，采用“本地名@域名”的基础格式校验。 */
    public static String email(String value) {
        String email = required(value, "employee.email", 100);
        if (!email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$"))
            throw new ValidationException("validation.email");
        return email;
    }

    /** 中国手机号：11 位，1 开头，第二位为 3-9。 */
    public static String phone(String value) {
        String phone = required(value, "employee.phone", 20);
        if (!phone.matches("^1[3-9]\\d{9}$")) throw new ValidationException("validation.phone");
        return phone;
    }

    /** 用户名：4-20 位字母、数字或下划线，供账号管理扩展使用。 */
    public static String username(String value) {
        String username = required(value, "login.username", 20);
        if (!username.matches("^[A-Za-z0-9_]{4,20}$")) throw new ValidationException("validation.username");
        return username;
    }

    /**
     * 密码强度：至少 8 位，同时包含大写、小写、数字、特殊字符，且不允许空白。
     * 注意：这里只做格式验证，真正存库前必须再经过 PasswordHasher 哈希。
     */
    public static void password(String value) {
        if (value == null || value.length() < 8 || value.chars().anyMatch(Character::isWhitespace)
                || !Pattern.compile("[A-Z]").matcher(value).find()
                || !Pattern.compile("[a-z]").matcher(value).find()
                || !Pattern.compile("[0-9]").matcher(value).find()
                || !Pattern.compile("[^A-Za-z0-9\\s]").matcher(value).find())
            throw new ValidationException("validation.password");
    }

    /** 解析正整数 ID；空值、负数、非数字都转成 validation.id。 */
    public static int positiveId(String value) {
        try {
            int id = Integer.parseInt(value);
            if (id > 0) return id;
        } catch (NumberFormatException ignored) { }
        throw new ValidationException("validation.id");
    }

    /**
     * 解析可选日期 yyyy-MM-dd（空值返回 null）；不接受未来日期。
     * 离职日期不早于入职日期的跨字段校验在 EmployeeService.validate 中完成。
     */
    public static LocalDate date(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            if (!value.matches("\\d{4}-\\d{2}-\\d{2}")) throw new DateTimeParseException("format", value, 0);
            LocalDate date = LocalDate.parse(value);
            if (date.isAfter(LocalDate.now())) throw new ValidationException("validation.futureDate");
            return date;
        } catch (DateTimeParseException exception) {
            throw new ValidationException("validation.date");
        }
    }
}
