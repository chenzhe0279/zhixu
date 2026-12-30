# 知序空间 1.10

知序空间把学生管理、个人博客、网页游戏、待办打卡、星座塔罗、每日语录、人生 RPG、地球Online 和算法练习场放在同一个应用中心。前端用 Vue 3 和 TypeScript，后端用 Spring Boot、MySQL 和 Redis。构建完成后，一个 JAR 就能提供网页和 API。

1.10 版的[算法练习场](#算法练习场)支持 Python、Java、JavaScript 和 TypeScript。启动项目后，访客也能直接[打开题库](http://127.0.0.1:18086/apps/practice)练习。第一次使用可以从[第一题的双语言示例](#用-python-和-java-练习第一题)开始。

想体验游戏，可以直接打开 [地球Online](http://127.0.0.1:18086/apps/earth)。想管理自己的目标和习惯，登录后进入 [人生 RPG](http://127.0.0.1:18086/apps/rpg)。两个系统共用知序空间的账号，分别保存模拟人生和个人成长记录。

![知序空间应用中心，展示九个应用入口](docs/portal.png)

[快速启动](#快速启动) · [功能与权限](#功能与权限) · [教务操作示例](#教务操作示例) · [人生 RPG](#人生-rpg) · [地球Online](#地球online) · [算法练习场](#算法练习场) · [开发与测试](#开发与测试) · [接口与数据](#接口与数据) · [部署配置](#部署配置) · [常见问题](#常见问题)

## 快速启动

### Windows 本机演示

在 Windows PowerShell 5.1 或 PowerShell 7 中运行。下面的版本是本项目的本机验收环境。首次从源码构建需要能访问 npm 和 Maven 依赖仓库。

| 工具 | 验收版本 | 本机脚本如何查找 |
| --- | --- | --- |
| Java JDK | 21 | 读取 `JAVA_HOME`，未设置时查找 PATH 中的 `java.exe` |
| Node.js 与 npm | Node.js 24 | PATH 中的 `node.exe` 和 `npm.cmd` |
| Maven | 3.9.16 | 默认使用 `D:\soft\Maven\apache-maven-3.9.16\bin\mvn.cmd`，找不到时使用 PATH |
| MySQL | 8.0.46 | 默认安装目录 `D:\soft\Mysql\mysql-8.0.46-winx64` |
| Redis | 8.2.3 | 默认安装目录 `D:\soft\Redis\Redis-8.2.3-Windows-x64-cygwin-with-Service` |
| Microsoft Edge | 本机安装版 | 浏览器测试使用，可通过 `ZX_BROWSER` 指定可执行文件 |

从 GitHub 克隆后，在仓库根目录执行以下命令。已下载源码的用户可以从最后一行开始。

```powershell
git clone https://github.com/chenzhe0279/zhixu.git
cd zhixu
.\local.ps1 start
```

如果安装目录不同，可以用脚本参数指定。将下方路径替换成自己的安装位置，后续停止或重启服务时也使用相同参数。

```powershell
$tools = @{
  MysqlHome = 'D:\tools\mysql'
  RedisHome = 'D:\tools\redis'
  Maven = 'D:\tools\maven\bin\mvn.cmd'
}
.\local.ps1 start @tools
```

首次启动时，脚本会构建前端和后端、初始化本地数据库、启动 Redis，再由 Flyway 建表并载入虚构的教务与博客示例。后续启动会复用已有 JAR 和本地数据。

1. 打开 [应用中心](http://127.0.0.1:18086/)。
2. 进入「学生管理系统」，用账号 `admin` 登录。初始密码在项目目录的 `.local/admin.txt`，修改密码后请使用新密码。
3. 打开 [健康检查](http://127.0.0.1:18086/actuator/health)，确认应用状态为 `UP`。

本机演示服务仅监听 `127.0.0.1`。应用端口为 `18086`，MySQL 为 `13386`，Redis 为 `16386`。数据库、日志、密码和构建缓存都在 `.local/` 下，请勿公开该目录或在演示库中录入真实学生信息。

| 操作 | 命令 |
| --- | --- |
| 启动或恢复本机服务 | `.\local.ps1 start` |
| 只停止应用，保留 MySQL 和 Redis | `.\local.ps1 stop-app` |
| 停止整套演示服务并保留本地数据 | `.\local.ps1 stop` |
| 更新源码后重新构建 | 依次运行 `.\local.ps1 stop-app`、`.\local.ps1 build`、`.\local.ps1 start` |

## 功能与权限

入口路径以应用中心的地址为基准。旧教务书签如 `/#students` 会自动跳转到 `/campus#students`。

| 应用 | 入口 | 谁可以使用 | 主要功能 |
| --- | --- | --- | --- |
| 学生管理系统 | [`/campus`](http://127.0.0.1:18086/campus) | 已登录教务账号 | 学籍、班级、课程、选退课、成绩、操作日志 |
| 个人博客 | [`/blog`](http://127.0.0.1:18086/blog) | 访客阅读，站长写作 | Markdown 编辑、草稿、发布、分类、标签、归档 |
| 摸鱼街机 | [`/apps/arcade`](http://127.0.0.1:18086/apps/arcade) | 访客或登录用户 | 八款游戏、暂停续玩、个人最高分 |
| 待办与打卡 | [`/apps/planner`](http://127.0.0.1:18086/apps/planner) | 所有已登录账号 | 截止日期、优先级、每日事项、年度热力图 |
| 星月占卜 | [`/apps/fortune`](http://127.0.0.1:18086/apps/fortune) | 访客或登录用户 | 十二星座、每日塔罗、运势占比与宜忌 |
| 每日一笺 | [`/apps/quotes`](http://127.0.0.1:18086/apps/quotes) | 访客或登录用户 | 每日励志语录、五种画风、海报下载 |
| 人生 RPG | [`/apps/rpg`](http://127.0.0.1:18086/apps/rpg) | 所有已登录账号 | 角色成长、目标关卡、四象限任务、习惯与周复盘 |
| 地球Online | [`/apps/earth`](http://127.0.0.1:18086/apps/earth) | 访客或登录用户 | 单人模拟人生、剧情选择、多结局、存档 |
| 算法练习场 | [`/apps/practice`](http://127.0.0.1:18086/apps/practice) | 访客或登录用户 | 编程题、运行与提交、提示、题解、笔记 |

### 教务角色

| 角色 | 读取范围 | 操作权限 |
| --- | --- | --- |
| 管理员 `ADMIN` | 全校教务资料、学生联系方式、账号和日志 | 管理班级、学生、课程和账号，导入导出、选退课、登分 |
| 教务员 `STAFF` | 全校教学数据，隐藏联系电话和邮箱 | 选退课、登分、导出成绩单 |
| 只读用户 `VIEWER` | 全校教学数据，隐藏联系电话和邮箱 | 查询教务数据 |

三个角色都能管理个人待办、打卡和游戏最高分。教务账号只应分配给获准查询全校学籍和成绩的职员。当前版本面向单校教务，暂未提供学生自助门户、院系或教师级数据隔离、排课和考勤。

管理员可新增账号、重设密码、修改角色或停用账号。用户名创建后固定。本人通过「修改密码」更新密码，其他管理员无法编辑站长账号。账号版本变更后，旧会话在下次请求时失效。

## 教务操作示例

以下示例使用管理员账号，新建一个班级、导入两名学生并登记一门课的成绩。

1. **建班。** 在班级管理中新增「计科 2601 班」，填写专业「计算机科学与技术」、入学年 2026 和辅导员姓名。
2. **导入学生。** 在学生管理下载 CSV 模板，使用 UTF-8 编码。学号列设成文本，保留前导零。下面的班级名必须与第一步完全一致。
3. **建课。** 在课程管理新增「程序设计基础」，课程代码填写 `CS101`，学期填写 `2026-2027-1`，同一学期内课程代码唯一。选课容量为 1 至 500 人，学分为 0.1 至 99.9。
4. **选课与登分。** 打开课程成绩单，批量选择在读学生。按回车跳到下一人，按 Ctrl + S 保存。成绩为 0 至 100 分，最多一位小数。未评成绩留空。
5. **核对档案。** 按 Ctrl + K 搜索学号或姓名，查看选课、成绩和已获学分。

```csv
学号,姓名,性别,班级,学籍状态,联系电话,电子邮箱
20260101,林晓,女,计科 2601 班,在读,,
20260102,周远,男,计科 2601 班,在读,,
```

单次导入最多 500 人，文件不超过 1 MB。电话和邮箱可留空，学籍状态可选在读、休学、毕业或退学。学号重复、班级不存在或字段校验失败时，整批导入取消。

选课时服务端锁定课程记录并检查余量，防止并发超额。已有成绩的选课必须先清空成绩才能退课，清空需要确认并写入操作日志。学生或课程仍有关联选课时无法删除。

60 分及以上的课程计入已获学分，加权均分排除未评分课程。看板通过率以已有成绩的选课人次为分母，最多提供最近 12 个学期的分布。CSV 导出日志记录的是导出申请，文件是否保存成功由浏览器决定。

[教务看板](docs/home-1440.png) · [学生管理](docs/students.png) · [成绩单](docs/grades.png) · [手机布局](docs/home-375.png)

## 博客与写作

访客可以按分类、标签或关键词查找文章，按年份浏览归档。阅读页提供正文目录和夜间模式。演示库首次初始化时会生成 7 篇示例文章。

站长从 [内容工作室](http://127.0.0.1:18086/blog/studio) 进入写作页。默认站长为 `admin`，可通过 `BLOG_OWNER` 指定另一位已启用的管理员。

- 写作时可选择 6 幅本地封面，设置摘要、分类、标签和置顶。Markdown 支持标题、引用、代码、链接、列表和表格。原始 HTML 按文本显示，正文中的外部图片不会加载。
- 按 Ctrl + S 保存草稿。已发布文章修改后标记为「待更新」，读者继续看到之前的公开版本。再次发布后才更新公开内容。
- 撤回文章会保留草稿，原公开链接返回 404。删除文章前先撤回。站点名称、署名、简介和关于页在站点设置中修改。

[博客首页](docs/blog.png) · [阅读页](docs/reader.png) · [夜间模式](docs/reader-night.png) · [内容工作室](docs/studio.png)

## 摸鱼街机

游客最高分保存在当前浏览器，登录后使用账号独立的最高分。游戏在浏览器中计算分数，服务端校验范围并保留较高值。支持空格开始或暂停、Esc 暂停，窗口失焦时自动暂停。

| 游戏 | 操作与目标 |
| --- | --- |
| 星港快递 | 左右方向键、A/D、鼠标或触屏移动。60 秒内躲避陨石，每颗星星加 10 分 |
| 记忆翻牌 | 找齐 8 对图案，按配对次数结算 |
| 数字合成 | 方向键、滑动或屏幕按钮移动方块，目标是 2048。单次移动中每块最多合并一次 |
| 贪吃蛇 | 方向键、滑动或屏幕按钮转向，吃樱桃得分，碰墙或碰到身体结束 |
| 扫雷 | 9 × 9 棋盘，10 颗雷。首格及相邻格安全，右键、F 键或插旗模式标记地雷 |
| 叠高塔 | 点击或回车放置移动方块，重叠面积决定下一层宽度，连续精准对齐可获得额外分数 |
| 打砖块 | 左右键、鼠标或触屏移动挡板，三次机会击破全部 40 块砖 |
| 落块消行 | 方向键或屏幕按钮移动和旋转，回车直落。空心轮廓显示预计落点 |

[街机首页](docs/arcade.png) · [扫雷](docs/mines.png) · [叠高塔](docs/stack.png) · [打砖块](docs/breakout.png) · [落块消行](docs/blocks.png)

## 待办与打卡

- **一次性待办**可以设置优先级和截止日期，按今天、未完成、已完成或全部筛选。勾选后可在「已完成」中重新打开。
- **每日事项**可指定开始日期。点击圆形按钮打卡或撤销，归档保留历史记录。连续天数可跨年计算，当天尚未打卡时会保留截至昨天的连续天数。
- **年度热力图**每列代表一周，第一行为周日。四档蓝色依次表示当天打卡 1、2、3、4 项及以上。点击方格查看记录、补打或撤销。手机可横向滑动，键盘方向键可切换日期。

热力图只统计每日事项，日期按北京时间计算。同一事项每天最多记录一次。下图使用示例数据。

![待办与打卡的年度热力图](docs/planner.png)

[手机布局](docs/planner-mobile.png)

## 星月占卜

选择十二星座之一即可查看星座指数、关键词和当日宜忌，无需填写生日。首次打开显示白羊座。系统根据日期和星座，从 22 张大阿卡那中选出三张不同的牌，用户选择其中一张查看正位或逆位解读。

每个浏览器每天可为每个星座抽一次牌。最近 30 天的选择保存在当前浏览器。综合指数取学习、社交、灵感和活力四项分数的平均值，环图按四项分数的相对比例分配，合计 100%。运势和建议仅供娱乐。

[抽牌页](docs/fortune.png) · [运势占比](docs/fortune-result.png) · [手机布局](docs/fortune-mobile.png)

## 每日一笺

每天北京时间零点发布一条励志语录。若服务当时停机，首次访问时会补生成。通过日期旁的箭头可回看过去 30 天，选择卡通、漫画、风景、人文或人物风格后，可以复制文字或下载 1080 × 1350 像素的 PNG 海报。

语录由本地规则组合。启程、坚持、积累、成长四个主题各有十种开头和十种结尾，一个周期内的 400 条正文互不重复。每种风格有四幅底图，浏览器按主题选择画面，再叠加当天的文字和日期。底图会复用，运行时无需外部绘图服务或 API 密钥。

[桌面预览](docs/quotes.png) · [手机布局](docs/quotes-mobile.png) · [漫画海报](docs/quotes-comic.png) · [人物海报](docs/quotes-poster.png)

## 人生 RPG

登录后创建角色，填写人生愿景。可选择加入新手路线，自动创建「建立学习节奏」目标、第一周关卡、两项任务和一项习惯。多个角色的成长进度和周复盘各自独立。

- 例如，把「完成课程项目」设为目标，创建「做出原型」关卡，再添加「画页面草图」和「实现登录页」两项任务。全部完成后获得 40 XP，关卡显示通关。
- 把目标（Boss）拆成关卡，再给每关添加任务。点击地图中的关卡可筛选任务。关卡至少有一项任务且全部完成时通关，所有关卡通关后达成目标。
- 任务按重要性和紧急程度分成四个象限。完成一项任务获得 20 XP 和 2 点属性。习惯每天打卡获得 5 XP 和 1 点属性。角色从 1 级开始，每 100 XP 升一级。
- 健康提升体魄，学习提升智识，关系提升魅力，创造和娱乐提升创造，事业和生活提升意志，财富提升财商。
- 任务和习惯与「待办与打卡」共用记录。可以导入尚未关联角色的未完成待办或活跃习惯。已有打卡也计入经验。撤销完成或删除记录会扣回对应经验与属性。习惯归档后保留累计经验。
- 每周一开始新一轮 KISS 复盘，按保持、改进、停止、开始四项填写，可切换周次回看和修改。

[角色看板](docs/rpg.png) · [手机布局](docs/rpg-mobile.png) · [灵感来源](https://xhslink.com/o/2Lw0SQX9yoy)

## 地球Online

创建一位虚构角色，自选名字、出生地和天赋。从出生到 82 岁，依次经历童年、求学、成年和晚年四个阶段，完成 21 次选择。每个选项会显示对体力、智识、人缘、创意和储蓄的影响。某些职业需要满足属性条件，部分行动需要足够的储蓄。

- 早期选择会影响后续剧情。例如，5 岁时选择和小满一起找大人帮忙，8 岁时小满就会邀请你一起布置树屋。
- 「人生回忆」可以查看每次选择和属性变化。最后按属性分布获得五种结局之一，并根据经历解锁成就。
- 游客在当前浏览器保留最近 12 局。登录后使用独立的账号存档，每次选择自动保存。退出账号后可继续游客存档。开启新人生会保留旧存档，游客超过 12 局时会移除最早的存档。
- 后端根据角色设定和选择序列重算结果。更新账号存档时检查所属账号与历史选择，避免并发操作覆盖已有进度。

[创建角色](docs/earth.png) · [剧情选择](docs/earth-play.png) · [手机布局](docs/earth-mobile.png)

### 存档位置

| 内容 | 保存位置 | 换设备后如何继续 |
| --- | --- | --- |
| 人生 RPG 角色、任务、习惯和周复盘 | MySQL，按账号隔离 | 登录同一账号，切换到对应角色 |
| 地球Online 游客进度 | 当前浏览器的本地存储 | 在原浏览器和原站点地址打开「存档」 |
| 地球Online 登录进度 | MySQL，按账号隔离 | 登录同一账号，打开「存档」 |
| 游客街机最高分、塔罗抽牌记录和语录风格 | 当前浏览器的本地存储 | 使用原浏览器和原站点地址 |

## 算法练习场

打开 [算法练习场](http://127.0.0.1:18086/apps/practice)，从「题库」按专题、难度、收藏和通过状态筛选。首版有 16 道题、130 个用例，涵盖数组、哈希表、双指针、栈、二分查找、动态规划、滑动窗口、排序和图搜索。

1. 选择 Python、Java、JavaScript 或 TypeScript，在编辑器中填写 `solve` 并返回结果。Python 使用 `def solve(...)`，Java 保留 `public class Solution` 和题目提供的 `solve` 方法签名。每题各语言的草稿分开保存在浏览器。
2. 点击「运行」或按 Ctrl + Enter，执行选中的样例。自定义输入按参数顺序填写 JSON 数组。例如第一题可输入 `[[5, 2, 3], 5]`，正确输出为 `[1, 2]`。
3. 点击「提交」或按 Ctrl + Shift + Enter，执行整题测试。遇到错误时显示首个失败用例、实际输出和预期输出。Python 用 `print`，Java 用 `System.out.println`，JavaScript 和 TypeScript 用 `console.log` 查看调试信息。
4. 需要帮助时逐条展开提示，再查看思路、复杂度和参考代码。可保存笔记、收藏题目或载入历史提交。每题保留最近 20 次提交。

游客的记录保存在当前浏览器。登录后提交记录、已通过题目、笔记和收藏按账号保存。游客与账号进度独立。草稿只保存在当前浏览器。

四种语言均在浏览器的 Web Worker 内执行。JavaScript 与 TypeScript 使用 QuickJS，限制为 32 MiB 内存和 1.5 秒执行时间。TypeScript 先转译为 JavaScript，提供语法诊断。Python 由 Pyodide 运行，Java 由 TeaVM Javac 编译为 WebAssembly。首次运行需加载本地运行库，Java 编译还需额外时间。Python 和 Java 的测试执行时间上限为 2.5 秒，加载和编译另有 25 秒上限。题目与测试用例随前端发布，结果用于个人练习。服务器只保存登录用户上报的记录。

[练习页面](docs/practice-submit.png) · [Python 示例](docs/practice-python.png) · [Java 示例](docs/practice-java.png) · [题库](docs/practice-library.png) · [手机布局](docs/practice-mobile.png)

Python 运行库从 npm 安装的 `pyodide` 包复制，执行 `npm run dev` 或 `npm run build` 前会自动准备。Java 编译器及运行库随源码存放在 `web/public/practice-runtime/teavm`。运行时无需外部判题服务。Java 支持范围以 TeaVM 的类库为准。

### 用 Python 和 Java 练习第一题

在题库中选择「凑成目标值」，切换到要练习的语言，把对应代码粘贴到编辑器。平台会把输入数组中的两个值依次传给 `solve`。返回两个不同位置的下标，按从小到大排列，下标从 0 开始。无解时返回空数组。

**Python**

```python
def solve(nums, target):
    seen = {}
    for i, x in enumerate(nums):
        if target - x in seen:
            return [seen[target - x], i]
        seen[x] = i
    return []
```

**Java**

```java
import java.util.*;

public class Solution {
  public int[] solve(int[] nums, int target) {
    Map<Integer, Integer> seen = new HashMap<>();
    for (int i = 0; i < nums.length; i++) {
      int need = target - nums[i];
      if (seen.containsKey(need)) return new int[]{seen.get(need), i};
      seen.put(nums[i], i);
    }
    return new int[0];
  }
}
```

在「自定义输入」中逐条粘贴下表的 JSON，点击「运行」核对结果。两个版本都先查找差值，再记录当前下标，这样可以处理重复数字，也能避免把同一位置用两次。

| 自定义输入 | 预期输出 | 检查内容 |
| --- | --- | --- |
| `[[5, 2, 3], 5]` | `[1, 2]` | 取值 2 和 3，返回它们的位置 |
| `[[3, 3], 6]` | `[0, 1]` | 两个位置上的数字相同 |
| `[[3], 6]` | `[]` | 只有一个 3，无法配对 |
| `[[0, 8, -2], -2]` | `[0, 2]` | 包含零和负数 |

点击「提交」运行这道题的全部用例。切换语言后可以重复相同的步骤，比较两种写法。

## 开发与测试

### 项目结构

| 位置 | 内容 |
| --- | --- |
| [web/src](web/src) | Vue 页面、模块注册表、公共 API 客户端与样式 |
| [web/public](web/public) | 应用封面、博客插画和语录底图 |
| [server/src/main/java/cn/zhixu](server/src/main/java/cn/zhixu) | Spring Boot 接口、权限、业务校验、统计与缓存 |
| [application.yml](server/src/main/resources/application.yml) | 数据库、Redis、会话与服务配置 |
| [db/migration](server/src/main/resources/db/migration) | Flyway 数据库迁移 |
| [server/src/test](server/src/test) 和 [web/e2e](web/e2e) | 后端集成测试、并发测试和 Playwright 浏览器测试 |
| [docs](docs) | 界面截图和各版本验收记录 |

### 前端开发

先启动本机服务，再在另一个终端运行以下命令。Vite 会把 `/api` 请求代理到 `http://127.0.0.1:18086`。使用终端中显示的开发地址打开页面。

```powershell
npm.cmd --prefix web ci
npm.cmd --prefix web run dev
```

### 从源码构建 JAR

在项目根目录运行以下命令。先构建前端，Maven 才能把 `web/dist` 放入 JAR 的静态资源目录。Windows 上如果旧 JAR 正在运行，先执行 `.\local.ps1 stop-app`。

```shell
npm --prefix web ci
npm --prefix web run build
mvn -f server/pom.xml clean package
```

产物位于 `server/target/zhixu-1.10.0.jar`。直接运行 JAR 时，请先按[部署配置](#部署配置)准备服务和环境变量。

### 验证

```powershell
npm.cmd --prefix web run check
.\local.ps1 test
.\local.ps1 start
.\local.ps1 browser-test
```

- 后端集成测试通过 `ZX_INTEGRATION=true` 启用，使用本机的 `zhixu_test` 数据库。普通 Maven 打包会跳过这些依赖真实服务的测试。
- 浏览器测试要求已安装前端依赖、演示服务已启动、管理员仍使用本机初始密码。测试会操作示例数据并留下审计记录，请只在演示环境运行。
- 1.10 本机验收通过 56 项后端测试和 24 项浏览器测试。详细用例与构建校验值见[验收记录](docs/verification-1.10.txt)。

### 添加一个新应用

1. 在 `web/src` 下创建 Vue 页面，把封面放入 `web/public/covers`。
2. 在 [modules.ts](web/src/modules.ts) 的 `modules` 数组中注册唯一的 `id`、标题、描述、图标、颜色、路径、封面和访问级别。内部页面使用 `/apps/<id>`，通过 `load` 动态导入组件。外部链接使用完整 HTTPS 地址，省略 `load`。
3. 新增后端接口时，在 [SecurityConfig.java](server/src/main/java/cn/zhixu/SecurityConfig.java) 中配置访问权限。入口上的 `access` 只用于显示访问提示。
4. 若需新增数据表，添加下一版 Flyway 脚本。更新应用中心的浏览器测试并重新构建。

## 接口与数据

### 请求约定

公开接口可以直接读取。登录使用 `POST /api/login`，以表单提交 `username` 和 `password`。写请求需保留同一会话的 Cookie，并在 `X-CSRF-TOKEN` 请求头中传入 `GET /api/csrf` 返回的 `token`。登录后重新获取令牌。网页端的 [api.ts](web/src/api.ts) 已处理这些步骤。

```shell
curl http://127.0.0.1:18086/api/quotes/daily
curl http://127.0.0.1:18086/api/fortune/aries
curl "http://127.0.0.1:18086/api/blog/posts?page=1&size=9"
```

| 接口 | 用途 |
| --- | --- |
| `GET /api/session` | 查询当前用户和站长标识，访客的 `user` 为 `null` |
| `GET /api/me`、`PUT /api/password`、`POST /api/logout` | 登录用户信息、修改密码和退出 |
| `GET /api/overview` | 教务看板统计 |
| `/api/students`、`/api/classes`、`/api/courses` | 教务资源查询和维护，批量导入使用 `POST /api/students/import` |
| `/api/enrollments`、`PUT /api/enrollments/scores` | 选课、退课和批量成绩登记 |
| `GET /api/accounts`、`GET /api/audit` | 管理员查询账号和操作日志 |
| `GET /api/blog/posts`、`/api/blog/posts/{id}`、`/api/blog/catalog`、`/api/blog/profile` | 公开文章、目录和站点资料 |
| `/api/blog/admin/posts`、`/api/blog/admin/profile` | 站长编辑文章和站点资料 |
| `GET /api/arcade/best`、`PUT /api/arcade/best` | 读取或提交账号最高分 |
| `GET /api/planner?year=2026` | 当前账号的待办、每日事项及指定年份的打卡记录 |
| `/api/planner/tasks`、`/api/planner/habits` | 个人待办和每日事项管理 |
| `PUT /api/planner/habits/{id}/checks/{day}` | 传入 `{"done":true}` 打卡，传入 `{"done":false}` 撤销 |
| `GET /api/rpg/characters`、`GET /api/rpg/characters/{id}` | 当前账号的角色列表和角色看板 |
| `PUT /api/rpg/characters/{id}/reviews/{week}` | 按周一日期保存 KISS 复盘 |
| `POST /api/earth/play` | 根据角色设定与选择序列计算剧情和属性，游客也可使用 |
| `GET /api/earth/saves`、`POST /api/earth/saves` | 查询和创建账号存档 |
| `GET /api/earth/saves/{id}`、`PUT /api/earth/saves/{id}` | 读取存档或追加一次选择 |
| `GET /api/practice`、`PUT /api/practice/{id}` | 读取练习进度，更新收藏和笔记 |
| `GET /api/practice/{id}/submissions`、`POST /api/practice/{id}/submissions` | 查看和保存个人提交记录 |
| `GET /api/fortune/{sign}`、`GET /api/quotes/daily` | 每日运势与语录，支持 `day=YYYY-MM-DD` 查询过去 30 天 |
| `GET /actuator/health` | 应用健康状态，Redis 未纳入此检查 |

分页列表常用参数为 `page`、`size` 和 `q`，页码从 1 开始。带版本号的资源更新时需提交当前 `version`。遇到 409 时，先重新读取数据再编辑。常见错误包括 400 参数无效、401 需要登录、403 权限不足或令牌失效、404 资源不存在。

### 地球Online 请求示例

先在同一会话中读取 `GET /api/csrf`，将返回的 `token` 放入 `X-CSRF-TOKEN` 请求头。向 `POST /api/earth/play` 发送以下 JSON，保留会话 Cookie。

```json
{
  "name": "林小川",
  "home": "山谷村落",
  "talent": "想象力",
  "choices": [0, 0]
}
```

`choices` 中的 0、1、2 分别对应 A、B、C。空数组代表刚出生。示例会返回 8 岁的「放学后的秘密基地」，其中 `event` 是当前剧情，`stats` 是属性，`memories` 是已完成的选择。完成第 21 次选择后，`event` 为 `null`，`ending` 返回结局。该接口只计算结果，账号存档由 `/api/earth/saves` 管理。

### 数据库与缓存

MySQL 存储业务记录。Flyway 在应用启动时按顺序执行迁移。升级已有实例前先备份数据库，保留旧迁移文件，通过新版本 SQL 补充变更。

| 版本 | 数据变化 |
| --- | --- |
| V1 | 账号、学生、班级、课程、选课、审计日志和统计版本 |
| V2 | 博客设置、文章草稿与公开快照 |
| V3、V4 | 游戏最高分表，支持八款游戏 |
| V5 | 待办、每日事项及打卡记录 |
| V6 | 塔罗牌库与正逆位解读 |
| V7 | 按日期保存每日语录 |
| V8 | 人生 RPG 角色、目标、关卡、任务与习惯关联、周复盘 |
| V9 | 地球Online 账号存档与选择记录 |
| V10 | 算法练习进度、收藏、笔记和提交记录 |

教务看板按实例和数据版本缓存 5 分钟。文章详情缓存 10 分钟，读取前会在 MySQL 验证公开状态。每日运势缓存 12 小时，语录缓存 24 小时。Redis 不可用时可从 MySQL 读取或重新计算。恢复数据库后应清理对应实例的旧统计缓存。

## 部署配置

正式部署时，先创建独立的 MySQL 数据库和专用账号，准备受保护的 Redis。通过部署环境注入以下配置，再运行 `java -jar server/target/zhixu-1.10.0.jar`。首次启动由 Flyway 建表并创建 `admin`，首次登录改密后移除引导密码。

| 环境变量 | 默认值或要求 |
| --- | --- |
| `DB_HOST`、`DB_PORT`、`DB_NAME`、`DB_USER` | 默认 `127.0.0.1`、`3306`、`zhixu`、`zhixu` |
| `DB_PASS` | 必填，数据库账号需有迁移和业务读写权限 |
| `DB_SSL` | 默认 `PREFERRED`，正式环境建议使用 `VERIFY_IDENTITY` 并配置证书信任链 |
| `REDIS_HOST`、`REDIS_PORT`、`REDIS_PASS` | 默认 `127.0.0.1`、`6379`，密码必填 |
| `ADMIN_PASSWORD` | 首次建号必填，至少 12 个字符，UTF-8 编码不超过 72 字节 |
| `BLOG_OWNER` | 默认 `admin`，需指向已启用的管理员 |
| `DEMO_DATA` | 默认 `false`，正式环境保持关闭 |
| `SERVER_ADDRESS`、`SERVER_PORT` | 默认 `127.0.0.1` 和 `18086` |
| `SECURE_COOKIE` | 默认 `true`，通过 HTTPS 反向代理接入。本机 HTTP 演示脚本设为 `false` |

会话和登录限流保存在应用进程内，闲置会话超时为 30 分钟。多实例部署需规划会话共享或会话亲和性。使用真实学籍数据前，应完成学校数据授权、身份接入、HTTPS、访问控制、密钥管理、备份恢复演练和监控告警配置。

## 常见问题

| 现象 | 排查方法 |
| --- | --- |
| 找不到 MySQL、Redis 或 Maven | 检查安装目录，按[快速启动](#快速启动)传入脚本参数 |
| 端口被占用或应用未启动 | 检查本机端口 `18086`、`13386`、`16386`，查看 `.local/app.log`、`.local/mysql.log` 和 `.local/redis.log` |
| 修改前端源码后页面没有变化 | `start` 会复用已有 JAR，按顺序执行 `stop-app`、`build`、`start` |
| 修改密码后无法登录 | `.local/admin.txt` 只保存初始密码。改密后请使用新密码 |
| 登录成功后马上退出 | 检查是否使用 HTTPS，确认代理能保留会话 Cookie。本机演示使用固定的回环地址 |
| 博客修改后访客仍看到旧文章 | 在内容工作室重新发布，保存草稿只更新编辑版本 |
| 登录后找不到地球Online 游客存档 | 退出登录，使用原浏览器和原站点地址打开「存档」 |
| 语录或塔罗历史在另一台设备上不同 | 语录风格偏好和塔罗抽牌记录按浏览器保存，切换设备后需重新选择 |

## 项目参考

应用目录参考 [Homepage](https://github.com/gethomepage/homepage)，博客流程参考 [Halo](https://github.com/halo-dev/halo) 和 [OneBlog](https://github.com/zhangyd-c/OneBlog)。教务角色和成绩工作流参考 [StudentManageSystem](https://github.com/ruanjiancheng/StudentManageSystem) 与 [RuoYi-Vue](https://github.com/yangzongzhuan/RuoYi-Vue)。项目业务代码独立实现。
