package com.salary.console.validation;

/** 只携带语言包 key / 参数，不在业务层固定错误语言。 */
public final class ValidationException extends RuntimeException {
    private final String key;
    private final Object[] arguments;

    public ValidationException(String key, Object... arguments) {
        super(key);
        this.key = key;
        this.arguments = arguments.clone();
    }

    public String key() { return key; }
    public Object[] arguments() { return arguments.clone(); }
}
