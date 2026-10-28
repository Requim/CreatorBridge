package cn.cqxy.newec.brand.service;

    
    


import cn.cqxy.newec.common.base.mvc.BaseService;

import java.io.Serializable;
import java.util.HashMap;
import java.util.List;

import cn.cqxy.newec.brand.entity.RichBrandContentPublicDetails;
import cn.cqxy.newec.brand.vo.RichBrandContentPublicDetailsVo;
import cn.cqxy.newec.common.base.response.R;

/**
 * 服务接口
 */
public interface RichBrandContentPublicDetailsService extends BaseService<RichBrandContentPublicDetails,RichBrandContentPublicDetailsVo> {
    //根据id获取相信信息
    RichBrandContentPublicDetailsVo getInfoById(Serializable id);
    void batchUpdateByPlatformContentIdWithBatch(List<RichBrandContentPublicDetails> list);
    List<HashMap<String, Object>> selectWithAccountCookie(List<String> platformContentIds,String platformType);
}

