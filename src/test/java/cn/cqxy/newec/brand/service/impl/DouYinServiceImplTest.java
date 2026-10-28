package cn.cqxy.newec.brand.service.impl;

import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.brand.service.RichBrandAccountService;
import cn.cqxy.newec.common.base.response.R;
import cn.cqxy.newec.utils.BrandUtils;
import cn.cqxy.newec.utils.RedisUtil;
import cn.cqxy.newec.utils.UserProfileAnalyzeUtil;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DouYinServiceImplTest {

    @Mock
    private RichBrandAccountService richBrandAccountService;
    @Mock
    private RedisUtil redisUtil;
    @Mock
    private BrandUtils brandUtils;
    @Mock
    private UserProfileAnalyzeUtil userProfileAnalyzeUtil;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void buildsShareUrlsWithoutWaitingForDetailLookup() {
        DouYinServiceImpl service = new DouYinServiceImpl();

        assertEquals("https://www.iesdouyin.com/share/note/123/",
                ReflectionTestUtils.invokeMethod(service, "buildDouyinShareUrl", "123", true));
        assertEquals("https://www.iesdouyin.com/share/video/456/",
                ReflectionTestUtils.invokeMethod(service, "buildDouyinShareUrl", "456", false));
    }

    @Test
    void rejectsStaleQrSessionAfterGeneratingANewQrCode() {
        DouYinServiceImpl service = new DouYinServiceImpl();
        ReflectionTestUtils.setField(service, "redisUtil", redisUtil);
        when(redisUtil.get("rich:login:dy:activeQrToken:296:new")).thenReturn("latest-token");

        R<Object> result = ReflectionTestUtils.invokeMethod(
                service, "validateLatestQrSession", 296L, "", "stale-token");

        assertEquals(400, result.getStatus());
        assertEquals("二维码会话已更新，请使用最新二维码返回的cookie和token重新扫码", result.getResultMessage());
    }

    @Test
    void acceptsLatestQrSession() {
        DouYinServiceImpl service = new DouYinServiceImpl();
        ReflectionTestUtils.setField(service, "redisUtil", redisUtil);
        when(redisUtil.get("rich:login:dy:activeQrToken:296:301")).thenReturn("latest-token");

        R<Object> result = ReflectionTestUtils.invokeMethod(
                service, "validateLatestQrSession", 296L, "301", "latest-token");

        assertNull(result);
    }

    @Test
    void readsLoginProxyFromCurrentQrSession() {
        DouYinServiceImpl service = new DouYinServiceImpl();
        ReflectionTestUtils.setField(service, "redisUtil", redisUtil);
        when(redisUtil.get("rich:proxyIp:token-1")).thenReturn("  session-proxy  ");

        String proxy = ReflectionTestUtils.invokeMethod(service, "getLoginSessionProxy", "token-1");

        assertEquals("session-proxy", proxy);
    }

    @Test
    void keepsSessionProxyForFirstProfileRequestThenRotates() {
        DouYinServiceImpl service = new DouYinServiceImpl();
        ReflectionTestUtils.setField(service, "brandUtils", brandUtils);
        when(brandUtils.getProxyIp("", true)).thenReturn("dynamic-proxy");

        String firstProxy = ReflectionTestUtils.invokeMethod(
                service, "selectUserDataProxy", "session-proxy", 0);
        String retryProxy = ReflectionTestUtils.invokeMethod(
                service, "selectUserDataProxy", "session-proxy", 1);

        assertEquals("session-proxy", firstProxy);
        assertEquals("dynamic-proxy", retryProxy);
    }

    @Test
    void skipsProxyForScheduledProfileLookup() {
        DouYinServiceImpl service = new DouYinServiceImpl();
        ReflectionTestUtils.setField(service, "brandUtils", brandUtils);

        String proxy = ReflectionTestUtils.invokeMethod(
                service, "selectUserDataProxy", null, 0, false);

        assertNull(proxy);
        verify(brandUtils, never()).getProxyIp(anyString(), anyBoolean());
    }

    @Test
    void loginConfirmedClaimsUnownedExistingAccount() throws Exception {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), RichBrandAccount.class);

        DouYinServiceImpl service = org.mockito.Mockito.spy(new DouYinServiceImpl());
        ReflectionTestUtils.setField(service, "richBrandAccountService", richBrandAccountService);
        ReflectionTestUtils.setField(service, "redisUtil", redisUtil);
        ReflectionTestUtils.setField(service, "userProfileAnalyzeUtil", userProfileAnalyzeUtil);

        RichBrandAccount profile = new RichBrandAccount();
        profile.setUserId("mxllxm");
        profile.setUserName("leetionm");
        profile.setAvatarUrl("https://example.com/avatar.jpg");
        profile.setFans(18L);
        when(redisUtil.get("rich:proxyIp:token-1")).thenReturn("session-proxy");
        doReturn(profile).when(service).getUserDataBySecUserId("sec-1", "session-proxy");

        RichBrandAccount existing = new RichBrandAccount();
        existing.setId(289L);
        existing.setPlatformType("DY");
        existing.setUserId("mxllxm");
        existing.setCreatedId(null);
        when(richBrandAccountService.list(any(Wrapper.class))).thenReturn(List.of(existing));
        when(richBrandAccountService.update(any(Wrapper.class))).thenReturn(true);

        JsonNode dataNode = objectMapper.readTree("""
                {
                  "data": {
                    "user_data": {
                      "user_id": "1468546599894583",
                      "sec_user_id": "sec-1"
                    }
                  },
                  "cookie": "new-cookie",
                  "security_sdk": {
                    "ec_privateKey": "private-key",
                    "ticket": "ticket-1",
                    "ts_sign": "signature-1"
                  }
                }
                """);

        R<Object> result = ReflectionTestUtils.invokeMethod(
                service, "handleLoginConfirmed", "", "old-cookie", "token-1", dataNode, 296L);

        assertEquals(200, result.getStatus());
        assertEquals(289L, ((Map<?, ?>) result.getResultBody()).get("accountId"));
        verify(richBrandAccountService, never()).save(any(RichBrandAccount.class));

        ArgumentCaptor<Wrapper<RichBrandAccount>> updateCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(richBrandAccountService).update(updateCaptor.capture());
        LambdaUpdateWrapper<RichBrandAccount> updateWrapper =
                (LambdaUpdateWrapper<RichBrandAccount>) updateCaptor.getValue();
        String sqlSet = updateWrapper.getSqlSet();
        assertTrue(sqlSet.contains("created_id"));
        assertTrue(sqlSet.contains("publish_status"));
        assertTrue(sqlSet.contains("task_status"));
        assertTrue(updateWrapper.getParamNameValuePairs().values().stream()
                .map(String::valueOf)
                .anyMatch(value -> value.contains("private-key")
                        && value.contains("ticket-1")
                        && value.contains("signature-1")));
        verify(userProfileAnalyzeUtil).submitAnalyzeForCurrentUser(296L);
    }

    @Test
    void loginConfirmedDoesNotUseFixedProxyWhenQrProxyExpired() throws Exception {
        DouYinServiceImpl service = org.mockito.Mockito.spy(new DouYinServiceImpl());
        ReflectionTestUtils.setField(service, "redisUtil", redisUtil);
        when(redisUtil.get("rich:proxyIp:expired-token")).thenReturn(null);

        JsonNode dataNode = objectMapper.readTree("""
                {
                  "data": {
                    "user_data": {
                      "user_id": "1468546599894583",
                      "sec_user_id": "sec-1"
                    }
                  }
                }
                """);

        R<Object> result = ReflectionTestUtils.invokeMethod(
                service, "handleLoginConfirmed", "", "old-cookie", "expired-token", dataNode, 296L);

        assertEquals(400, result.getStatus());
        assertEquals("登录成功，但代理会话已过期，请重新生成二维码登录", result.getResultMessage());
        verify(service, never()).getUserDataBySecUserId(anyString(), anyString());
    }
}
