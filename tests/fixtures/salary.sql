-- 测试专用薪资表夹具 / test-only payroll fixture.
-- 真正的集成测试使用 sql/init.sql 的最终四表结构；本文件仅保留给独立 DAO 单测引用，
-- 不参与 scripts/test-console.ps1 的数据库初始化，修改前请先确认测试是否仍在使用。
CREATE TABLE sys_salary (
    id INT AUTO_INCREMENT PRIMARY KEY,
    emp_id INT NOT NULL,
    salary_month VARCHAR(7) NOT NULL,
    base_pay DECIMAL(10,2) NOT NULL,
    bonus DECIMAL(10,2) DEFAULT 0,
    deduction DECIMAL(10,2) DEFAULT 0,
    actual_pay DECIMAL(10,2) NOT NULL,
    FOREIGN KEY (emp_id) REFERENCES sys_employee(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
