package com.salary.console.model;

import java.time.LocalDate;

/**
 * 员工档案。
 *
 * <p>{@code deptName} 为连表展示字段，不参与写入；新增时 id 使用 0。
 * {@code leaveDate} 为离职日期，在职员工为 {@code null}。</p>
 */
public record Employee(int id, String empNo, String name, String gender, String email,
                       String phone, int deptId, LocalDate hireDate, LocalDate leaveDate,
                       int status, String deptName) { }
