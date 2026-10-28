package cn.cqxy.newec.brand.service;


import cn.cqxy.newec.common.base.response.R;

import java.util.HashMap;

/**
 * 服务接口
 */
public interface RichBrandContentPublicMonitorService   {
    R<Object> statistics (HashMap<String,Object> params);
}

