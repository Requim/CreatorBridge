package cn.cqxy.newec.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/30 11:10
 * @description: TODO
 */
@Configuration
public class AsyncConfig {
    @Bean(value = "topicTaskExecutor", destroyMethod = "shutdownNow")
    //@ConfigurationProperties(prefix = "app.executor.topic-task")
    public ExecutorService topicTaskExecutor() {
       // int corePoolSize = props.getCorePoolSize();
        ThreadFactory threadFactory = r -> {
            Thread thread = new Thread(r, "topic-task-pool-" + r.hashCode());
            thread.setDaemon(true);
            return thread;
        };
        return Executors.newFixedThreadPool(10, threadFactory);
    }
}
