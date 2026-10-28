package cn.cqxy.newec.brand.service;

    
    


import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.brand.vo.account.RichBrandAccountVo;
import cn.cqxy.newec.common.base.mvc.BaseService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 品宣账号矩阵表服务接口
 */
public interface RichBrandAccountService extends BaseService<RichBrandAccount,RichBrandAccountVo> {
    HashMap<String,Object> statistics();
    List< HashMap<String,Object>> getPlatformLastOnlineAccount();
    List< HashMap<String,Object>> getPlatformPublishAccountCount(Long cteatedId,List<String> platformTypes);

    void updateTaskStatusToReLogin(Long  accountId);

    List<Map<String,Object>>  getAccountByCurrentId();
    List<RichBrandAccount>  getAccountByPublicDescBussId(Long  bussId, String platformType);
}

