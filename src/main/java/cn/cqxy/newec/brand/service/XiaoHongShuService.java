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
public interface XiaoHongShuService {
    R<Object> getLoginQrCode(String auccountId);
    R<Object> checkScan(String accountId,String cookie, String qrId, String code);
    R<Object> captchaInit(HashMap<String,String> reqData);
    R<Object> queryCaptcha(HashMap<String,String> reqData);
    List<HashMap<String, Object>> getNoteList(HashMap<String, Object> params );
    HashMap<String, Object> getNoteDetail(HashMap<String, Object> params );
    RichBrandAccount getUserDetail(String userId);
}
