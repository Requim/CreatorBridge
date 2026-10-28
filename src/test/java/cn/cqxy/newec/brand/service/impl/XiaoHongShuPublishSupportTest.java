package cn.cqxy.newec.brand.service.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class XiaoHongShuPublishSupportTest {

    @Test
    void canFetchXsecTokenRequiresContentId() {
        assertTrue(XiaoHongShuPublishSupport.canFetchXsecToken("note-1"));
        assertFalse(XiaoHongShuPublishSupport.canFetchXsecToken(""));
        assertFalse(XiaoHongShuPublishSupport.canFetchXsecToken("   "));
        assertFalse(XiaoHongShuPublishSupport.canFetchXsecToken(null));
    }
}
