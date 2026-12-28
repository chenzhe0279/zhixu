package cn.zhixu;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class Bootstrap implements ApplicationRunner {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final RegistrarJdbc registry;
    @Value("${zhixu.bootstrap-password}") private String password;
    @Value("${zhixu.demo}") private boolean demo;

    Bootstrap(JdbcTemplate jdbc, PasswordEncoder passwords, RegistrarJdbc registry) {
        this.jdbc=jdbc;
        this.passwords=passwords;
        this.registry=registry;
    }

    @Override @Transactional
    public void run(ApplicationArguments args) {
        jdbc.queryForObject("SELECT revision FROM registry_state WHERE id=1 FOR UPDATE",Long.class);
        if (registry.count("SELECT COUNT(*) FROM accounts")>0) return;
        if (password.isBlank()) throw new IllegalStateException("首次运行需设置 ADMIN_PASSWORD，最少 12 个字符");
        jdbc.update("INSERT INTO accounts(username,display_name,password_hash,access_role) VALUES ('admin',?,?,'ADMIN')",
                demo ? "林知远" : "系统管理员",passwords.encode(AccountController.checked(password)));
        if (demo && registry.count("SELECT COUNT(*) FROM classes")+registry.count("SELECT COUNT(*) FROM courses")==0)
            examples();
    }

    private void examples() {
        var random = new Random(2026);
        String[] majors = {"计算机科学与技术","软件工程","人工智能","数据科学","网络工程","数字媒体技术"};
        String[] shortName = {"计科","软件","智能","数据","网络","数媒"};
        String[] staff = {"陈明远","杨静","许佳音","张志华","方慧","韩文博","钱子涵","吴思远","苏然","刘云飞"};
        String[] subjects = {"高等数学","线性代数","程序设计基础","离散数学","数据结构","计算机网络","操作系统","数据库原理",
            "机器学习","计算机图形学","软件工程概论","概率论与数理统计","编译原理","计算机组成原理","算法设计与分析","分布式系统",
            "模式识别","数字逻辑","微积分","计算机视觉","自然语言处理","人机交互","设计基础","人工智能导论"};
        String family="陈周林徐许陆沈顾陈苏李王张刘赵吴郑孙谢宋方黄杨胡蒋程罗田";
        String given="子言清芷思沐泽文熙宇晨诺墨庭安一川乐嘉怡明昊婉宁晓星若知雨予书羽辰梓静然";
        var now=LocalDate.now(ZoneId.of("Asia/Shanghai"));
        int base=now.getYear()-(now.getMonthValue()<8 ? 1 : 0);
        int half=now.getMonthValue()>=2 && now.getMonthValue()<8 ? 2 : 1;
        List<Object[]> students=new ArrayList<>();
        for(int g=base-3;g<=base;g++) {
            for(int m=0;m<majors.length;m++) {
                int sections = m<2 ? 2 : 1;
                for(int c=1;c<=sections;c++) {
                    long id=registry.insert("INSERT INTO classes(name,major,grade,advisor) VALUES (?,?,?,?)",
                        shortName[m]+(g%100)+"0"+c+" 班",majors[m],g,staff[(g+m+c)%staff.length]).id();
                    for(int n=1, count=33+random.nextInt(13);n<=count;n++) {
                        String no="%d%02d%02d%02d".formatted(g,m+1,c,n);
                        String name=""+family.charAt(random.nextInt(family.length()))+given.charAt(random.nextInt(given.length()))
                                +given.charAt(random.nextInt(given.length()));
                        students.add(new Object[]{no,name,random.nextBoolean()?"男":"女",id,
                                random.nextInt(50)==0?"休学":"在读",no+"@example.org"});
                    }
                }
            }
        }
        jdbc.batchUpdate("INSERT INTO students(student_no,name,gender,class_id,status,email) VALUES(?,?,?,?,?,?)",students);
        var entries=new ArrayList<Object[]>();
        for(int t=2;t>=0;t--) {
            int year=base+Math.floorDiv(half-1-t,2);
            String term=year+"-"+(year+1)+"-"+(Math.floorMod(half-1-t,2)+1);
            List<Long> eligible=jdbc.queryForList("""
                    SELECT s.id FROM students s JOIN classes c ON s.class_id=c.id
                    WHERE c.grade<=? AND s.status='在读' ORDER BY s.id
                    """,Long.class,year);
            for(int c=0;c<subjects.length;c++) {
                long course=registry.insert("INSERT INTO courses(code,name,term,teacher,credits,capacity) VALUES(?,?,?,?,?,?)",
                    "CS"+(101+c),subjects[c],term,staff[c%staff.length],2+c%3,180).id();
                Collections.shuffle(eligible,random);
                int amount=85+random.nextInt(75);
                for(int i=0;i<Math.min(amount,eligible.size());i++) {
                    var score=Math.max(20,Math.min(100,Math.round(78+random.nextGaussian()*11+(c%6-3))));
                    entries.add(new Object[]{course,eligible.get(i),t==0 && i%9==0 ? null : score});
                }
            }
        }
        jdbc.batchUpdate("INSERT INTO enrollments(course_id,student_id,score) VALUES(?,?,?)",entries);
        jdbc.update("INSERT INTO audit_log(actor,action,detail) VALUES('system','初始化演示数据',?)",
                students.size()+" 名学生，32 个班级，72 门学期课程");
        jdbc.update("UPDATE registry_state SET revision=revision+1 WHERE id=1");
    }
}
