package cn.cqxy.newec.brand.service.impl;

import cn.hutool.core.util.StrUtil;

/**
 * 小红书发布辅助逻辑。
 */
final class XiaoHongShuPublishSupport {

    private XiaoHongShuPublishSupport() {
    }

    /**
     * 判断是否可以根据作品ID继续查询 xsec_token。
     *
     * @param contentId 小红书作品ID
     * @return true 表示作品ID有效
     */
    static boolean canFetchXsecToken(String contentId) {
        return StrUtil.isNotBlank(contentId);
    }
}
