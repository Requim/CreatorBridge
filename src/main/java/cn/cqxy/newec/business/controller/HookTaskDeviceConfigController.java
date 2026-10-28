package cn.cqxy.newec.business.controller;

import cn.cqxy.newec.business.dto.UpdateHookTaskDeviceConfigReq;
import cn.cqxy.newec.business.entity.HookTaskDeviceConfig;
import cn.cqxy.newec.business.service.HookTaskDeviceConfigService;
import cn.cqxy.newec.common.base.response.R;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/2/5 11:47
 * @description: TODO
 */
@RestController
@RequestMapping("/business/HookTaskDeviceConfig")
public class HookTaskDeviceConfigController {

    @Resource
    private HookTaskDeviceConfigService service;

    /**
     * 修改设备任务状态
     * @param param
     * @return
     */
    @ResponseBody
    @RequestMapping(value = "/updateTaskDeviceConfigStatus", method = RequestMethod.POST)
    public R<Object> updateTaskDeviceConfigStatus(@Valid @RequestBody UpdateHookTaskDeviceConfigReq param) {

        int res = service.updateTaskDeviceConfigByDeviceId(param.getTaskId(), param.getDeviceId(), param.getStatus());
        if (res > 0)
            return R.ok("修改成功");
        return R.fail("修改失败");
    }
}
