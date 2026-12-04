# Ming 下一阶段交付：我的信息与员工边界验证

## 完成范围

对应 2026-12-01 任务清单 §3.4：普通员工“我的信息”、员工模块边界测试、与 Lucas 核对账号员工绑定。薪资入库、部门报表及“我的薪资”已由 Leo / Lucas 在主分支完成。

本分支 feature/console-self-service 基于 Lucas 的 feature/console-session-emp 提交 58a7f1a，包含其 PR #12 的会话绑定依赖；合并目标为 feature/console-refactor，建议先合并 PR #12。没有直接合并共享分支或 main。

## 实现

- EmployeeService.findOwnProfile(Session)：仅使用 session.empId 查询，不接受外部员工 ID，不复用/放开管理员 find 权限。
- EmployeeMenu.showMyProfile：复用字段展示与双语异常处理，仅展示资料，不提供编辑、删除或任意员工查询入口。
- ConsoleApplication：将普通员工“我的信息”占位动作替换为实际查询；管理员菜单与原管理 Service 权限不变。
- 缺少/非法员工绑定与绑定记录不存在分别返回 profile.unbound / profile.notFound，中文和英文提示均已补齐。
- 超长、空值、重复数据均验证新增/修改失败后员工数量或原记录不变；离职员工编辑后仍保持 status=0。

## 账号绑定核对

基于最新 sql/init.sql，在真实 JDBC 登录后核对：

| 账号 | Session.empId | 本人记录 |
| --- | --- | --- |
| admin | null | 不绑定员工，管理员原有功能正常 |
| employee | 2 | E002 李娜 |
| zhangwei | 1 | E001 张伟 |
| machao | 12 | E012 马超，显示离职状态 |

## 验证结果（2026-12-03）

环境：JDK 21，javac --release 17，MySQL 8.0.44，Connector/J 8.4.0。

| 验证 | 结果 |
| --- | --- |
| ValidatorTestMain | 449 条通过；原 443 条加两个双语提示 key 的检查 |
| EmployeeSelfServiceTestMain | 新增 82 条全部通过 |
| EmployeeJdbcTestMain | 原 50 条通过，管理员 CRUD / 分页 / 唯一约束 / 删除保护未回归 |
| SelfCheck | Lucas 会话绑定版本的 71 项通过，失败 0 |
| 独立 Main 进程冒烟 | employee 英文、zhangwei 中文、machao 离职资料均仅显示本人；admin 员工管理可进入 |

82 条包含：真实登录绑定、多账号隔离、匿名/非法角色、未绑定/失效绑定、管理员功能、超长工号/姓名/邮箱及精确长度上限、空姓名/邮箱/手机号/部门、不存在部门、重复邮箱/手机号、失败不写入、离职编辑、双语输出、菜单内无任意员工 ID 输入、注销切换账号、语言切换、控制台空部门/超长输入和临时记录清理。

## 复现方式

1. 下载 JDBC 驱动到 lib/，使用 JDK 17+。
2. 使用专用库，名称必须以 salary_console_test_ 开头。复制 sql/init.sql 后，将副本中 CREATE DATABASE / USE 的 `salary_db` 同时改成该测试库名，再执行副本。原脚本含 USE，不可仅在客户端选择测试库后直接运行原脚本。
3. 本机 properties 填写测试库 URL、用户名和密码，例如 .local/self-test.properties。该目录被 Git 忽略。
4. 在项目根目录运行：

```powershell
.\scripts\test-self-service.ps1 -DatabaseProperties .local/self-test.properties
```

新测试读取初始化的 4 个示例账号，不修改其绑定；创建的临时员工在 finally 中按主键清理，结束后仍为 13 员工。可以在同一份完整初始化数据上重复运行。

原 EmployeeJdbcTestMain 会清空演示用户/员工并在末尾移除薪资表，必须使用另一份独立测试库；SelfCheck 也应运行在保留初始数据的测试库。此次三组数据库测试各自使用独立新建库，测试后清理专用库，未初始化/修改原 salary_db。

## 手动演示

1. 使用配置好的 JDBC 数据库启动 com.salary.console.Main。
2. employee / User@123 登录，选“我的信息”，只能显示 E002，不出现员工管理入口。
3. 注销后以 zhangwei / Employee@1 登录，同样操作仅显示 E001。
4. 切换中文/英文重复查询，字段、状态、表头和提示随之切换。
5. machao / Employee@1 登录显示本人离职资料。
6. admin / Admin@123 登录，员工/部门管理、查询和修改继续可用。

更新的测试记录见 docs/test/console-test-cases.md 与 docs/test/console-test-report.md 末尾。
