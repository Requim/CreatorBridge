package cn.cqxy.newec.brand.controller;

import cn.cqxy.newec.brand.service.RichBrandContentPublicMonitorService;
import cn.cqxy.newec.common.base.response.R;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;

/**
 * (RichBrandContentPublicDetails)表控制层
 *
 * @author makejava
 * @since 2026-01-06 14:30:21
 */
@RestController
@RequestMapping("/brand/content/publicMonitor")
public class RichBrandContentPublicMonitorController  {

    @Resource
    private RichBrandContentPublicMonitorService service;
    @PostMapping
    @RequestMapping("/statistics")
    public R<Object> statistics (@RequestBody HashMap<String,Object> params) {
        return R.ok(service.statistics(params));
    }

}

