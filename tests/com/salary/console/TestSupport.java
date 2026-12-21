package com.salary.console;

import com.salary.console.validation.ValidationException;

/**
 * 极简测试辅助（不依赖 JUnit）。
 *
 * <p>check 失败立即抛 AssertionError；fails 断言业务方法抛出指定
 * ValidationException key；report 打印套件通过数。各 TestMain 的 main 方法直接调用。</p>
 */
final class TestSupport {
    /** 当前测试进程累计断言数；每个 main 单独 JVM 启动，因此清零由进程负责。 */
    private static int checks;
    /** 断言 condition 为 true，否则用 description 报错。 */
    static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
        checks++;
    }
    /** 断言 action 抛出指定 key 的 ValidationException；否则报错。 */
    static void fails(String key, Runnable action) {
        try { action.run(); }
        catch (ValidationException exception) {
            check(key.equals(exception.key()), "Expected " + key + ", got " + exception.key());
            return;
        }
        throw new AssertionError("Expected " + key);
    }
    /** 打印套件名称和累计通过断言数。 */
    static void report(String suite) { System.out.println(suite + ": " + checks + " checks passed."); }
}
