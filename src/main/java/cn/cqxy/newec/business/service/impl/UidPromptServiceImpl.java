package cn.cqxy.newec.business.service.impl;

import cn.cqxy.newec.business.entity.UidPrompt;
import cn.cqxy.newec.business.mapper.UidPromptMapper;
import cn.cqxy.newec.business.service.UidPromptService;
import cn.cqxy.newec.common.base.response.R;
import cn.cqxy.newec.utils.SecurityUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

/**
 * (UidPrompt)表服务实现类
 *
 * @author makejava
 */
@Service
public class UidPromptServiceImpl extends ServiceImpl<UidPromptMapper, UidPrompt> 
    implements UidPromptService {
    public R<Object> savePrompt( Map<String, Object> param) {
        String accountType=param.getOrDefault("accountType", "").toString();
        if ( StrUtil.isBlank(accountType)){
            return R.fail("缺少accountType");
        }
        param.remove("accountType");
        String jsonStr = JSONUtil.toJsonStr(param);
        LambdaQueryWrapper<UidPrompt> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(UidPrompt::getUid, SecurityUtil.getCurrentUserAccount());
        queryWrapper.eq(UidPrompt::getAccountType, accountType);

// 尝试更新
        UidPrompt updateObj = new UidPrompt();
        updateObj.setPrompt(jsonStr);

        boolean updated = update(updateObj, queryWrapper);

        if (!updated) {
            // 更新失败（0 行受影响），说明不存在，执行插入
            UidPrompt uidPrompt = new UidPrompt();
            uidPrompt.setPrompt(jsonStr);
            uidPrompt.setAccountType(accountType);
            uidPrompt.setUid(SecurityUtil.getCurrentUserAccount());
            save(uidPrompt);
        }
        return R.ok(updated);
    }

}
