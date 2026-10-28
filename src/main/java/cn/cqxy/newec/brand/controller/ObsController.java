package cn.cqxy.newec.brand.controller;

import cn.cqxy.newec.brand.service.RichFileStorService;
import cn.cqxy.newec.common.base.response.R;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/25 17:54
 * @description: TODO
 */
@Slf4j
@RestController
@RequestMapping(value = "/hwObs")
public class ObsController {

    private static final String OBS_DIR_PREFIX = "rich-common/";

    @Autowired
    RichFileStorService richFileStorService;
    /**
     * @param file 上传文件
     * @return java.lang.Object
     * @Description 上传文件(不覆盖)
     * @Author Her
     * @Date 2021/2/1 15:54
     **/
    @RequestMapping(value = "/uploadFileToObs")
    public R<Map<String, Object>> uploadFileToObs(@RequestPart(value = "file") MultipartFile file) {

        Map<String, Object> fileStor = richFileStorService.uploadFileToObs(file, OBS_DIR_PREFIX);
        return R.ok(fileStor);
    }




    //文件删除
    @DeleteMapping(value = "/deleteFileFromObs")
    public R<String> deleteFileFromObs(@RequestParam("id") String id) {
        Long idl = Long.parseLong(id);
        boolean delete = richFileStorService.removeById(idl);
        if (delete) {
            return R.ok("删除成功");
        } else {
            return R.fail("删除失败");
        }
    }

    /**
     * 批量视频文件上传接口
     * @param files 前端上传的文件数组
     * @return 统一响应结果（包含成功列表+失败文件提示）
     */
    @PostMapping("/uploadBatch")
    public R<List<Map<String, Object>>> uploadBatch(@RequestParam("files") MultipartFile[] files) {
        // 1. 前置参数校验
        if (files == null || files.length == 0) {
            log.warn("上传失败：请选择要上传的视频文件");
            return R.fail("上传失败：请选择要上传的视频文件");
        }
        long UPLOAD_TIMEOUT_SECONDS = 300;
        List<Map<String, Object>> successResults = new ArrayList<>();
        List<String> failFileNames = new ArrayList<>();

        // 2. 创建虚拟线程池（Java 21+ 特性，替代传统线程池）
        // 使用虚拟线程，I/O阻塞时自动让出底层线程，效率极高
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<UploadFutureTask> futureTasks = new ArrayList<>();

            // 3. 预处理文件并提交上传任务
            for (MultipartFile file : files) {
                String fileName = file.getOriginalFilename() == null ? "未知文件" : file.getOriginalFilename();

                // 跳过空文件
                if (file.isEmpty()) {
                    failFileNames.add(fileName + "（空文件）");
                    continue;
                }

                // 提交虚拟线程任务
                Callable<Map<String, Object>> uploadTask = () ->
                        richFileStorService.uploadFileToObs(file, OBS_DIR_PREFIX);
                Future<Map<String, Object>> future = executor.submit(uploadTask);
                futureTasks.add(new UploadFutureTask(fileName, future));
            }

            // 4. 超时控制+结果收集（核心兼容逻辑）
            // 等待所有任务完成，最多等待指定超时时间
//            try {
//                // 给所有任务设置统一超时时间
//                TimeUnit.SECONDS.timedJoin(Thread.currentThread(), UPLOAD_TIMEOUT_SECONDS);
//            } catch (InterruptedException e) {
//                Thread.currentThread().interrupt(); // 恢复中断状态
//                log.warn("批量上传任务被中断", e);
//                failFileNames.add("上传任务被中断");
//            }

            // 5. 遍历收集所有任务结果
            for (UploadFutureTask task : futureTasks) {
                try {
                    // 任务完成立即返回，超时才抛异常
                    Map<String, Object> result = task.future.get(UPLOAD_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                    successResults.add(result);
                } catch (TimeoutException e) {
                    log.warn("上传任务超时：" + task.fileName);
                    // 仅超时场景触发
                    task.future.cancel(true);
                    failFileNames.add(task.fileName + "（超时）");
                } catch (ExecutionException e) {
                    log.error("上传任务执行异常：" + task.fileName, e);
                    // 任务执行异常触发
                    failFileNames.add(task.fileName + "（失败：" + e.getCause().getMessage() + "）");
                }
            }

            // 6. 构造响应结果
            if (successResults.isEmpty() && !failFileNames.isEmpty()) {
                return R.fail("所有文件上传失败：" + String.join("；", failFileNames));
            } else if (!failFileNames.isEmpty()) {
                return R.fail("部分文件上传失败：" + String.join("；", failFileNames), successResults);
            } else {
                return R.ok(successResults);
            }

        } catch (Exception e) {
            // 全局异常捕获
            log.error("批量文件上传系统异常", e);
            return R.fail("文件上传异常：" + e.getMessage(), successResults);
        }
    }

    /**
     * 内部辅助类：关联文件名和对应的上传子任务
     * 方便后续匹配失败文件的名称
     */
    private static class UploadFutureTask {
        String fileName;
        Future<Map<String, Object>> future;

        public UploadFutureTask(String fileName, Future<Map<String, Object>> future) {
            this.fileName = fileName;
            this.future = future;
        }
    }


}
