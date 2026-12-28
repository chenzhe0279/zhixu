# 知序空间 1.2 · 学生管理、个人博客与摸鱼街机

从 [应用中心](http://127.0.0.1:18086/) 进入 [知序教务](http://127.0.0.1:18086/campus) 、[山页博客](http://127.0.0.1:18086/blog) 或 [摸鱼街机](http://127.0.0.1:18086/apps/arcade)。三个应用共享登录会话，都有返回首页的入口。旧教务书签如 `/#students` 会自动跳转至 `/campus#students`。

面向单校教务人员，提供学生、班级、学期课程、选课、成绩、账户与操作日志管理。界面使用 Vue 3、TypeScript，后端使用 Java 21、Spring Boot 3.5.14、Spring Security、Spring JDBC、MySQL 8、Flyway 和 Redis。浏览器与 API 同源，前端生产构建由 Maven 打进应用 JAR。

## 本机使用

- 访问 [应用中心](http://127.0.0.1:18086)，账号为 `admin`，首次密码在本机 `.local/admin.txt`。教务工作台的右上角可修改密码。该文件只保存初始值。
- 演示库由虚构姓名和示例邮箱生成。不要把真实个人信息放入演示环境。不要分享 `.local`，其中包含密码、日志、数据库、临时文件和本机构建缓存。
- 本机脚本默认使用本机已有的 MySQL 8.0.46、Redis 8.2.3、Maven 3.9.16 和 PATH 中的 Java 21、Node.js 24。可通过脚本参数 `-MysqlHome`、`-RedisHome`、`-Maven` 覆盖路径。
- 在项目根目录的 PowerShell 中执行以下命令。MySQL、Redis 和应用端口分别为 13386、16386、18086，仅监听回环地址。脚本对进程身份进行检查，停止后保留数据。

| 操作 | 命令 |
| --- | --- |
| 启动已有演示包 | `.\local.ps1 start` |
| 停止应用，保留数据库服务 | `.\local.ps1 stop-app` |
| 停止整套本地演示服务 | `.\local.ps1 stop` |
| 重新构建 | 先执行 `.\local.ps1 stop-app`，再执行 `.\local.ps1 build` 和 `.\local.ps1 start` |
| 后端集成测试 | `.\local.ps1 test` 使用独立的 zhixu_test 数据库 |
| 浏览器端到端测试 | 演示已启动、初始密码未修改、已安装依赖时执行 `.\local.ps1 browser-test`，默认用 Edge |
| 本地前端开发 | 在已启动应用的前提下，运行 `npm --prefix web run dev`，开发服务器把 /api 请求转发给本机应用 |

## 博客与写作

- 访客可以阅读已发布的文章，通过分类、标签和关键词筛选，按年份浏览归档。正文目录支持跳转，夜间模式保存在当前浏览器。
- [内容工作室](http://127.0.0.1:18086/blog/studio) 仅限指定站长。默认由管理员 `admin` 担任，其他管理员无法重设该账号的密码或更改其角色。站长可在站点设置中修改博客名称、署名、简介及关于页。
- 选择「写文章」，输入标题和分类，使用 Markdown 编写正文并预览，可添加摘要、标签和置顶标记。封面可从 6 幅本地插画中选择。编辑器支持文字、标题、引用、代码、链接、列表和表格。原始 HTML 按文本处理，正文中的外部图片不会加载。
- Ctrl + S 保存草稿。已发布文章的修改会显示为「待更新」，确认发布更新后才替换公开内容。撤回后保留草稿，公开链接返回 404。删除前需先撤回。
- 演示模式首次初始化会生成 7 篇虚构文章。升级时，Flyway 在原库中执行 `V2__blog.sql`。博客表保存编辑稿、公开快照和站点设置，教务迁移 V1 继续使用。示例仅在站点未初始化时建立。

## 摸鱼街机

- 星港快递支持左右方向键、A/D、鼠标或触屏。收集星星，每颗 10 分，避开陨石，挑战 60 秒。
- 记忆翻牌要找齐 8 对图案，完成时按配对次数结算分数。
- 数字合成用方向键、滑动或屏幕按钮移动方块。每次移动中每块最多合并一次，目标是 2048。
- 空格键开始或暂停，Esc 暂停。窗口失焦时自动暂停。游客成绩存入当前浏览器，登录后使用账号独立的最佳成绩。游戏通过 `/api/arcade/best` 读写个人最高分，Flyway V3 在 MySQL 创建 `arcade_best`。分数由浏览器计算，服务端校验范围并保留最大值。

## 接入新应用

在 `web/src/modules.ts` 的 `modules` 数组增加一个条目，填入唯一标识、显示名、描述、路径、封面、图标、颜色及访问方式。内部应用使用 `/apps/<id>`，以 `load` 动态加载 Vue 组件。Spring Boot 已将这类页面路由转发到前端。外部入口使用完整的 HTTPS 地址，省略 `load`。新增应用后重新构建。访问标记只控制入口展示，后端接口权限由 `SecurityConfig.java` 管理。

## 走一遍教务流程

1. 在班级管理录入专业、入学年、班级和辅导员。学生管理可建档或下载模板。CSV 采用 UTF-8，班级须为已有全名，学号列按文本填写。每批最多 500 人、1 MB。重复学号或字段不合格时整批取消。
2. 在课程管理创建课程，学期采用 `2026-2027-1` 格式。同学期课程代码唯一，容量上限 500。进入成绩单后可批量为在读学生选课。并发选课会锁定课程记录并核对余量。
3. 输入 0 至 100 分，最多一位小数。回车跳到下一人，Ctrl + S 保存。未评留空，清空既有成绩需确认并留下逐条日志。有成绩时禁止退课，仍有选课关系时禁止删除课程或学生。
4. Ctrl + K 按学号或姓名查找档案。已获学分按 60 分及以上累计，加权均分排除未评分课程。看板通过率按所有已评分选课人次计算，折线图对比所选学期及上一个有开课记录的学期，最多提供最近 12 个学期。
5. 账号权限支持新增、重设密码、调整角色和停用。管理员不可自行停用或降级。账号版本变化后，旧会话下次调用会被拒绝。

| 角色 | 范围 |
| --- | --- |
| 管理员 | 全校教务资料、联系方式、学生导入导出、成绩、账号和操作日志 |
| 教务员 | 全校教学数据查询、选退课、登分、成绩单导出，无联系方式 |
| 只读用户 | 全校教学数据查询，无联系方式和写入权限 |

仅给获准查看全校学籍和成绩的职员分配账号。只读不是学生个人账号。浏览器 CSV 导出前会记录申请，不能据此推断文件是否已经保存。

## 实现与运行

- `server/src/main/resources/db/migration` 保存 Flyway 迁移。历史迁移应保持不变，变更通过新版本 SQL 发布。
- `server/src/main/java/cn/zhixu` 包含接口、校验、事务、审计和统计。列表统一使用 page、size、q，修改与删除需提交 version，版本过期返回 409。
- `server/src/test` 包含权限、集成和并发测试。普通 Maven 打包会跳过需要真实服务的测试。通过上述 test 命令启用。浏览器测试在 `web/e2e`，只可对本机示例库运行，操作记录保留在审计日志中。
- 使用 MySQL 保存业务和审计数据。每次教务业务写入在同一事务中推进 registry_state.revision。看板按实例标识和版本缓存于 Redis，保留 5 分钟。连接失败时回退 MySQL，15 秒后尝试重新使用 Redis。数据库恢复后先更换缓存命名空间或清除该实例对应的统计缓存。
- `GET /api/session` 返回当前用户和站长标识。公开博客 API 位于 `/api/blog/posts`、`/api/blog/posts/{id}`、`/api/blog/catalog` 和 `/api/blog/profile`。写作接口在 `/api/blog/admin` 下。读取文章详情前先在 MySQL 检查是否存在公开版本，再按发布标识查询 Redis，缓存 10 分钟。撤回后旧缓存无法通过公开接口读到。
- `GET /api/csrf` 返回 token。写操作需同一会话 Cookie 和 X-CSRF-TOKEN 请求头。用表单提交 POST /api/login，登录后重新获取令牌。资源为 /api/students、/api/classes、/api/courses、/api/enrollments、/api/accounts、/api/audit、/api/overview。健康端点为 /actuator/health，Redis 故障不影响该端点的可用性判断。

## 正式部署前

正式实例单独准备空 MySQL 数据库和受保护 Redis，不使用演示脚本。运行 `java -jar server/target/zhixu-1.2.0.jar` 前通过部署环境注入配置。首次启动由 Flyway 建表、创建管理员。首次登录改密后移除引导密码。

| 配置 | 用途 |
| --- | --- |
| DB_HOST、DB_PORT、DB_NAME、DB_USER、DB_PASS | MySQL 地址、库名、专用账号密码。建库与迁移需具备对应权限 |
| DB_SSL | 根据服务器证书配置，正式环境建议 VERIFY_IDENTITY 并配置信任链 |
| REDIS_HOST、REDIS_PORT、REDIS_PASS | Redis 地址与独立密码，部署在受控内网 |
| ADMIN_PASSWORD | 仅首次建号所需，至少 12 字符、最多 72 字节 |
| BLOG_OWNER | 指定一个已启用的 ADMIN 用户名，默认 admin |
| DEMO_DATA | 正式实例保持 false |
| SERVER_ADDRESS、SERVER_PORT | 默认 127.0.0.1 和 18086 |
| SECURE_COOKIE | 正式环境保持 true，由 HTTPS 反向代理接入。仅本机 HTTP 演示可设为 false |

单实例会话和登录限流保存在应用内存中。上生产前需完成学校身份接入与数据授权确认、反向代理限流和真实客户端地址策略、HTTPS、密钥管理、备份与恢复演练、日志留存、监控告警、容量及安全验收。多实例部署还需规划共享会话或会话亲和性。现有版本未实现面向学生的自助门户、按教师或院系隔离、排课或考勤。

## 调研

本次升级参考了 [Homepage](https://github.com/gethomepage/homepage) 的应用目录和 [Halo](https://github.com/halo-dev/halo)、[OneBlog](https://github.com/zhangyd-c/OneBlog) 的博客管理流程。

教务开发前对照了 [StudentManageSystem](https://github.com/ruanjiancheng/StudentManageSystem) 的角色与成绩工作流，以及 [RuoYi-Vue](https://github.com/yangzongzhuan/RuoYi-Vue) 的后台权限组织。项目独立实现，没有引入这些仓库的业务源码。
