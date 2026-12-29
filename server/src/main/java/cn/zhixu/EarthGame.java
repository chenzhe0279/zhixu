package cn.zhixu;

import jakarta.validation.constraints.*;
import java.util.ArrayList;
import java.util.List;

/** A life is replayed from its starting traits and ordered choices, never from client-supplied scores. */
final class EarthGame {
    enum Home { 海边小镇, 山谷村落, 城市街区 }
    enum Talent { 好奇心, 运动天赋, 共情力, 想象力 }
    record Run(@NotBlank @Size(max=16) String name, @NotNull Home home, @NotNull Talent talent,
               @NotNull @Size(max=21) List<@NotNull @Min(0) @Max(2) Integer> choices) {}
    record Stats(int health, int knowledge, int bonds, int creativity, int funds) {}
    record Option(String label, Stats change, String locked) {}
    record Event(int age, String title, String story, List<Option> options) {}
    record Memory(int age, String title, String choice, Stats change) {}
    record Result(Run run, Stats stats, String career, Event event, List<Memory> memories,
                  String ending, String epilogue, List<String> achievements) {}

    private final Run run;
    private int health = 45, knowledge = 35, bonds = 35, creativity = 35, funds = 10;
    private String career = "尚未入职";
    private final List<Memory> memories = new ArrayList<>();

    private EarthGame(Run run) {
        this.run = run;
        switch (run.home()) {
            case 海边小镇 -> bonds += 8;
            case 山谷村落 -> health += 8;
            case 城市街区 -> knowledge += 8;
        }
        switch (run.talent()) {
            case 好奇心 -> knowledge += 12;
            case 运动天赋 -> health += 12;
            case 共情力 -> bonds += 12;
            case 想象力 -> creativity += 12;
        }
    }

    static Result play(Run run) { return new EarthGame(run).replay(); }

    private Stats stats() { return new Stats(health,knowledge,bonds,creativity,funds); }
    private static int clamp(int value) { return Math.max(0,Math.min(100,value)); }
    private int picked(int step) { return run.choices().get(step); }

    private Result replay() {
        var choices = run.choices();
        for (int i=0; i<choices.size(); i++) {
            Event event = event(i);
            var option = event.options().get(picked(i));
            if (option.locked()!=null) throw new BusinessException(400,option.locked());
            var change = option.change();
            health += change.health();
            knowledge += change.knowledge();
            bonds += change.bonds();
            creativity += change.creativity();
            funds += change.funds();
            memories.add(new Memory(event.age(),event.title(),option.label(),change));
            if (i==8) career = List.of("工程师","社区教师","插画师").get(picked(i));
            if (i==15 && picked(i)==1) career="独立店主";
            if (i==17) career="退休 · "+career;
        }
        if (choices.size()<21)
            return new Result(run,stats(),career,event(choices.size()),memories,null,null,List.of());
        return finish();
    }

    private Option option(String label,int h,int k,int b,int c,int f) {
        return option(label,h,k,b,c,f,null);
    }
    private Option option(String label,int h,int k,int b,int c,int f,String locked) {
        if (funds+f<0) locked="储蓄不足";
        return new Option(label,new Stats(clamp(health+h)-health,clamp(knowledge+k)-knowledge,
                clamp(bonds+b)-bonds,clamp(creativity+c)-creativity,f),locked);
    }
    private Event scene(int age,String title,String story,Option... options) {
        return new Event(age,title,story,List.of(options));
    }

