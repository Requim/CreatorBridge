package cn.cqxy.newec.business.service.impl;

import cn.cqxy.newec.business.dto.HookTaskDto;
import cn.cqxy.newec.business.dto.InsertHookTaskRequest;
import cn.cqxy.newec.business.entity.HookTaskDeviceConfig;
import cn.cqxy.newec.business.mapper.HighHookMapper;
import cn.cqxy.newec.business.mapper.HookTaskDeviceConfigMapper;
import cn.cqxy.newec.business.service.HighHookService;
import cn.cqxy.newec.common.base.response.R;
import cn.cqxy.newec.utils.RedisUtil;
import cn.cqxy.newec.utils.SecurityUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.common.util.StringUtils;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.stream.Collectors;

@Slf4j
@Service
public class HighHookServiceImp implements HighHookService {
    private final ObjectMapper objectMapper = new ObjectMapper();
    @Resource
    private HighHookMapper highHookMapper;
    @Resource
    private HookTaskDeviceConfigMapper hookTaskDeviceConfigMapper;
    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Resource
    private RedisUtil redisUtil;

    @Override
    public R<Object> listTasks() {
        List<Map<String, Object>> result = highHookMapper.listTasks(SecurityUtil.getCurrentUserAccount());
        return R.ok(result);
    }

    @Override
    public R<Object> get_statistics() {
        HashMap<String, Object> result = new HashMap<>();
        LocalDate today = LocalDate.now();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-M-d");
        String todayStr = today.format(formatter);
        result.put("online_account",highHookMapper.getOnlineAccountCount(SecurityUtil.getCurrentUserAccount(),todayStr));

        result.put("complete_count",highHookMapper.getCompleteCount(SecurityUtil.getCurrentUserAccount(),todayStr));

        result.put("device_count",highHookMapper.getDeviceCount(SecurityUtil.getCurrentUserAccount()));

        return R.ok(result);
    }

    @Transactional
    @Override
    public R<Object> deleteTask(int taskId) {
        if (taskId == 0)
            return R.fail("task_id不允许为空");
        if (highHookMapper.deleteTask(taskId) == 0) {
            return R.fail("删除失败");
        }
        LambdaQueryWrapper<HookTaskDeviceConfig> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(HookTaskDeviceConfig::getTaskId, taskId);
        hookTaskDeviceConfigMapper.delete(queryWrapper);
        String key = "rich:device:hookconfig:" + SecurityUtil.getCurrentUserAccount();
        redisTemplate.delete(key);
        return R.ok("删除成功");
    }

    @Override
    @Transactional
    public R<Object> insertHookTask(InsertHookTaskRequest request) {
        List<Map<String, Object>> result = highHookMapper.listTask(SecurityUtil.getCurrentUserAccount());
        if (!result.isEmpty())
            return R.fail("只能创建一个任务");
        String task_parameters;
        String time_range;
        try {
            task_parameters = objectMapper.writeValueAsString(request.getTaskParameters());
            time_range = objectMapper.writeValueAsString(request.getTimeRange());
        } catch (JsonProcessingException e) {
            log.error(e.getMessage());
            return R.fail("json转换出错:" + e.getMessage());
        }
        request.setOwnerId(SecurityUtil.getCurrentUserId().toString());
        request.setCreateTime(LocalDateTime.now());
        request.setBelongUid(SecurityUtil.getCurrentUserAccount());
        int insertRow = highHookMapper.insertTask(request,task_parameters,time_range);
        if (insertRow > 0) {
             insertRow = hookTaskDeviceConfigMapper.batchInsertByUid(SecurityUtil.getCurrentUserAccount(), request.getTaskId(), SecurityUtil.getCurrentUserAccount());
//            if (insertRow > 0) {
                String key = "rich:device:hookconfig:" + SecurityUtil.getCurrentUserAccount();
                redisTemplate.delete(key);
//            }
            return R.ok("插入成功");
        }
        return R.fail("插入失败");
    }

    public List<HookTaskDto> getTaskTime(String uid, String deviceId) {
        if (uid == null || deviceId == null) {
            return Collections.emptyList();
        }

        String key = "rich:device:hookconfig:" + uid;
        String field = deviceId;

        // 1. 尝试从 Redis 获取
        Object cached = redisTemplate.opsForHash().get(key, field);
        if (cached != null) {
            try {
                // ✅ 使用 TypeReference 安全反序列化泛型
                return objectMapper.convertValue(cached, new TypeReference<List<HookTaskDto>>() {});
            } catch (Exception e) {
                // 反序列化失败，清除脏数据（可选）
                redisTemplate.opsForHash().delete(key, field);
            }
        }

        // 2. 查询数据库
        List<HookTaskDto> data = highHookMapper.getTaskTime(uid, deviceId);
        if (data == null) {
            data = Collections.emptyList();
        }

        // 3. 写入缓存（即使为空，也缓存防穿透）
        try {
            redisTemplate.opsForHash().put(key, field, data);
            // 设置 Hash 整体过期时间（需注意：Redis 的 Hash 不能对单个 field 设 TTL，
            // 所以通常对整个 key 设 TTL）
            redisTemplate.expire(key, 30, TimeUnit.MINUTES); // 例如 30 分钟
        } catch (Exception e) {
            // 缓存失败不影响主流程，记录日志即可
            log.warn("Failed to cache hook task config for uid={}, deviceId={}", uid, deviceId, e);
        }

        return data;
    }

