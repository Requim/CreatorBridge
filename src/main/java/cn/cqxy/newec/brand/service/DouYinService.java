package cn.cqxy.newec.brand.service;

import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.common.base.response.R;

import java.util.HashMap;
import java.util.List;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/22 15:11
 * @description: TODO
 */
public interface DouYinService {
    R<Object> getLoginQrCode(String auccountId);
    R<Object> checkScan(String accountId,String cookie, String token, String pwd);
    R<Object> sendVerifyCode(HashMap<String,String> reqData);
    R<Object> verifyCode(HashMap<String,String> reqData);
    RichBrandAccount getUserDataByUid(String userId, String token);
    RichBrandAccount getUserDataByShortId(String shortId);
    RichBrandAccount getUserDataBySecUserId(String secUserId);
    /**
     * 不使用代理查询抖音用户资料，供定时账号资料更新使用。
     *
     * @param secUserId 抖音加密用户ID
     * @return 用户资料
     */
    RichBrandAccount getUserDataBySecUserIdDirect(String secUserId);
    R<Object> publicSendVerifyCode(HashMap<String,String> reqData);
    R<Object> publicVerifyCode(HashMap<String,String> reqData);
    boolean isPublicContent(HashMap<String, Object> params);
    List<HashMap<String, Object>> getAwemeDetails(HashMap<String,Object> params);

}