    private Event event(int step) {
        return switch (step) {
            case 0 -> scene(0,"来到地球","你出生在"+run.home()+"。家人给你取名"+run.name()+"，床边放着三件小礼物。你伸手抓向哪一件？",
                    option("会响的布球",7,0,0,0,0),option("彩色图画书",0,5,0,4,0),option("柔软的布偶",0,0,8,0,0));
            case 1 -> scene(5,"风筝飞走了","山坡上，一只红风筝挂到了树梢。它的主人小满急得直跺脚。",
                    option("和小满一起找大人帮忙",0,0,10,0,0),option("用树枝做一只新风筝",0,3,0,8,0),option("沿着风筝线寻找落点",7,4,0,0,0));
            case 2 -> scene(8,"放学后的秘密基地",picked(1)==0?"小满带你去看一处树屋，想和你一起把它变成秘密基地。":"旧仓库里有一张空桌子，你可以把这里布置成自己的秘密基地。",
                    option("搭一个小小的图书馆",0,9,4,0,0),option("办一场玩具交换会",0,0,6,0,6),option("画一张藏宝地图",0,0,0,10,0));
            case 3 -> scene(12,"第一次登台","学校要办一场春日开放日，每人都能挑一件事来做。",
                    option("参加接力赛",10,0,3,0,0),option("展示自制的纸桥",0,7,0,5,0),option("和朋友一起演短剧",0,0,7,6,0));
            case 4 -> scene(15,"选一门社团课","课表上只剩下一个下午。三间教室里传来了不同的声音。",
                    option("加入机器人社",0,12,0,0,-3),option("加入校园广播站",0,0,9,4,0),option("加入绘画社",0,0,0,12,-2));
            case 5 -> scene(18,"毕业后的第一步","车站的电子屏亮了起来，你手里有三张通往不同地方的车票。",
                    option("去大学继续深造",-3,13,0,0,-6),option("去工作室做学徒",0,4,0,7,5),option("留在家乡参加社区项目",4,0,10,0,3));
            case 6 -> scene(20,"旧友的来信",picked(1)==0?"小满寄来一张老照片，红风筝刚好飞过树梢。信里约你回去看看。":"一位老同学在整理毕业相册，邀请你一同写下过去的故事。",
                    option("坐车回去见面",3,0,12,0,-4),option("画一张明信片寄回去",0,0,5,8,0),option("约好一起做线上项目",0,8,4,0,2));
            case 7 -> scene(22,"第一份作品集",switch(picked(4)){case 0->"当年社团里的机器人又动了起来，你决定把经历写进作品集。";case 1->"广播站还保留着你第一次主持的录音，你想用它做点新东西。";default->"绘画社的旧画册翻到了最后一页，你想把它变成一份作品。";},
                    option("做一个实用的小程序",0,9,0,4,3),option("策划一场社区展览",0,0,9,5,2),option("独立完成一本绘本",-2,0,0,14,0));
            case 8 -> scene(25,"三份工作邀请","作品集寄出去后，你收到了三份邀请。请选择你的第一份工作。",
                    option("加入研发团队，成为工程师",-4,10,0,0,16,knowledge<55?"智识达到 55 可选":null),
                    option("担任社区教师",0,5,10,0,10),
                    option("成为自由插画师",0,0,0,12,8,creativity<50?"创意达到 50 可选":null));
            case 9 -> scene(28,"城市里的第一个家","工作稳定下来，你想找一个能安心生活的地方。",
                    option("租下近郊的小院",9,0,0,4,-8),option("和朋友一起合租",0,0,9,0,5),option("住到工作地点附近",5,4,0,0,-5));
            case 10 -> scene(32,"忙碌的星期五","作为"+career+"，你刚完成一项大工程。下一周的日程已经快排满了。",
                    option("给自己放个长假",12,0,0,0,-5),option("带新人熟悉工作",0,4,9,0,4),option("争取一个新项目",-6,5,0,5,13));
            case 11 -> scene(35,"街角的招牌",picked(7)==1?"多年前一起策展的伙伴想把展览搬到街角的空铺子里。":"街角有一间空铺子，邻居们想把它改造成一个共享空间。",
                    option("出资开一间阅读室",0,5,10,0,-12),option("帮忙画一块招牌",0,0,6,7,0),option("利用周末办技能课",-3,9,3,0,6));
            case 12 -> scene(38,"留给自己的时间","你在抽屉里发现了小时候留下的"+List.of("借书卡","交换清单","藏宝地图").get(picked(2))+"。你想把这份兴趣捡起来。",
                    option("每周去图书馆",0,10,0,0,0),option("组织邻居一起做手工",0,0,5,8,-3),option("沿老路徒步旅行",9,0,0,0,-3));
            case 13 -> scene(42,"意料之外的邀约",bonds>=65?"多年好友想和你一起做一档记录城市故事的节目。":"社区电台公开招募新成员，你有机会参与一档记录城市故事的节目。",
                    option("采访不同职业的人",0,5,8,0,3),option("负责声音设计",0,0,0,10,4),option("按原计划休息",9,0,0,0,0));
            case 14 -> scene(46,"重新回到课堂","你收到一份夜校课程表。想学习一项一直没机会尝试的技能。",
                    option("学习建筑设计",-2,8,0,6,-5),option("学习种植和园艺",8,0,0,5,-2),option("和同学开办读书会",0,5,6,0,0));
            case 15 -> scene(50,"人生的下半场","一位老朋友准备转让一家小店。你可以继续做"+career+"，也可以试试另一个方向。",
                    option("留在原岗位带团队",0,5,5,0,12),option("接手小店，成为独立店主",0,0,8,7,-20),option("缩短工时，腾出周末",11,0,0,0,4));
            case 16 -> scene(55,"故乡的变化",run.home()+"的老街要改造了，大家正在收集关于这条街的记忆。",
                    option("整理一份口述史",0,6,6,0,0),option("画一张故乡地图",0,0,0,10,0),option("帮忙维护街心花园",8,0,4,0,0));
            case 17 -> scene(60,"退休的第一天","早上醒来，闹钟没有响。桌上放着同事们给你的告别卡片。",
                    option("开始一段慢旅行",9,0,0,4,-10),option("和旧同事定期聚会",0,0,10,0,-3),option("在家整理工作笔记",0,8,0,0,4));
            case 18 -> scene(67,"重逢",picked(6)==0?"那次回乡见面的老朋友又来找你了。这一次，你们约在湖边。":"你在湖边遇到了一位年轻人，正在尝试放飞一只红风筝。",
                    option("一起散步聊天",5,0,6,0,0),option("教对方做风筝",0,4,4,4,0),option("为这一幕画一幅画",0,0,0,8,0));
            case 19 -> scene(75,"一件想留下的东西","老屋里有一只木箱，里面装着许多回忆。你打算怎样安放它们？",
                    option("把故事写成一本书",0,8,0,5,0),option("邀请老朋友一起整理",0,0,10,0,0),option("把旧照片做成展览",0,0,3,9,-3));
            case 20 -> scene(82,"写给未来的信","你坐在湖边，手里还有一张空白的信纸。你最想把这封信写给谁？",
                    option("当年第一次出发的自己",6,0,0,0,0),option("一路同行的朋友",0,0,7,0,0),option("未来想读这封信的人",0,5,0,5,0));
            default -> throw new BusinessException(400,"人生已结束");
        };
    }

