package cn.cqxy.newec.brand.service.impl;

import cn.cqxy.newec.brand.entity.RichBrandContentPublicDetails;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KuaiShouPublishSupportTest {

    @Test
    void extractPlatformContentIdSupportsCommonFields() {
        assertEquals("photo-1", KuaiShouPublishSupport.extractPlatformContentId(
                "{\"code\":200,\"data\":{\"photo_id\":\"photo-1\"}}").orElse(""));
        assertEquals("item-1", KuaiShouPublishSupport.extractPlatformContentId(
                "{\"code\":200,\"data\":{\"item_id\":\"item-1\"}}").orElse(""));
        assertEquals("work-1", KuaiShouPublishSupport.extractPlatformContentId(
                "{\"code\":200,\"data\":{\"data\":{\"work_id\":\"work-1\"}}}").orElse(""));
    }

    @Test
    void extractPlatformContentIdReturnsEmptyWhenMissing() {
        assertTrue(KuaiShouPublishSupport.extractPlatformContentId(
                "{\"code\":200,\"data\":{\"result\":\"0\"}}").isEmpty());
    }

    @Test
    void parseAwemeDetailsSkipsErrorResponse() {
        List<HashMap<String, Object>> details = KuaiShouPublishSupport.parseAwemeDetails(
                "{\"code\":500,\"msg\":\"error\",\"data\":{\"photo_id\":\"photo-1\"}}");

        assertTrue(details.isEmpty());
    }

    @Test
    void parseAwemeDetailsMapsMetricsWithFallbackNames() {
        String body = """
                {"code":200,"data":{"aweme_details":[{
                  "photo_id":"photo-1",
                  "share_url":"https://example.com/p/1",
                  "statistics":{
                    "forward_count":3,
                    "collected_count":4,
                    "comments_count":5,
                    "likes":6,
                    "view_count":7,
                    "recommend_count":8
                  }
                }]}}
                """;

        HashMap<String, Object> detail = KuaiShouPublishSupport.parseAwemeDetails(body).get(0);
        RichBrandContentPublicDetails entity = new RichBrandContentPublicDetails();
        KuaiShouPublishSupport.applyMetrics(entity, detail);

        assertEquals("photo-1", detail.get("photo_id"));
        assertEquals("https://example.com/p/1", entity.getContentUrl());
        assertEquals(3L, entity.getSharedCount());
        assertEquals(4L, entity.getCollectedCount());
        assertEquals(5L, entity.getCommentsCount());
        assertEquals(6L, entity.getLikeCount());
        assertEquals(7L, entity.getViewCount());
        assertEquals(8L, entity.getRecommendCount());
    }
}
