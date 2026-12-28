package cn.zhixu;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/fortune")
class FortuneController {
    private final JdbcTemplate db;
    private final StringRedisTemplate redis;
    private final ObjectMapper json;

    FortuneController(JdbcTemplate db, StringRedisTemplate redis, ObjectMapper json) {
        this.db = db;
        this.redis = redis;
        this.json = json;
    }

    enum Sign {
        aries("行动", "给一个想法设定十分钟的尝试时间", "没听完对方的话就抢着回答"),
        taurus("积累", "按自己的节奏完成一项基础练习", "因为熟悉就跳过检查"),
        gemini("交流", "用自己的话讲一遍刚学到的知识", "同时聊太多话题"),
        cancer("关心", "给一位许久没见的朋友发条问候", "把别人的烦恼全揽在自己身上"),
        leo("表达", "分享一件自己满意的作品", "用掌声衡量自己的进步"),
        virgo("细节", "把零散的资料按主题归类", "在小细节上反复修改"),
        libra("平衡", "和同伴一起商量分工", "为了避免分歧而忽略自己的想法"),
        scorpio("专注", "挑一个感兴趣的问题深入研究", "对含糊的信息反复猜测"),
        sagittarius("探索", "读一篇平时很少接触的文章", "还没收尾就开始下一个计划"),
        capricorn("规划", "把一周目标拆成几个小步骤", "因为计划有变化而过度自责"),
        aquarius("创新", "给熟悉的问题想一个新解法", "还没试过就否定别人的提议"),
        pisces("想象", "用文字或图画记录一个灵感", "只顾想象而忘记动手");

        final String theme, action, caution;
        Sign(String theme, String action, String caution) {
            this.theme = theme;
            this.action = action;
            this.caution = caution;
        }
    }

    record Card(int id, String title, String upright, String reversed, String actionHint, String caution) {}
    record Prompt(String message, String action, String caution) {}
    record Draw(int id, String title, boolean reversed, String reading, String action, String caution,
                int index, List<Integer> scores) {}
    record Forecast(LocalDate day, Sign sign, String theme, int zodiacIndex, String reading,
                    List<String> actions, List<String> cautions, List<Draw> cards) {}

    private static final List<Prompt> PROMPTS = List.of(
            new Prompt("上午先给最重要的事留出一段完整时间，下午再处理零散的小事。","先完成最重要的一步","把所有任务都标为紧急"),
            new Prompt("把一个困惑说给朋友听。交流时留意自己对问题的描述有没有变化。","和朋友交换学习方法","没弄清情况就下结论"),
            new Prompt("从熟悉的地方找新鲜感。试着走一条不同的路，留意沿途的小变化。","散步时观察周围的风景","一边走路一边看手机"),
            new Prompt("遇到难题时可以先换个角度。把它画成图，看看哪一部分最容易开始。","画一张思维导图","盯着一个难点不停打转"),
            new Prompt("今天给自己留点余白。做完一件事后停几分钟，再决定接下来做什么。","安排一段短休息","把空闲时间塞满"),
            new Prompt("回头看看这周的笔记，挑一页读懂后，用自己的话写下最重要的一点。","整理一页旧笔记","只顾抄写不做总结"),
            new Prompt("把今天的收获分享给身边的人，哪怕只是一次有趣的小发现。","认真夸奖一次同伴的努力","拿自己和别人反复比较"),
            new Prompt("试着把小目标定得具体一些。完成后做个记号，给下一次练习留下线索。","记录一项完成的小目标","只看结果忽略过程")
    );

    @GetMapping("/{sign}")
    Forecast daily(@PathVariable Sign sign, @RequestParam(required=false) LocalDate day) {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        LocalDate date = day == null ? today : day;
        if (date.isAfter(today) || date.isBefore(today.minusDays(30)))
            throw new BusinessException(400, "仅可查看今天和过去 30 天的运势");
        String key = "zhixu:fortune:v1:" + date + ":" + sign;
        try {
            String value = redis.opsForValue().get(key);
            if (value != null) {
                var cached = json.readValue(value, Forecast.class);
                if (cached != null && cached.sign() == sign && date.equals(cached.day()) &&
                        cached.cards() != null && cached.cards().size() == 3) return cached;
            }
        } catch (DataAccessException | JsonProcessingException ignored) {
            // Cache outages or stale JSON must not affect the daily result.
        }
        Forecast forecast = generate(date, sign);
        try {
            redis.opsForValue().set(key, json.writeValueAsString(forecast), Duration.ofHours(12));
        } catch (DataAccessException | JsonProcessingException ignored) {
            // The deterministic draw can be rebuilt from MySQL.
        }
        return forecast;
    }

    private Forecast generate(LocalDate day, Sign sign) {
        var random = new SplittableRandom(day.toEpochDay() * 32 + sign.ordinal());
        var prompt = PROMPTS.get(random.nextInt(PROMPTS.size()));
        int zodiacIndex = random.nextInt(55, 96);
        var deck = db.query("""
                SELECT id,title,upright,reversed,action_hint,caution FROM fortune_cards ORDER BY id
                """, DataClassRowMapper.newInstance(Card.class));
        var draws = new ArrayList<Draw>();
        for (int slot=0; slot<3; slot++) {
            var card = deck.remove(random.nextInt(deck.size()));
            boolean reversed = random.nextBoolean();
            var scores = new ArrayList<Integer>();
            for (int i=0; i<4; i++) {
                int tarot = random.nextInt(40, 101);
                scores.add((zodiacIndex + tarot) / 2);
            }
            int index = (int)Math.round(scores.stream().mapToInt(Integer::intValue).average().orElseThrow());
            draws.add(new Draw(card.id(),card.title(),reversed,reversed ? card.reversed() : card.upright(),
                    card.actionHint(),card.caution(),index,scores));
        }
        return new Forecast(day,sign,sign.theme,zodiacIndex,prompt.message(),
                List.of(sign.action,prompt.action()),List.of(sign.caution,prompt.caution()),draws);
    }
}
