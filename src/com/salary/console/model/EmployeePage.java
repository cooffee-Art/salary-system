package com.salary.console.model;

import java.util.List;

public record EmployeePage(List<Employee> records, long total, int page, int size) {
    public EmployeePage { records = List.copyOf(records); }
    public long pages() { return (total + size - 1) / size; }
}
