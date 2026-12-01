package com.salary.console;

import com.salary.console.validation.ValidationException;

final class TestSupport {
    private static int checks;
    static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
        checks++;
    }
    static void fails(String key, Runnable action) {
        try { action.run(); }
        catch (ValidationException exception) {
            check(key.equals(exception.key()), "Expected " + key + ", got " + exception.key());
            return;
        }
        throw new AssertionError("Expected " + key);
    }
    static void report(String suite) { System.out.println(suite + ": " + checks + " checks passed."); }
}
