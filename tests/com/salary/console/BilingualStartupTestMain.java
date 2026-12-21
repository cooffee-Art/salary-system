package com.salary.console;

import com.salary.console.i18n.I18n;
import com.salary.console.service.AuthService;
import com.salary.console.ui.InputReader;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import java.util.Scanner;
import java.util.regex.Pattern;

import static com.salary.console.TestSupport.check;
import static com.salary.console.TestSupport.report;

/**
 * 启动语言选择界面测试（不需要数据库）。
 *
 * <p>用内存 AuthService 替换数据库登录，重定向 System.out 捕获真实输出；
 * 验证启动第一屏始终中英双语、非法输入循环重试、选择语言后的后续对话语言。</p>
 */
public final class BilingualStartupTestMain {

    private static final String INVALID =
            "Invalid input. Please enter 0, 1 or 2. / 输入无效，请输入 0、1 或 2。";

    /** 依次验证英文、中文两条启动路径；每个脚本用换行分隔的一次输入。 */
    public static void main(String[] args) {
        String english = run("abc\n9\n1\n0\n");
        check(english.contains("Employee Salary Management System"), "English title shown");
        check(english.contains("员工薪资管理系统"), "Chinese title shown");
        check(english.contains("1. English"), "English option shown");
        check(english.contains("2. 中文"), "Chinese option shown");
        check(english.contains("0. Exit / 退出"), "Exit option bilingual");
        check(english.contains("Please select / 请选择:"), "Bilingual prompt shown");
        check(occurrences(english, INVALID) == 2, "invalid input shown twice and re-prompted");
        check(english.contains("Language switched to English."), "English selected");
        check(english.contains("Thank you for using the system. Goodbye."), "following dialogue uses English");

        String chinese = run("2\n0\n");
        check(chinese.contains("Employee Salary Management System") && chinese.contains("员工薪资管理系统"),
                "startup is bilingual even when Chinese is selected");
        check(chinese.contains("语言已切换为中文。"), "Chinese selected");
        check(chinese.contains("感谢使用，再见。"), "following dialogue uses Chinese");

        report("Bilingual startup");
    }

    /** 统计 needle 在 text 中的非重叠出现次数。 */
    private static int occurrences(String text, String needle) {
        return text.split(Pattern.quote(needle), -1).length - 1;
    }

    /** 在指定输入脚本下运行 ConsoleApplication，并返回完整控制台输出。 */
    private static String run(String script) {
        PrintStream originalOut = System.out;
        Locale originalLocale = I18n.getLocale();
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (PrintStream capture = new PrintStream(buffer, true, StandardCharsets.UTF_8);
             Scanner scanner = new Scanner(script)) {
            System.setOut(capture);
            InputReader input = new InputReader(scanner);
            AuthService neverLogin = (username, password) -> Optional.empty();
            new ConsoleApplication(input, neverLogin).run();
        } finally {
            System.setOut(originalOut);
            I18n.setLocale(originalLocale);
        }
        return buffer.toString(StandardCharsets.UTF_8);
    }
}
