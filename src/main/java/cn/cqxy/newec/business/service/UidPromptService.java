package cn.cqxy.newec.business.service;


import cn.cqxy.newec.business.entity.UidPrompt;
import cn.cqxy.newec.common.base.response.R;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.Map;

/**
 * 服务接口
 */
public interface UidPromptService extends IService<UidPrompt> {
    R<Object> savePrompt(Map<String, Object> param);
}

