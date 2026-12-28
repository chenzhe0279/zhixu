package cn.zhixu;

import java.time.LocalDate;
import java.util.List;

final class QuoteGenerator {
    record Quote(LocalDate day, String theme, String firstLine, String secondLine) {}
    private record Theme(String name, List<String> openings, List<String> endings) {}

    private static final List<Theme> THEMES = List.of(
        new Theme("dawn", List.of(
            "天刚亮，海面还很安静。", "清晨的风吹开了窗帘。", "第一束光照在了桌上。", "今天的日历翻到了新的一页。",
            "太阳正从海面升起。", "昨晚的计划还留在纸上。", "远处的天空已经泛白。", "新的一天刚刚开始。",
            "光从门缝里溜了进来。", "清晨的街道还很空。"
        ), List.of(
            "先做那件你一直想做的事。", "给自己十分钟，试着开始。", "把今天的第一步走出去。", "让一个小念头变成行动。",
            "从你最想尝试的地方开始。", "先把第一行写下来。", "给期待已久的事一个开头。", "今天也可以重新出发。",
            "先做一件让自己开心的小事。", "挑一件小事，认真做好它。"
        )),
        new Theme("trail", List.of(
            "山路转弯的时候，", "走得慢一点的时候，", "离山顶还很远的时候，", "走到半山腰的时候，",
            "脚步有些沉的时候，", "暂时看不到终点的时候，", "走过一段陡坡之后，", "下一段路还很长的时候，",
            "山间起雾的时候，", "偶尔想停一停的时候，"
        ), List.of(
            "回头看看你已经走过的路。", "先把脚下这一步走稳。", "给自己一点喘息的时间。", "记得抬头看看沿途的风景。",
            "把目标放在下一个路口。", "试试按自己的节奏走。", "别忘了，你已经走了很远。", "可以歇一会儿再出发。",
            "就走到前面那棵树下吧。", "听一听自己的脚步声。"
        )),
        new Theme("desk", List.of(
            "今天多读一页，", "今晚多写一行，", "再练习十分钟，", "把错题重新做一遍，",
            "把笔记整理一页，", "把草稿再改一遍，", "在书页上留个问题，", "给灵感画一张草图，",
            "把难题拆成几步，", "把新知识讲给自己听，"
        ), List.of(
            "明天就有了新的起点。", "让好奇心再往前走一点。", "把今天的努力留在纸上。", "就算完成了今天的小目标。",
            "给自己一个小小的肯定。", "让明天的自己少走一点弯路。", "就能看见一点点进步。", "让熟悉的事多一种可能。",
            "慢慢找到适合你的方法。", "给下一次尝试留个线索。"
        )),
        new Theme("sprout", List.of(
            "种子在土里悄悄扎根。", "幼苗每天都在长高。", "新叶要一点点舒展开来。", "春天从第一片嫩叶开始。",
            "小芽正努力探出头来。", "阳台上的花还没开。", "一颗种子也有自己的节奏。", "细小的根须正在向下生长。",
            "阳光落在了嫩绿的叶尖。", "一场小雨唤醒了窗边的绿意。"
        ), List.of(
            "给自己的成长留一点时间。", "允许自己慢慢来。", "今天的耐心也在积累。", "好好照顾正在努力的自己。",
            "留意那些微小的变化。", "给自己一点温柔的鼓励。", "按自己的节奏向前走。", "每一次练习都在悄悄积累。",
            "你也可以从小事开始改变。", "把期待交给时间，把行动留给今天。"
        ))
    );

    private QuoteGenerator() {}

    static Quote forDay(LocalDate day) {
        // 137 is coprime to 400, so all combinations appear before the first repeat.
        int index = Math.floorMod(day.toEpochDay() * 137 + 11, 400);
        var theme = THEMES.get(index % THEMES.size());
        int pair = index / THEMES.size();
        return new Quote(day, theme.name(), theme.openings().get(pair / 10), theme.endings().get(pair % 10));
    }
}
