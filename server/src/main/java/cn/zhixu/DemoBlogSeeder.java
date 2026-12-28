package cn.zhixu;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import static cn.zhixu.BlogService.*;

@Component
@ConditionalOnProperty(name = "zhixu.demo", havingValue = "true")
class DemoBlogSeeder implements ApplicationRunner {
    private final BlogService blog;
    private final JdbcTemplate jdbc;

    DemoBlogSeeder(BlogService blog, JdbcTemplate jdbc) {
        this.blog = blog;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // The profile version marks the one-time initialization, including upgrades from V1.
        int version = jdbc.queryForObject("SELECT version FROM blog_profile WHERE id=1 FOR UPDATE", Integer.class);
        if (version != 0 || jdbc.queryForObject("SELECT COUNT(*) FROM blog_posts", Long.class) > 0) return;
        blog.saveProfile(new BlogProfile("山页", "林知远", "写代码，也写路上的见闻。", """
                ## 你好，我是林知远

                小时候书桌前有一张地图。地图的边缘有座很小的山，我总想知道，山的那一边又是什么。

                白天和代码打交道，傍晚爱沿着河堤走路。这里放着一些做过的东西、读过的书，还有周末带回来的几段故事。

                ## 这里可以读到什么

                - **行走**，一条小路、一座灯塔、一张没舍得扔的票根。
                - **技术**，亲手试过的编程方法和踩过的坑。
                - **随笔**，书桌边那些值得留下的小事。
                """, 0), "system");

        entry(3, "ridge", "行走", "山谷里的最后一班渡船",
                "码头上的钟慢了七分钟。等船的那段时间里，夕阳从杉树梢移到湖面，我才知道，原来一天可以有两个黄昏。",
                List.of("山野", "旅行", "黄昏"), """
                到达湖边时，最后一班渡船还没来。

                售票亭的窗户半掩着。贴在玻璃上的时刻表被晒成很淡的蓝色，最后一行用圆珠笔改过三次。我把背包放在长凳上，数了数，码头上除了我，还有一只把鼻子搁在爪子上的黄狗。

                ## 慢了七分钟的钟

                手机显示五点十七分，墙上的钟指向五点十分。卖票的阿姨收拾着木头抽屉，听我问起时间，头也没抬地说，船还在对面的树后头呢。

                对岸长满了杉树，树与树之间有一条很窄的白线。起先我以为那是一条公路。过了一会儿，白线拐了个弯，一点一点朝我靠过来。

                > 从一条白线变成一艘船，花了整整一首歌的时间。

                ## 湖上有两个黄昏

                上船后我坐在靠窗的地方。夕阳正好被西边的山挡住，山坡上的小屋亮起了灯。船开到湖心，绕过一道伸进水里的山脊，太阳忽然又出现了。

                这一次船上的人都看见了。一位抱着菜篮的老人伸手挡了挡光，小朋友把脸贴上玻璃，船长把遮阳板朝下掰了一格。

                第一次日落时我正忙着买票，第二次我终于坐了下来。

                ## 票根的背面

                回家整理背包时，发现那张薄薄的票根还在夹层里。背面写着我在船上记下的一句话。

                **下次来，还是坐最后一班。**
                """);
        entry(7, "coast", "行走", "沿着海岸线，走到灯塔亮起",
                "一条只有三公里的沿海小路，我走了两个小时。慢下来的原因有很多，第一件是一块形状像鲸鱼的石头。",
                List.of("海边", "散步"), """
                栈道的起点有一家修自行车的铺子。师傅把车轮架在空中，转动时，辐条在墙上撒了一把碎光。

                ## 沿海的三公里

                第一个弯道可以看见整片海滩，退潮后露出一块灰蓝色的礁石，很像鲸鱼的背。浪花一次次没过它，远看好像真的在换气。

                第二个弯道有长椅。我坐在那里，把相机留在包里。海风吹得路旁的草都朝一个方向伏下去，只有一朵黄色的花在原地打转。

                ## 那一盏灯

                走到灯塔下时，海面开始起雾。灯先亮了一下，然后隐没，几秒后再次从雾里扫了出来。

                回程经过修车铺，车轮已经装好，门口那面墙上只剩一小块夕阳。
                """);
        entry(11, "night", "技术", "给自动保存加一道版本检查",
                "同时打开两个编辑窗口，旧页面的一次保存就可能覆盖新稿。用一条带版本条件的更新语句，给冲突留下处理的机会。",
                List.of("编程", "数据库"), """
                有一次我在两个窗口里打开同一份草稿。在左边改完结尾，又去右边修了标题。等我回去看，刚写完的结尾消失了。

                ## 让更新附带条件

                读取文章时，同时取出版本号。写入时把这个值带回去，更新只有在版本仍然一致时才会生效。

                ~~~sql
                UPDATE notes
                SET body = ?, version = version + 1
                WHERE id = ? AND version = ?
                ~~~

                这条语句把检查和修改放在了一起。更新一行表示保存成功，更新零行时需要重新核对记录是否存在、版本是否已经变化。

                ## 给人一个选择

                页面应该保留还没保存的文本，并允许作者看到最新版本。直接刷新会把冲突变成内容丢失。自动重试时也要小心，拿新版本号覆盖旧内容，等于绕过了刚加上的检查。

                ## 我会怎样测试

                1. 两个窗口读取版本 3。
                2. 窗口 A 提交，版本升到 4。
                3. 窗口 B 带版本 3 保存，预期得到冲突提示。
                4. 再次读取，确认 A 的内容还在。
                """);
        entry(18, "forest", "随笔", "清晨六点的林间笔记",
                "第一次试着把耳机留在家里。我在一公里的林道上，听见了四种不同的脚步声。",
                List.of("散步", "日常"), """
                清晨下了一点雨。进林子的时候，树上还在滴水，石板路的颜色比平时深一层。

                ## 四种脚步

                布鞋踩在湿叶上，有一点像揉皱的信纸。跑步的人穿过碎石路，一阵很整齐的沙沙声由远到近。小狗绕着主人转圈，爪子偶尔敲一下木板。最后一种声音来自我自己，钥匙跟着每一步碰在一起。

                在小桥上停下，四种声音都没了。等了一会儿，桥洞底下传来细细的流水声。

                回家的路上买了两个热包子。纸袋在手里响，跟落叶很像。
                """);
        entry(26, "city", "技术", "把搜索框里的旧响应留在过去",
                "输入很快，网络很慢。后发出的查询先返回时，怎样让搜索结果始终跟得上最后一次输入？",
                List.of("编程", "前端"), """
                搜索框有时会短暂地显示正确结果，然后突然退回上一次输入。把请求时间画在纸上，原因就很清楚了。

                ## 一张时间表

                | 输入 | 发出时间 | 到达时间 |
                | --- | --- | --- |
                | 山 | 0 ms | 600 ms |
                | 山谷 | 180 ms | 330 ms |

                第一次查询慢了半拍，却最后一次改动了页面。

                ## 只接收最新一份结果

                ~~~js
                let sequence = 0
                async function search(keyword) {
                  const mine = ++sequence
                  const items = await findPosts(keyword)
                  if (mine === sequence) render(items)
                }
                ~~~

                加载状态和错误提示也要遵守相同的判断。否则，前一个请求即使不再改动列表，也可能把新请求的加载提示提前关掉。
                """);
        entry(39, "campus", "随笔", "图书馆靠窗的第三张桌子",
                "那张桌子有一处浅浅的凹痕，刚好能卡住一支铅笔。很多年后我还记得它。",
                List.of("读书", "校园"), """
                大一时最喜欢的座位在图书馆二楼，靠窗第三张桌子。桌面有个很浅的凹痕，铅笔放上去就不会往地上滚。

                ## 一本借了三次的书

                第一次借来是为了交作业，照着目录找到那一章，看完就还了。第二次是因为朋友说序言写得有意思。第三次才终于从第一页读到最后一页。

                我在笔记本上写下三行问题。

                - 哪一段让我停了下来？
                - 有什么地方我不同意？
                - 明天可以试试哪件事？

                现在读书偶尔还会用这三个问题。至于那支铅笔，毕业时已经短得握不住了。
                """);
        entry(52, "ridge", "行走", "一张画满岔路的地图",
                "出门时只画了起点和终点，回到家，纸上多了旧桥、茶摊和一片正在开花的坡地。",
                List.of("旅行", "山野"), """
                我把地图折成四折塞在外套口袋里。一路上每遇见一个喜欢的地方，就把纸展开，添一个记号。

                ## 桥边的茶摊

                茶摊老板看我在纸上画了座桥，递来一支红笔，说这里还有条小路，绕过桥头就能看见花。

                那片坡地比想象中小得多，花开得很密。我在地图上画了个很大的圈，几乎把原来的终点盖住了。

                到家后，红笔也跟着回来了。下次再去，要记得把它还给老板。
                """);
    }

    private void entry(int days, String cover, String category, String title, String summary, List<String> tags, String content) {
        var saved = blog.create(new BlogForm(title, summary, content, category, tags, cover, days == 3, null), true, "system");
        var date = LocalDateTime.now(ZoneId.of("Asia/Shanghai")).minusDays(days).withHour(17).withMinute(20);
        jdbc.update("UPDATE blog_posts SET first_published_at=?,created_at=?,updated_at=? WHERE id=?", date, date, date, saved.id());
        jdbc.update("UPDATE blog_published SET published_at=?,updated_at=? WHERE id=?", date, date, saved.id());
    }
}