    @Override
    public R<Object> updateHookTask(InsertHookTaskRequest request) {
        if (request.getTaskId() == 0)
            return R.fail("必须传入task_id");
        List<Map<String, Object>> result = highHookMapper.listTask(SecurityUtil.getCurrentUserAccount());
        if (result.isEmpty())
            return R.fail("没有这个任务");
        String task_parameters;
        String time_range;
        try {
            task_parameters = objectMapper.writeValueAsString(request.getTaskParameters());
            time_range = objectMapper.writeValueAsString(request.getTimeRange());
        } catch (JsonProcessingException e) {
            log.error(e.getMessage());
            return R.fail("json转换出错:" + e.getMessage());
        }
        request.setOwnerId(SecurityUtil.getCurrentUserId().toString());
        request.setBelongUid(SecurityUtil.getCurrentUserAccount());
        int updateRow = highHookMapper.updateTask(request,task_parameters,time_range);
        if (updateRow > 0) {
            String key = "rich:device:hookconfig:" + SecurityUtil.getCurrentUserAccount();
            redisTemplate.delete(key);
            return R.ok("更改成功");
        }
        return R.fail("更改失败");
    }

    @Override
    public R<Object> getAllVideo(int taskId, int page, int pageSize) {
        if (taskId == 0)
            return R.fail("必须传入task_id");
        int count;
        String key = "count:video:"+ taskId +":"+SecurityUtil.getCurrentUserAccount();
        if (redisUtil.hasKey(key))
            count = (int)redisUtil.get(key);
        else {
            count = highHookMapper.countAllVideo(taskId, SecurityUtil.getCurrentUserAccount());
            redisUtil.set(key,count,20, TimeUnit.MINUTES);
        }
        LocalDate today = LocalDate.now();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-M-d");
        String todayStr = today.format(formatter);
        List<Map<String, Object>> result = highHookMapper.getAllVideo(taskId, SecurityUtil.getCurrentUserAccount(), (page-1)*pageSize, pageSize,todayStr);

        if (result.isEmpty())
            return R.fail("找不到数据，请等待任务执行");
        List<Map<String, Object>> finalResult = new ArrayList<>();
        // 遍历每条任务
        for (Map<String, Object> task: result){
            Map<String, Object> tempRow = new HashMap<>();
            tempRow.put("id", task.get("id"));
            tempRow.put("executed_count", task.get("executed_count"));
            tempRow.put("video_url", task.get("video_url"));
            tempRow.put("video_title", task.get("video_title"));
            tempRow.put("complete_time", task.get("updated_at"));
            // 判断任务是否完成
            if ((int)(task.get("executed_count")) != 0){
                tempRow.put("status", 1);
                try {
                    List<String> jsonStrs = objectMapper.readValue(
                            (String) task.get("comment_info"),
                            new TypeReference<List<String>>() {}
                    );   // 只有已完成的才有内容
                    List<Map<String,String>> user = new ArrayList<>();
                    // 遍历每条回复
                    for (String jsonStr : jsonStrs) {
                        Map<String,String> tempMap = new HashMap<>();
                        Map<String, Object> comment_info = objectMapper.readValue(jsonStr, Map.class);
                        // 判断是否是主账号
                        if (comment_info.containsKey("回复目标")) {
                            tempMap.put("level","2");
                            tempMap.put("reply_name", (String) comment_info.get("回复目标"));
                            tempMap.put("reply_comment", (String) comment_info.get("回复内容"));
                        }else {
                            tempMap.put("level","1");
                        }
                        tempMap.put("comment",(String) comment_info.get("评论内容"));
                        tempMap.put("name",(String) comment_info.get("评论昵称"));
                        tempMap.put("douyin_id",(String) comment_info.get("抖音账号"));

                        user.add(tempMap);
                    }
                    tempRow.put("comment_info",user);
                } catch (JsonProcessingException e) {
                    log.error(e.getMessage());
                }
            } else {
                // 没完成的只传话术列表
                tempRow.put("status", 0);
                tempRow.put("chat_script",task.get("reply_content"));
            }
            finalResult.add(tempRow);
        }
        // 结果
        Map<String, Object> data = new HashMap<>();
        data.put("total", count);
        data.put("data", finalResult);
        return R.ok(data);
    }

    @Override
    public R<Object> changeChatScript(int id, List<?> scriptList) {
        try {
            String script = objectMapper.writeValueAsString(scriptList);
            if (highHookMapper.changeChatScript(id, script) == 0)
                return R.fail("修改失败");
            return R.ok();
        } catch (Exception e) {
            e.printStackTrace();
            return R.fail(e.getMessage());
        }
    }

    @Override
    public R<Object> changeTaskStatus(int status, int task_id) {
        if (highHookMapper.changeTaskStatus(status,task_id,SecurityUtil.getCurrentUserAccount()) == 0)
            return R.fail("修改失败");
        return R.ok();
    }
}
