package com.salary.console.model;

/**
 * 部门展示模型，对应 sys_department 的 id 与 dept_name。
 * 这里使用 Java record，字段不可变，适合作为查询结果传递。
 */
public record Department(int id, String deptName) { }
