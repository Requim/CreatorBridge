package cn.cqxy.newec.business.controller;

import cn.cqxy.newec.business.entity.UidPrompt;
import cn.cqxy.newec.business.service.UidPromptService;
import cn.cqxy.newec.common.base.response.R;
import cn.cqxy.newec.utils.SecurityUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * (UidPrompt)表控制层
 *
 * @author makejava
 */
@RestController
@RequestMapping("business/uidPrompt")
public class UidPromptController {

    @Resource
    private UidPromptService service;
    @ResponseBody
    @RequestMapping(value = "/getPrompt", method = RequestMethod.GET)
    public R<Object> getPrompt(
                               @RequestParam(value = "accountType", defaultValue = "") String  accountType) {
        if ( StrUtil.isBlank(accountType)){
            return R.fail("参数错误");
        }
        LambdaQueryWrapper<UidPrompt> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(UidPrompt::getUid, SecurityUtil.getCurrentUserAccount());
        queryWrapper.eq(UidPrompt::getAccountType, accountType);
        queryWrapper.last("limit 1");
        UidPrompt uidPrompt = service.getOne(queryWrapper);
        if (uidPrompt != null && StrUtil.isNotBlank(uidPrompt.getPrompt())){
           Map<String, Object> prompt = JSONUtil.toBean(uidPrompt.getPrompt(), Map.class);
           return R.ok(prompt);
        };
        return  R.ok();
    }

    @ResponseBody
    @RequestMapping(value = "/savePrompt", method = RequestMethod.POST)
    public R<Object> savePrompt(@RequestBody Map<String, Object> param) {
        String accountType=param.getOrDefault("accountType", "").toString();
        if ( StrUtil.isBlank(accountType)){
            return R.fail("缺少accountType");
        }
        return R.ok(service.savePrompt(param));
    }

}

