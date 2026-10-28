package cn.cqxy.newec.brand.service;

import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.common.base.response.R;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/22 15:11
 * @description: TODO
 */
public interface KuaiShouService {
    R<Object> getLoginQrCode(String auccountId);
    R<Object> checkScan(String accountId,String qrLoginToken, String qrLoginSignature);
    RichBrandAccount checkLogin(String accountId, String cookie) throws IOException;

    /**
     * 获取快手账号主页作品列表。
     *
     * @param params 查询参数，包含 user_id、cookie 等字段
     * @return 统一后的作品列表
     */
    List<HashMap<String, Object>> getUserPost(HashMap<String, Object> params);

    /**
     * 批量获取快手作品详情。
     *
     * @param params 查询参数，包含 ids 字段
     * @return 统一后的作品详情列表
     */
    List<HashMap<String, Object>> getAwemeDetails(HashMap<String, Object> params);

    /**
     * 获取快手账号详情。
     *
     * @param userId 快手用户ID
     * @param cookie 登录 Cookie
     * @return 账号详情
     */
    RichBrandAccount getUserDetail(String userId, String cookie);
}
