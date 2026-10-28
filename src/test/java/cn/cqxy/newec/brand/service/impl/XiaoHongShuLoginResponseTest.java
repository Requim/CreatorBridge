package cn.cqxy.newec.brand.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class XiaoHongShuLoginResponseTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final XiaoHongShuServiceImpl service = new XiaoHongShuServiceImpl();

    @Test
    void extractsWrappedCaptchaResponseBody() throws Exception {
        JsonNode root = objectMapper.readTree("""
                {
                  "code": 200,
                  "data": {
                    "response_status": 200,
                    "response_body": {
                      "code": 0,
                      "success": true,
                      "data": {"rid": "rid-123"}
                    }
                  }
                }
                """);

        JsonNode responseBody = service.extractXhsResponseBody(root);

        assertEquals("rid-123", responseBody.path("data").path("rid").asText());
    }

    @Test
    void extractsStringEncodedCaptchaResponseBody() throws Exception {
        JsonNode root = objectMapper.createObjectNode()
                .put("code", 200)
                .set("data", objectMapper.createObjectNode()
                        .put("response_status", 200)
                        .put("response_body", "{\"code\":0,\"data\":{\"status\":2}}"));

        JsonNode responseBody = service.extractXhsResponseBody(root);

        assertEquals(2, responseBody.path("data").path("status").asInt());
    }
}
