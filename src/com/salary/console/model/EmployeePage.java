package com.salary.console.model;

import java.util.List;

/**
 * 员工分页查询结果。
 *
 * @param records 当前页员工列表（构造时复制为不可变列表）
 * @param total 符合条件的总记录数
 * @param page 从 1 开始的当前页码
 * @param size 每页条数
 */
public record EmployeePage(List<Employee> records, long total, int page, int size) {
    /** 防御性复制，避免调用方之后修改原列表影响分页结果。 */
    public EmployeePage { records = List.copyOf(records); }

    /** 计算总页数；向上取整，至少返回 0（当 total=0 时 pages=0）。 */
    public long pages() { return (total + size - 1) / size; }
}
