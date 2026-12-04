package com.salary.console.model;

/**
 * 登录后的会话信息。只保存展示、权限判断与本人数据查询需要的字段，不保存密码。
 *
 * @param empId 绑定的员工 ID；管理员不归属具体员工，为 {@code null}
 */
public record Session(String username, Role role, Integer empId) {
}
