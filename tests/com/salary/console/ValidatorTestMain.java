package com.salary.console;

import com.salary.console.i18n.I18n;
import com.salary.console.validation.Validator;
import java.time.LocalDate;
import java.util.Locale;
import java.util.ResourceBundle;
import static com.salary.console.TestSupport.*;

/**
 * 纯校验与本地化回归测试（不连接数据库）。
 *
 * <p>覆盖 required/email/phone/password/username/date/positiveId 的合法与非法输入，
 * 并逐 key 检查中英文资源包键集合一致、文案非空、I18n.get 不返回 !key!。</p>
 */
public final class ValidatorTestMain {
    /** 顺序执行各类断言；任何一项失败都会以 AssertionError 终止并返回非零退出码。 */
    public static void main(String[] args) {
        check(Validator.required(" Ming ", "employee.name", 50).equals("Ming"), "trim");
        fails("validation.fieldRequired", () -> Validator.required(" ", "employee.name", 50));
        fails("validation.tooLong", () -> Validator.required("x".repeat(51), "employee.name", 50));
        check(Validator.email(" ming@example.com ").equals("ming@example.com"), "email");
        for (String email : new String[]{"bad-email", "zhangsan@", "@example.com"})
            fails("validation.email", () -> Validator.email(email));
        fails("validation.fieldRequired", () -> Validator.email(""));
        check(Validator.phone("13800138000").equals("13800138000"), "phone");
        for (String phone : new String[]{"1380013800", "12800138000", "138001380000", "abcdefghijk"})
            fails("validation.phone", () -> Validator.phone(phone));
        fails("validation.fieldRequired", () -> Validator.phone(null));
        Validator.password("Admin@123"); check(true, "strong password");
        for (String password : new String[]{"123456", "abcdefgh", "abcdefgh1!", "ABCDEFG1!", "Abcdefgh!", "Abcdefg1", "Aa1! aa1"})
            fails("validation.password", () -> Validator.password(password));
        fails("validation.password", () -> Validator.password(null));
        check(Validator.username("user_123").equals("user_123"), "username");
        for (String name : new String[]{"abc", "bad-name"})
            fails("validation.username", () -> Validator.username(name));
        fails("validation.tooLong", () -> Validator.username("x".repeat(21)));
        check(Validator.date("2024-02-29").equals(LocalDate.of(2024, 2, 29)), "leap date");
        check(Validator.date("") == null, "optional date");
        for (String date : new String[]{"2024-02-30", "2023-02-29", "2024-1-01", "bad"})
            fails("validation.date", () -> Validator.date(date));
        fails("validation.futureDate", () -> Validator.date(LocalDate.now().plusDays(1).toString()));
        check(Validator.positiveId("1") == 1, "id");
        for (String id : new String[]{"0", "-1", "abc", "999999999999999999"})
            fails("validation.id", () -> Validator.positiveId(id));
        // 语言包：中英文 key 必须完全相同，每条文案不能为空白，且可通过 I18n 正常读取。
        ResourceBundle en = ResourceBundle.getBundle("messages", Locale.ENGLISH);
        ResourceBundle zh = ResourceBundle.getBundle("messages", Locale.SIMPLIFIED_CHINESE);
        check(en.keySet().equals(zh.keySet()), "bilingual keys match");
        for (String key : en.keySet()) {
            check(!en.getString(key).isBlank() && !zh.getString(key).isBlank(), "nonblank " + key);
            I18n.setLocale(Locale.ENGLISH); check(!I18n.get(key).startsWith("!"), "English " + key);
            I18n.setLocale(Locale.SIMPLIFIED_CHINESE); check(!I18n.get(key).startsWith("!"), "Chinese " + key);
        }
        I18n.setLocale(Locale.ENGLISH);
        check(I18n.get("employee.created", 1).contains("1"), "message parameters");
        report("Validator and localization");
    }
}
