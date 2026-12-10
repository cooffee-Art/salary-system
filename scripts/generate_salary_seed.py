# -*- coding: utf-8 -*-
"""
一次性生成 sql/init.sql 中的 sys_salary 种子数据（确定性、可复算）。

规则：
- 在职员工：从入职当月连续记录到 2026-12；
- 离职员工：从入职当月记录到离职当月；
- 基本工资：起始基数，每满一个自然年（次年 1 月）上调 4%，保留两位小数；
- 奖金：按月份序号在系数区间内循环，基数 * 系数，保留两位小数；
- 扣款：社保类固定金额（按员工配置）；
- 实发 = 基本工资 + 奖金 - 扣款。

运行：python scripts/generate_salary_seed.py
输出：sql/salary-seed-values.sql（VALUES 片段，供 init.sql 引用粘贴）
"""

from decimal import Decimal, ROUND_HALF_UP
from pathlib import Path

# (id, emp_no, name, hire_date, status, leave_date, base0, deduction)
EMPLOYEES = [
    (1,  "E001", "张伟", "2021-03-15", 1, None,      "8500.00", "200.00"),
    (2,  "E002", "李娜", "2020-07-01", 1, None,      "7800.00", "180.00"),
    (3,  "E003", "王强", "2022-05-09", 1, None,      "9000.00", "300.00"),
    (4,  "E004", "刘洋", "2021-11-20", 1, None,      "7200.00", "150.00"),
    (5,  "E005", "陈静", "2023-02-13", 1, None,      "7500.00", "200.00"),
    (6,  "E006", "杨帆", "2019-09-02", 1, None,      "6800.00", "160.00"),
    (7,  "E007", "赵敏", "2022-08-16", 1, None,      "7600.00", "180.00"),
    (8,  "E008", "孙浩", "2023-06-01", 1, None,      "8200.00", "250.00"),
    (9,  "E009", "周婷", "2024-01-08", 1, None,      "7000.00", "120.00"),
    (10, "E010", "吴磊", "2021-04-26", 1, None,      "7300.00", "150.00"),
    (11, "E011", "徐丽", "2022-12-05", 1, None,      "6900.00", "150.00"),
    (12, "E012", "马超", "2020-10-19", 0, "2024-06-30", "8000.00", "280.00"),
    (13, "E013", "韩雪", "2023-09-11", 1, None,      "7800.00", "180.00"),
]

END_MONTH_ACTIVE = "2026-12"
ANNUAL_RAISE = Decimal("1.04")
BONUS_FACTORS = [Decimal("0.08"), Decimal("0.10"), Decimal("0.06"), Decimal("0.12"),
                 Decimal("0.09"), Decimal("0.07"), Decimal("0.11"), Decimal("0.08")]
TWO = Decimal("0.01")


def q2(value: Decimal) -> str:
    return f"{value.quantize(TWO, rounding=ROUND_HALF_UP):.2f}"


def months_between(start: str, end: str):
    sy, sm = int(start[:4]), int(start[5:7])
    ey, em = int(end[:4]), int(end[5:7])
    year, month = sy, sm
    while (year, month) <= (ey, em):
        yield f"{year:04d}-{month:02d}"
        month += 1
        if month == 13:
            month, year = 1, year + 1


def build_rows():
    lines = []
    total = 0
    for emp_id, emp_no, name, hire, status, leave, base0, deduction in EMPLOYEES:
        start_month = hire[:7]
        end_month = (leave[:7] if leave else END_MONTH_ACTIVE)
        base = Decimal(base0)
        ded = Decimal(deduction)
        rows = []
        hire_year = int(hire[:4])
        for index, month in enumerate(months_between(start_month, end_month)):
            year = int(month[:4])
            # 每过一个完整自然年上调一次基本工资
            base = (Decimal(base0) * ANNUAL_RAISE ** (year - hire_year)).quantize(TWO, ROUND_HALF_UP)
            factor = BONUS_FACTORS[index % len(BONUS_FACTORS)]
            bonus = (base * factor).quantize(TWO, ROUND_HALF_UP)
            actual = base + bonus - ded
            rows.append(
                f"    ({emp_id}, '{month}', {q2(base)}, {q2(bonus)}, {q2(ded)}, {q2(actual)})"
            )
        label = "在职" if status == 1 else "离职"
        lines.append(f"    -- {emp_no} {name}（{label}，{start_month} 至 {end_month}，{len(rows)} 条）")
        lines.append(",\n".join(rows) + ",")
        total += len(rows)
    # 去掉最后一行末尾多余的逗号，由调用方补齐
    text = "\n".join(lines)
    text = text.rstrip().rstrip(",")
    return text, total


if __name__ == "__main__":
    block, total = build_rows()
    out = Path(__file__).resolve().parent.parent / "sql" / "salary-seed-values.sql"
    out.write_text(block + "\n", encoding="utf-8")
    print(f"seed rows: {total}")
    print(f"written: {out}")
