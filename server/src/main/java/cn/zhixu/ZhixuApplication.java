package cn.zhixu;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@org.springframework.scheduling.annotation.EnableScheduling
public class ZhixuApplication {
    public static void main(String[] args) {
        SpringApplication.run(ZhixuApplication.class, args);
    }
}
