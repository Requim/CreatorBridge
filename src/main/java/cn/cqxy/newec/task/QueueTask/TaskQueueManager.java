package cn.cqxy.newec.task.QueueTask;

import cn.cqxy.newec.task.QueueTask.TaskExecutor.MyTaskExecutor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/1/9 15:18
 * @description: TODO
 */
@Slf4j
@Component
public class TaskQueueManager implements DisposableBean {

    private static final int CONSUMER_COUNT = Math.max(2, Runtime.getRuntime().availableProcessors()-1);
    private static final int QUEUE_CAPACITY = 20_000;

    // 有界阻塞队列（防 OOM）
    private final BlockingQueue<TaskInfo> taskQueue = new LinkedBlockingQueue<>(QUEUE_CAPACITY);

    // 消费者线程池
    private final ExecutorService consumerExecutor;

    // 任务执行器注册表
    private final Map<String, MyTaskExecutor> taskExecutorMap = new ConcurrentHashMap<>();
    private final ScheduledExecutorService monitor = Executors.newScheduledThreadPool(1, r -> {
        Thread t = new Thread(r, "TaskQueueMonitor");
        t.setDaemon(true);
        return t;
    });

    public TaskQueueManager() {
        this.consumerExecutor = Executors.newFixedThreadPool(CONSUMER_COUNT, r -> {
            Thread t = new Thread(r, "TaskConsumer-" + System.currentTimeMillis());
            t.setDaemon(false);
            return t;
        });

        log.info("启动消费者线程池，线程数: {}", CONSUMER_COUNT);
        // 启动多个消费者线程
//        for (int i = 0; i < CONSUMER_COUNT; i++) {
//            consumerExecutor.submit(this::consumeLoop);
//        }
        startConsumers();
        // 每 5 秒检查一次线程是否存活
        monitor.scheduleAtFixedRate(this::checkAndRestartDeadConsumers, 20, 20, TimeUnit.SECONDS);
    }

    private final List<Future<?>> consumerFutures = new CopyOnWriteArrayList<>();
    private void startConsumers() {
        for (int i = 0; i < CONSUMER_COUNT; i++) {
            Future<?> future = consumerExecutor.submit(this::consumeLoop);
            consumerFutures.add(future);
        }
    }

    private void checkAndRestartDeadConsumers() {
        for (int i = 0; i < consumerFutures.size(); i++) {
            Future<?> future = consumerFutures.get(i);
            if (future.isDone()) {
                // 线程已结束（异常退出），重启
                log.warn("检测到消费者线程已退出，正在重启...");
                Future<?> newFuture = consumerExecutor.submit(this::consumeLoop);
                consumerFutures.set(i, newFuture);
            }
        }
    }
    // ===== 非阻塞提交（用于启动恢复）=====
    public boolean offerTask(TaskInfo task) {
        boolean success = taskQueue.offer(task); // 不会阻塞，失败返回 false
        if (success) {
            log.info("恢复任务成功入队: id={}, type={}, 当前队列大小: {}",
                    task.getTaskId(), task.getTaskType(), taskQueue.size());
        }
        return success;
    }


    // ===== 提交任务（无状态）=====
    public void submitTask(String taskId, String taskName, String taskType, Object data) {
        TaskInfo task = new TaskInfo(taskId, taskName, taskType, data);
        try {
            //打印已有任务数
            log.info("当前任务数: {}", taskQueue.size());
            // 阻塞式入队（可改为 offer + 超时拒绝）
            taskQueue.put(task); // 若队列满，会阻塞生产者
            log.info("任务已提交: id={}, type={},任务数：{}", taskId, taskType, taskQueue.size());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("任务提交被中断: " + taskId, e);
        }
    }

    // ===== 消费循环 =====
    private void consumeLoop() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                TaskInfo task = taskQueue.take(); // 阻塞获取
                executeTaskSafely(task);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.info("消费者线程被中断，退出循环");
                break;
            } catch (Throwable t) {
                log.error("消费者线程发生未预期异常，继续运行", t);
            }
        }
    }

    // ===== 安全执行（捕获所有异常，确保线程不退出）=====
    private void executeTaskSafely(TaskInfo task) {
        String taskId = task.getTaskId();
        String taskType = task.getTaskType();

        try {
            log.info("开始执行任务: id={}, type={}", taskId, taskType);

            MyTaskExecutor executor = taskExecutorMap.get(taskType);
            if (executor == null) {
                throw new IllegalArgumentException("未注册的任务类型: " + taskType);
            }

            executor.execute(task);

            log.info("任务执行成功: id={},剩余任务数：{}", taskId, taskQueue.size());

        } catch (Throwable t) {
            // 所有异常被捕获，仅记录日志，不传播
            log.error("任务执行失败，id={}, type={}", taskId, taskType, t);
            // ⚠️ 注意：失败任务不会重试！如需重试，需在 executor 内部实现
        }
    }

    // ===== 注册执行器 =====
    public void registerTaskExecutor(String taskType, MyTaskExecutor executor) {
        taskExecutorMap.put(taskType, executor);
    }

    // ===== 优雅关闭 =====
    @Override
    public void destroy() throws Exception {
        log.info("正在关闭 StatelessTaskQueueManager...");
        monitor.shutdownNow();
        consumerFutures.forEach(future -> future.cancel(true));
        consumerExecutor.shutdownNow();
        try {
            if (!consumerExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                log.error("消费者线程池无法正常关闭");
            }
            if (!monitor.awaitTermination(2, TimeUnit.SECONDS)) {
                log.warn("任务监控线程池未在预期时间内关闭");
            }
        } catch (InterruptedException e) {
            consumerExecutor.shutdownNow();
            monitor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        log.info("StatelessTaskQueueManager 已关闭");
    }
}
