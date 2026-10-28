package cn.cqxy.newec.business.controller;

import cn.cqxy.newec.business.dto.InsertHookTaskRequest;
import cn.cqxy.newec.business.dto.TypeUidRequest;
import cn.cqxy.newec.business.service.HighHookService;
import cn.cqxy.newec.common.base.response.R;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/business/high_hook")
public class HighHookController {
    private final HighHookService service;
    public HighHookController(HighHookService service) {
        this.service = service;
    }
    @ResponseBody
    @RequestMapping(value = "/list_tasks", method = RequestMethod.GET)
    public R<Object> getAllDevice() {
        return service.listTasks();
    }

    @ResponseBody
    @RequestMapping(value = "/get_statistics", method = RequestMethod.GET)
    public R<Object> get_statistics() {
        return service.get_statistics();
    }

    @ResponseBody
    @RequestMapping(value = "/insert_hook_task", method = RequestMethod.POST)
    public R<Object> insertHookTask(@Valid @RequestBody InsertHookTaskRequest insertHookTaskRequest) {
        return service.insertHookTask(insertHookTaskRequest);
    }

    @ResponseBody
    @RequestMapping(value = "/delete_task", method = RequestMethod.GET)
    public R<Object> deleteTask(@RequestParam(value = "task_id", defaultValue = "0") int id) {
        return service.deleteTask(id);
    }

    @ResponseBody
    @RequestMapping(value = "/update_task", method = RequestMethod.POST)
    public R<Object> updateTask(@Valid @RequestBody InsertHookTaskRequest insertHookTaskRequest) {
        return service.updateHookTask(insertHookTaskRequest);
    }

    @ResponseBody
    @RequestMapping(value = "/get_all_video", method = RequestMethod.GET)
    public R<Object> getAllVideo(@RequestParam(value = "task_id", defaultValue = "0") int id,
                                 @RequestParam(value = "page", defaultValue = "1") int page,
                                 @RequestParam(value = "page_size", defaultValue = "20") int pageSize) {
        return service.getAllVideo(id,page,pageSize);
    }

    @ResponseBody
    @RequestMapping(value = "/change_task_status", method = RequestMethod.POST)
    public R<Object> frontendReadDeviceMsgSync(@RequestBody Map<String, Object> payload) {
        // 校验参数是否存在
        if (!payload.containsKey("status") || payload.get("status") == null) {
            return R.fail("参数 status 不能为空");
        }
        if (!payload.containsKey("task_id") || payload.get("task_id") == null) {
            return R.fail("参数 task_id 不能为空");
        }
        int status = (int)payload.get("status");
        int taskId = (int)payload.get("task_id");
        // 校验参数合法性（根据业务规则调整，示例：status 范围 0-2，taskId 大于 0）
        if (status < 0 || status > 2) {
            return R.fail("status 参数不合法，允许值：0/1/2");
        }
        if (taskId <= 0) {
            return R.fail("task_id 必须为正整数");
        }
        return service.changeTaskStatus(status,taskId);
    }

    @ResponseBody
    @RequestMapping(value = "/change_chat_script", method = RequestMethod.POST)
    public R<Object> changeChatScript(@RequestBody Map<String, Object> payload) {
        // 校验参数是否存在
        if (!payload.containsKey("id") || payload.get("id") == null) {
            return R.fail("参数 id 不能为空");
        }
        if (!payload.containsKey("chat_script") || payload.get("chat_script") == null) {
            return R.fail("参数 chat_script 不能为空");
        }
        int id = (int)payload.get("id");
        Object chatScriptObj = payload.get("chat_script");
        if (!(chatScriptObj instanceof List)) {
            return R.fail("chat_script必须是个列表");
        }
        // 校验参数合法性
        if (id < 0) {
            return R.fail("id 参数不合法");
        }
        return service.changeChatScript(id,(List<?>)chatScriptObj);
    }
}
