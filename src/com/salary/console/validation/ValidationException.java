package com.salary.console.validation;

/**
 * 业务校验异常。
 *
 * <p>只携带语言包 key 和格式化参数，不在业务层固定错误语言；
 * 由菜单层按当前 Locale 翻译成中文或英文。构造时复制参数数组，
 * 避免异常被捕获后参数又被外部修改。</p>
 *
 * <p>用法：{@code throw new ValidationException("validation.tooLong", "employee.name", 50);}</p>
 */
public final class ValidationException extends RuntimeException {
    private final String key;
    private final Object[] arguments;

    /** 构造异常；arguments 可变参数会被复制保存。 */
    public ValidationException(String key, Object... arguments) {
        super(key);
        this.key = key;
        this.arguments = arguments.clone();
    }

    /** 返回语言包 key；测试和 Service 的异常转换会用到。 */
    public String key() { return key; }
    /** 返回参数副本，防止调用方修改异常内部状态。 */
    public Object[] arguments() { return arguments.clone(); }
}
