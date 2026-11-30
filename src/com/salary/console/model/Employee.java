package com.salary.console.model;

import java.time.LocalDate;

/** deptName 为连表展示字段，不参与写入。新增时 id 使用 0。 */
public record Employee(int id, String empNo, String name, String gender, String email,
                       String phone, int deptId, LocalDate hireDate, int status, String deptName) { }
