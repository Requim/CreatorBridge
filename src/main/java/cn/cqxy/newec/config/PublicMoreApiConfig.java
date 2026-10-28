package cn.cqxy.newec.config;

import cn.cqxy.newec.common.PublicEnums;
import cn.hutool.core.util.StrUtil;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.HashMap;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/22 15:33
 * @description: TODO
 */
@Component
public class PublicMoreApiConfig {

    private static String baseKSCreatorUrl;

    private static String baseDYUrl;

    /**
     * 小红书
     */
    private static String baseXHSUrl;

    private static String baseXHSCreatorUrl;

    private static String baseOwnUrl;

    @Value("${moreapi.base-ks-creator-url}")
    public void setBaseKSCreatorUrl(String baseUrl) {
        PublicMoreApiConfig.baseKSCreatorUrl = baseUrl.endsWith("/")?baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }
    // 通过非静态 setter 注入到静态字段
    @Value("${moreapi.base-dy-url}")
    public void setBaseDYUrl(String baseUrl) {
        PublicMoreApiConfig.baseDYUrl = baseUrl.endsWith("/")?baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    @Value("${moreapi.base-xhs-url}")
    public void setBaseXHSUrl(String baseUrl) {
        PublicMoreApiConfig.baseXHSUrl = baseUrl.endsWith("/")?baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    @Value("${moreapi.base-xhs-creator-url}")
    public void setBaseXHSCreatorUrl(String baseUrl) {
        PublicMoreApiConfig.baseXHSCreatorUrl = baseUrl.endsWith("/")?baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    @Value("${moreapi.base-own-url}")
    public void setBaseOwnUrlUrl(String baseUrl) {
        PublicMoreApiConfig.baseOwnUrl = baseUrl.endsWith("/")?baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    private static HashMap<String, String> XHSPathMap=new HashMap<>();
    private static HashMap<String, String> KSPathMap=new HashMap<>();
    private static HashMap<String, String> DYPathMap=new HashMap<>();
//    static {
//        XHSPathMap.put("/api/xhs/note_list", baseXHSCreatorUrl);
//        XHSPathMap.put("/api/xhs/get_suggest_topic", baseXHSCreatorUrl);
//
//    }

    @PostConstruct
    public void init() {
        XHSPathMap.put("/api/xhs/note_list", baseXHSCreatorUrl);
        XHSPathMap.put("/api/xhs/get_suggest_topic", baseXHSCreatorUrl);
        XHSPathMap.put("/api/xhs/create_images_note", baseXHSCreatorUrl);
        XHSPathMap.put("/api/xhs/create_note", baseXHSCreatorUrl);
        DYPathMap.put("/api/douyin/user_data_by_uid", baseXHSUrl);//抖音  baseXHSUrl和抖音的是同一个
        DYPathMap.put("/api/douyin/user_data_by_short", baseXHSUrl);
        DYPathMap.put("/api/douyin/user_post_v3", baseXHSUrl);
        DYPathMap.put("/api/douyin/multiple_aweme_detail", baseXHSUrl);
        DYPathMap.put("/api/douyin/user_data_v4", baseXHSUrl);
        // 登录相关接口走新服务器
        DYPathMap.put("/api/douyin/get_qrcode", baseDYUrl);
        DYPathMap.put("/api/douyin/check_qrcode", baseDYUrl);
        DYPathMap.put("/api/douyin/send_verify_code", baseDYUrl);
        DYPathMap.put("/api/douyin/verify_code", baseDYUrl);
        DYPathMap.put("/api/douyin/commit_send_sms", baseDYUrl);
        DYPathMap.put("/api/douyin/commit_check_sms", baseDYUrl);
        DYPathMap.put("/api/douyin/comments_aweme_list", baseDYUrl);
        DYPathMap.put("/api/douyin/search_hashtag", baseDYUrl);
        DYPathMap.put("/api/douyin/create_note", baseDYUrl);
        DYPathMap.put("/api/douyin/create_vod", baseDYUrl);
        // ... 其他初始化
    }

    private static String getUrl(PublicEnums.PlatformType platformType,String path) {
        if (platformType == PublicEnums.PlatformType.DY) {
            String url = DYPathMap.get( path);
            if (StrUtil.isNotBlank( url)){
                return url+ path;
            }else {
                return baseDYUrl+ path;
            }

        } else if (platformType == PublicEnums.PlatformType.KS) {
            String url = KSPathMap.get( path);
            if (StrUtil.isNotBlank( url)){
                return url+ path;
            }else {
                return baseKSCreatorUrl+ path;
            }
        } else if (platformType == PublicEnums.PlatformType.XHS) {
            String url = XHSPathMap.get( path);
            if (StrUtil.isNotBlank( url)){
                return url+ path;
            }else {
                return baseXHSUrl+ path;
            }
        }
        return "";
    }



    //获取快手登录二维码
    public static String getKuaiSHouLoginQrCodeUrl(){
        String url =getUrl(PublicEnums.PlatformType.KS,"/api/kuaishou/get_qr_code");
        return url;
    }

    //检查快手扫码状态
    public static String getKuaiSHouCheckScanStatusUrl(){
        String url =getUrl(PublicEnums.PlatformType.KS,"/api/kuaishou/check_scan");
        return url;
    }

    //获取快手登录状态
    public static String getKuaiSHouLoginStatusUrl(){
        String url =getUrl(PublicEnums.PlatformType.KS,"/api/kuaishou/check_login");
        return url;
    }

    /**
     * 发布图片
     * @return
     */
    public static String getKuaiSHouCreateNoteUrl(){
        String url =getUrl(PublicEnums.PlatformType.KS,"/api/kuaishou/create_note");
        return url;
    }

    public static String getKuaiSHouCreateVodUrl(){
        String url =getUrl(PublicEnums.PlatformType.KS,"/api/kuaishou/create_vod");
        return url;
    }

    /**
     * 获取快手用户主页作品列表地址。
     *
     * @return 快手用户主页作品列表接口地址
     */
    public static String getKuaiShouUserPostV3Url() {
        return getUrl(PublicEnums.PlatformType.KS, "/api/ks/user_post_v3");
    }

    /**
     * 获取快手作品批量详情地址。
     *
     * @return 快手作品批量详情接口地址
     */
    public static String getKuaiShouAwemeDetailAppUrl() {
        return getUrl(PublicEnums.PlatformType.KS, "/api/ks/aweme_detail_app");
    }

    /**
     * 获取快手作品分享链接地址。
     *
     * @return 快手作品分享链接接口地址
     */
    public static String getKuaiShouAwemeShareLinkUrl() {
        return getUrl(PublicEnums.PlatformType.KS, "/api/ks/aweme_share_link");
    }

    /**
     * 获取快手用户详情地址。
     *
     * @return 快手用户详情接口地址
     */
    public static String getKuaiShouUserDataUrl() {
        return getUrl(PublicEnums.PlatformType.KS, "/api/ks/user_data");
    }


    public static String getDouYinLoginQrCodeUrl(){
        String url =getUrl(PublicEnums.PlatformType.DY,"/api/douyin/get_qrcode");
        return url;
    }

    public static String getDouYinCheckScanStatusUrl(){
        String url =getUrl(PublicEnums.PlatformType.DY,"/api/douyin/check_qrcode");
        return url;
    }

    //发送抖音登录验证码
    public static String getDouYinSendVerifyCodeUrl(){
        String url =getUrl(PublicEnums.PlatformType.DY,"/api/douyin/send_verify_code");
        return url;
    }

    public static String getDouYinVerifyCodeUrl(){
        String url =getUrl(PublicEnums.PlatformType.DY,"/api/douyin/verify_code");
        return url;
    }

    public static String getDouYinCommentsAwemeListUrl(){
        String url =getUrl(PublicEnums.PlatformType.DY,"/api/douyin/comments_aweme_list");
        return url;
    }

    /**
     * 抖音搜索话题
     * @return
     */
    public static String getDouYinSearchHashtagUrl() {
        String url = getUrl(PublicEnums.PlatformType.DY, "/api/douyin/search_hashtag");
        return url;
    }

    /**
     * 发布图片
     * @return
     */
    public static String getDouYinCreateNoteUrl() {
        String url = getUrl(PublicEnums.PlatformType.DY, "/api/douyin/create_note");
        return url;
    }

    public static String getDouYinCreateVodUrl() {
        String url = getUrl(PublicEnums.PlatformType.DY, "/api/douyin/create_vod");
        return url;
    }

    public static String getDouYinUserDataByUidUrl() {
        String url = getUrl(PublicEnums.PlatformType.DY, "/api/douyin/user_data_by_uid");
        return url;
    }

    public static String getDouYinUserDataByShortUrl() {
        String url = getUrl(PublicEnums.PlatformType.DY, "/api/douyin/user_data_by_short");
        return url;
    }

    public static String getDouYinUserDataV4Url() {
        String url = getUrl(PublicEnums.PlatformType.DY, "/api/douyin/user_data_v4");
        return url;
    }

    public static String getDouYinCommitSendSmsUrl() {
        String url = getUrl(PublicEnums.PlatformType.DY, "/api/douyin/commit_send_sms");
        return url;
    }

    public static String getDouYinCommitCheckSmsUrl() {
        String url = getUrl(PublicEnums.PlatformType.DY, "/api/douyin/commit_check_sms");
        return url;
    }

    /**
     * 获取用户主页发布V3
     * @return
     */
    public static String getDouYinUserPostV3Url() {
        String url = getUrl(PublicEnums.PlatformType.DY, "/api/douyin/user_post_v3");
        return url;
    }

    /**
     * 批量获取抖音视频详情
     * @return
     */
    public static String getDouYinMultipleAwemeDetailUrl() {
        String url = getUrl(PublicEnums.PlatformType.DY, "/api/douyin/multiple_aweme_detail");
        return url;
    }

    /**
     * 小红书登录二维码
     * @return
     */
    public static String getXiaoHongShuLoginQrCodeUrl(){
        String url = getUrl(PublicEnums.PlatformType.XHS, "/api/xhs/login_qr_code");
        return url;
    }

    /**
     * 检查小红书登录状态
     * @return
     */
    public static String getXiaoHongShucheckLoginUrl(){
        String url = getUrl(PublicEnums.PlatformType.XHS, "/api/xhs/check_login");
        return url;
    }

    /**
     * 二次验证初始化
     * @return
     */
    public static String getXiaoHongShuCaptchaInitUrl(){
        String url = getUrl(PublicEnums.PlatformType.XHS, "/api/xhs/captcha_init");

        return url;
    }

    /**
     * 二次验证
     * */
    public static String getXiaoHongShuQueryCaptchaUrl(){
        String url = getUrl(PublicEnums.PlatformType.XHS, "/api/xhs/query_captcha");
        return url;
    }
    public static String getXiaoHongShuMevUrl() {
        String url = getUrl(PublicEnums.PlatformType.XHS, "/api/xhs/me");
        return url;
    }
    /**
     * 获取已登录的用户信息2
     * @return
     */
    public static String getXiaoHongShuMev2Url() {
        String url = getUrl(PublicEnums.PlatformType.XHS, "/api/xhs/me_v2");
        return url;
    }

    public static String getXiaoHongShuUserDetailUrl() {
        String url = getUrl(PublicEnums.PlatformType.XHS,"/api/xhs/user_detail");
        return url;
    }

    /**
     * 获取笔记列表
     * @return
     */
    public static String getXiaoHongShuNoteListUrl() {
        String url = getUrl(PublicEnums.PlatformType.XHS, "/api/xhs/note_list");
        return url;
    }

    /**
     * 获取话题列表
     * @return
     */
    public static String getXiaoHongShuSuggestTopictUrl() {
        String url = getUrl(PublicEnums.PlatformType.XHS, "/api/xhs/get_suggest_topic");
        return url;
    }

    public static String getXiaoHongShuCreateImagesNoteUrl() {
        String url = getUrl(PublicEnums.PlatformType.XHS, "/api/xhs/create_images_note");
        return url;
    }

    public static String getXiaoHongShucReateNoteUrl() {
        String url = getUrl(PublicEnums.PlatformType.XHS, "/api/xhs/create_note");
        return url;
    }


    public static String getOwnPolishTitleUrl() {
        String url = baseOwnUrl+ "/matrix_release/polish_title";
        return url;
    }

    public static String getOwnPolishContentUrl() {
        String url = baseOwnUrl+ "/matrix_release/polish_content";
        return url;
    }

    public static String getOwnKeywordTopicExtractUrl() {
        String url = baseOwnUrl+ "/matrix_release/keyword_topic_extract";
        return url;
    }

    public static String getOwnContentGeneratetUrl() {
        String url = baseOwnUrl+ "/geo/content_generate";
        return url;
    }

}
