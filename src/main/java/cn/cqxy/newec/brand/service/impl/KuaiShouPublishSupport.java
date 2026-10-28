package cn.cqxy.newec.brand.service.impl;

import cn.cqxy.newec.brand.entity.RichBrandContentPublicDetails;
import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 快手发布响应和作品详情解析辅助逻辑。
 */
final class KuaiShouPublishSupport {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final List<String> ID_KEYS = List.of(
            "photo_id", "photoId", "work_id", "workId",
            "item_id", "aweme_id", "video_id", "content_id", "id");
    private static final List<String> URL_KEYS = List.of(
            "share_url", "shareUrl", "share_link", "shareLink",
            "content_url", "url");

    private KuaiShouPublishSupport() {
    }

    /**
     * 从发布响应中提取快手作品ID。
     *
     * @param body 第三方发布响应体
     * @return 作品ID
     */
    static Optional<String> extractPlatformContentId(String body) {
        return readTree(body).flatMap(root -> findText(root.path("data"), ID_KEYS)
                .or(() -> findText(root, ID_KEYS)));
    }

    /**
     * 从发布响应中提取作品链接。
     *
     * @param body 第三方发布响应体
     * @return 作品链接
     */
    static Optional<String> extractContentUrl(String body) {
        return readTree(body).flatMap(root -> findText(root.path("data"), URL_KEYS)
                .or(() -> findText(root, URL_KEYS)));
    }

    /**
     * 将快手发布响应里的作品身份写入发布详情。
     *
     * @param details 发布详情实体
     * @param body 第三方发布响应体
     */
    static void applyPublishIdentity(RichBrandContentPublicDetails details, String body) {
        extractPlatformContentId(body).ifPresent(details::setPlatformContentId);
        extractContentUrl(body).ifPresent(details::setContentUrl);
    }

    /**
     * 将快手作品详情响应转成统一字段列表。
     *
     * @param body 第三方作品详情响应体
     * @return 统一字段列表
     */
    static List<HashMap<String, Object>> parseAwemeDetails(String body) {
        return readTree(body)
                .filter(KuaiShouPublishSupport::isSuccessResponse)
                .map(KuaiShouPublishSupport::collectDetailMaps)
                .orElseGet(ArrayList::new);
    }

    /**
     * 将统一作品详情字段回填到发布详情实体。
     *
     * @param details 发布详情实体
     * @param detailMap 统一作品详情字段
     */
    static void applyMetrics(RichBrandContentPublicDetails details, Map<String, Object> detailMap) {
        String contentUrl = text(detailMap, "share_url");
        if (StrUtil.isNotBlank(contentUrl)) details.setContentUrl(contentUrl);
        details.setSharedCount(toLong(detailMap.get("share_count")));
        details.setCollectedCount(toLong(detailMap.get("collect_count")));
        details.setCommentsCount(toLong(detailMap.get("comment_count")));
        details.setLikeCount(toLong(detailMap.get("digg_count")));
        details.setViewCount(toLong(detailMap.get("play_count")));
        details.setRecommendCount(toLong(detailMap.get("recommend_count")));
    }

    private static Optional<JsonNode> readTree(String body) {
        try {
            return StrUtil.isBlank(body) ? Optional.empty() : Optional.of(OBJECT_MAPPER.readTree(body));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private static boolean isSuccessResponse(JsonNode root) {
        JsonNode codeNode = root.path("code");
        return codeNode.isMissingNode() || codeNode.asInt(200) == 200;
    }

    private static List<HashMap<String, Object>> collectDetailMaps(JsonNode root) {
        List<JsonNode> nodes = new ArrayList<>();
        collectNodesWithIds(root.path("data"), nodes);
        List<HashMap<String, Object>> details = new ArrayList<>();
        for (JsonNode node : nodes) {
            HashMap<String, Object> detail = toDetailMap(node);
            if (StrUtil.isNotBlank(text(detail, "photo_id"))) {
                details.add(detail);
            }
        }
        return details;
    }

    private static void collectNodesWithIds(JsonNode node, List<JsonNode> nodes) {
        if (node == null || node.isMissingNode() || node.isNull()) return;
        if (node.isObject() && findDirectText(node, ID_KEYS).isPresent()) nodes.add(node);
        Iterator<JsonNode> children = node.elements();
        while (children.hasNext()) {
            collectNodesWithIds(children.next(), nodes);
        }
    }

    private static HashMap<String, Object> toDetailMap(JsonNode node) {
        HashMap<String, Object> detail = new HashMap<>();
        String photoId = findText(node, ID_KEYS).orElse("");
        detail.put("photo_id", photoId);
        detail.put("aweme_id", photoId);
        detail.put("share_url", findText(node, URL_KEYS).orElse(""));
        detail.put("share_count", findText(node, List.of("share_count", "shareCount", "forward_count")).orElse("0"));
        detail.put("collect_count", findText(node, List.of("collect_count", "collected_count", "collectCount")).orElse("0"));
        detail.put("comment_count", findText(node, List.of("comment_count", "comments_count", "commentCount")).orElse("0"));
        detail.put("digg_count", findText(node, List.of("digg_count", "like_count", "likes", "liked_count")).orElse("0"));
        detail.put("play_count", findText(node, List.of("play_count", "view_count", "viewCount")).orElse("0"));
        detail.put("recommend_count", findText(node, List.of("recommend_count", "recommendCount")).orElse("0"));
        return detail;
    }

    private static Optional<String> findText(JsonNode node, List<String> keys) {
        Optional<String> direct = findDirectText(node, keys);
        if (direct.isPresent()) return direct;
        Iterator<JsonNode> children = node == null ? null : node.elements();
        while (children != null && children.hasNext()) {
            Optional<String> childText = findText(children.next(), keys);
            if (childText.isPresent()) return childText;
        }
        return Optional.empty();
    }

    private static Optional<String> findDirectText(JsonNode node, List<String> keys) {
        if (node == null || !node.isObject()) return Optional.empty();
        for (String key : keys) {
            String value = node.path(key).asText("");
            if (StrUtil.isNotBlank(value)) return Optional.of(value);
        }
        return Optional.empty();
    }

    private static Long toLong(Object value) {
        if (value == null) return 0L;
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static String text(Map<String, Object> map, String key) {
        return String.valueOf(map.getOrDefault(key, ""));
    }
}