    private Result finish() {
        var badges = new ArrayList<String>();
        if (picked(1)==0 && picked(6)==0) badges.add("风筝之约");
        if (picked(15)==1) badges.add("街角店主");
        if (funds>=45) badges.add("积少成多");
        if (health>=75) badges.add("活力常在");
        if (knowledge>=75) badges.add("终身学习");
        if (bonds>=75) badges.add("朋友满座");
        if (creativity>=75) badges.add("灵感不息");
        String ending;
        if (Math.max(Math.max(health,knowledge),Math.max(bonds,creativity)) -
                Math.min(Math.min(health,knowledge),Math.min(bonds,creativity))<=12) ending="四季皆好";
        else if (bonds>=Math.max(health,Math.max(knowledge,creativity))) ending="人间知己";
        else if (creativity>=Math.max(health,knowledge)) ending="灵感收藏家";
        else if (knowledge>=health) ending="求知旅人";
        else ending="山海行者";
        String epilogue = run.name()+"从"+run.home()+"出发，曾担任"+career.substring(5)+"。"+
                (picked(1)==0?"你还记得小满和那只红风筝。":"你还记得小时候山坡上的那只红风筝。")+
                "最后，你把信写给了"+List.of("年少的自己","一路同行的朋友","未来的读者").get(picked(20))+"。";
        return new Result(run,stats(),career,null,memories,ending,epilogue,badges);
    }
}
