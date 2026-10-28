package cn.cqxy.newec.brand.service;

import cn.cqxy.newec.brand.entity.RichBrandContentPublicDetails;
import cn.cqxy.newec.common.PublicEnums;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/25 09:32
 * @description: TODO
 */
public interface PlatformTypeBaseService {
        Boolean checkLoginState(Map<String,Object> params);
        // 新增：声明支持的平台类型
        PublicEnums.PlatformType getPlatformType(); // 如 "dy", "ks"

        List<HashMap<String, Object>> publicImages(Map<String,Object> params) throws RuntimeException;

        HashMap<String, Object> getTopic(HashMap<String, Object>  params);

        List<HashMap<String, Object>> publicVideo(Map<String,Object> params) throws RuntimeException;
        RichBrandContentPublicDetails publicOneVideoOneAccount(Map<String,Object> params);
        RichBrandContentPublicDetails publicImagesOneAccount(Map<String, Object> params);
}
