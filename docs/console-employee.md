# 控制台员工模块交接

## 功能与代码

基于控制台集成分支实现员工、部门交互及数据验证。Java SE 17+，使用 JDBC、PreparedStatement、事务和 MySQL Connector/J；运行及测试不依赖构建框架。

| 位置 | 职责 |
| --- | --- |
| src/com/salary/console/ui/EmployeeMenu.java | 员工菜单、完整修改、删除确认、分页、部门子菜单和语言切换 |
| service/EmployeeService.java | 员工校验、唯一性、部门存在性、事务及删除/离职 |
| service/DepartmentService.java | 部门增删改查、重名检查、关联员工保护 |
| dao/EmployeeDao.java、DepartmentDao.java | 参数化 SQL、结果映射、行锁、分页 |
| validation/Validator.java | 姓名/工号必填与长度、邮箱、手机号、用户名、密码复杂度、日期、ID |
| db/DatabaseManager.java、JdbcOperations.java | 连接关闭、提交/回滚、数据库错误转换 |
| resources/messages_zh.properties、messages_en.properties | 两种语言的菜单、提示、校验错误和状态 |

管理员主菜单选择 1 进入员工模块：1 查询、2 新增、3 修改、4 删除/离职、5 部门管理、6 语言切换、0 返回。部门菜单支持查询、新增、改名和删除。

## 数据约定

- emp_no 最大 20 字符、姓名最大 50 字符；工号、姓名、邮箱、手机号、部门均必填。
- 邮箱最大 100 字符，按 README 正则校验；手机号使用 `^1[3-9]\d{9}$`。
- 工号、邮箱、手机号分别唯一；更新保留自身值不误报重复；数据库唯一索引兜底并发冲突。
- 性别可为空，存储为 M/F；表格按当前语言显示。入职日期可为空，必须是有效 yyyy-MM-dd，不能晚于今天。
- 修改采用完整填写，空白可选字段清空旧值；状态必须是 0/1。
- 关键词对姓名、工号和部门名做 LIKE 搜索；可与部门 ID 使用 AND 组合。每页 10 条，支持上下页；业务接口将 page 限制为至少 1，size 限制在 1–100。
- 删除先锁住员工行：有薪资历史则 status=0；明确没有薪资历史才物理删除。薪资表尚未提供时保守转离职，不丢失员工资料。
- 部门名称唯一；有关联员工（包含离职员工）的部门由数据库外键阻止删除，并返回双语提示。
- 所有管理 Service 方法均检查管理员 Session，普通员工无法绕过菜单调用这些操作。
- 非法输入会给出提示并返回当前子菜单，数字输入重新提示；输入流结束时正常退出，避免无限循环。

## 本机运行

1. 使用 JDK 17+，推荐 21，确保 JAVA_HOME 正确。
2. 按 lib/README.md 下载 MySQL Connector/J 8.4.0 到 lib/，驱动 JAR 已忽略。
3. 在 MySQL 中执行 `sql/init.sql`，它会创建四张表、外键、索引和演示数据；不要对正式库执行。
4. 将 database.properties.example 复制为被忽略的 database-local.properties，填写 URL、账号、密码。
5. 在项目根目录运行：

```powershell
.\scripts\run-console.ps1 -DatabaseProperties database-local.properties
```

也可以设置 SALARY_DB_URL、SALARY_DB_USER、SALARY_DB_PASSWORD（兼容 DB_URL / DB_USER / DB_PASSWORD）；环境变量优先于配置文件。
默认值为 localhost:3306/salary_db、root、空密码，不把本机密码写入 Java 代码。

本机已准备 .local/console-db.properties，指向独立 3307 实例的 salary_console_db。启动命令：

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
.\scripts\run-console.ps1 -DatabaseProperties .local/console-db.properties
```

本机也可执行 `.\.local\start-console.ps1`，它会检查/启动独立 MySQL，使用 JDK 21 编译后进入控制台。

第一次进入员工管理后，先在部门子菜单新增部门，再新增员工。重启电脑需先启动本机独立 MySQL 实例。
登录已接入 `JdbcAuthService` 与 `sys_user`；数据库不可用时自动退回内存演示账号。

## 测试与结果

2026-11-26 在 JDK 21、`javac --release 17`、MySQL 8.0.44、Connector/J 8.4.0 上完成：

| 检查 | 结果 |
| --- | --- |
| javac 编译应用及测试 | 通过 |
| ValidatorTestMain | 365 条校验/语言包断言通过，包括中英文 key 一致、所有文案可读 |
| EmployeeJdbcTestMain | 50 条 JDBC 业务断言通过 |
| 真实进程控制台黑盒检查 | 21 条通过，覆盖菜单 CRUD、部门改名/删除保护、双语错误、取消删除、权限菜单、EOF 和跨进程持久化 |

校验及语言包测试不需要数据库：

```powershell
.\scripts\test-console.ps1
```

JDBC 回归必须创建一个全新的专用库，名称以 salary_console_test_ 开头，先导入 `sql/init.sql`，再创建本机测试连接文件并执行：

```powershell
.\scripts\test-console.ps1 -DatabaseProperties .local/console-test.properties
```

业务回归会写入数据，并在最后移除测试薪资表验证模块未就绪场景；每次完整回归使用新测试库。
代码会拒绝在没有 salary_console_test_ 前缀的库执行回归。不会修改旧 salary_db。

手动黑盒检查步骤：

1. 英文登录管理员，新增两个部门，再新增两位员工；退出程序并重启，确认查询仍有记录。
2. 搜索姓名/工号/部门，组合部门 ID，检查上一页/下一页与空结果。
3. 修改员工到另一部门，清空性别和日期，再查询确认持久化。
4. 用重复工号、邮箱、手机号及不存在部门新增/修改，确认失败且原数据不变。
5. 输入 bad-email、错误手机号、空姓名、未来日期和非法数字，确认提示正确且可继续操作。
6. 员工子菜单切换中英文，重复非法输入，确认字段名和错误提示一并切换。
7. 删除时先取消；随后分别验证有薪资转离职、无薪资删除、无薪资表转离职。
8. 删除有关联员工的部门，确认被拒绝；删除空部门应成功。
9. 普通员工登录只显示自身菜单；自动测试进一步验证其不能直接调用管理员业务方法。

## 与其他成员对接

- Charles：原来的 ConsoleApplication(InputReader, AuthService) 构造函数保持可用；Main 使用新三参数构造函数注入 EmployeeMenu。主菜单其他模块位置不变。
- Lucas：将员工 SQL 的 email、非空与唯一索引、M/F 性别值合入最终 sql/init.sql；约定 sys_salary.emp_id 外键。用户名唯一性及 JDBC 账号持久化属于账号模块，Validator.username/password 已可复用。
- Lucas：Session 已携带 `empId`（管理员为空，普通员工为 `sys_user.emp_id`）；“我的信息”现已接入 findOwnProfile(session)，“我的薪资”由薪资模块对接。新增边界测试及账号核对见 [自助查询交付](console-self-service.md)。
- Leo：薪资表按 sys_salary.emp_id 关联员工；有记录时删除转为离职，保留薪资查询所需数据。
- 员工异常只携带语言 key 和参数；调用方通过 I18n.get 翻译，业务层不硬编码用户提示。
- 个人分支 feature/console-refactor-employee，合并目标为 feature/console-refactor。
