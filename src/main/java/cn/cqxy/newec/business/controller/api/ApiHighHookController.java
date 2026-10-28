package cn.cqxy.newec.business.controller.api;

import cn.cqxy.newec.business.dto.HookTaskDto;
import cn.cqxy.newec.business.service.HighHookService;
import cn.cqxy.newec.common.base.response.R;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api_client/business/high_hook")
public class ApiHighHookController {
    private final HighHookService service;
    public ApiHighHookController(HighHookService service) {
        this.service = service;
    }

    /**
     * 获取任务时间
     * @param uid
     * @param dviceId
     * @return
     */
    @GetMapping("/get_task_time")
    public R<Object> getTaskTime(@RequestParam(required = false) String uid,
                                 @RequestParam(required = false) String dviceId) {
        List<HookTaskDto> res = service.getTaskTime(uid,dviceId);

        if (res != null && !res.isEmpty()) {
            return R.ok(uid + "查询成功", res);
        } else {
            List<HookTaskDto> defaultData = Arrays.asList(HookTaskDto.createDefault());
            return R.fail(uid + "查询失败或无数据", defaultData);
        }
    }
}
