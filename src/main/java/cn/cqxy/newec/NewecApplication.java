package cn.cqxy.newec;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling // 👈 启用定时任务
@SpringBootApplication
public class NewecApplication  {
    public static void main(String[] args)  {
        // 禁用全局 Cookie 管理
        java.net.CookieHandler.setDefault(null);
        SpringApplication.run(NewecApplication.class, args);

    }

}
