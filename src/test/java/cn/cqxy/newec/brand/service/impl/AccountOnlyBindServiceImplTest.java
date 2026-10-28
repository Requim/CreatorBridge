package cn.cqxy.newec.brand.service.impl;

import cn.cqxy.newec.brand.entity.RichBrandSysUser;
import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.brand.service.DouYinService;
import cn.cqxy.newec.brand.service.RichBrandAccountService;
import cn.cqxy.newec.common.exception.ServiceException;
import cn.cqxy.newec.utils.UserProfileAnalyzeUtil;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountOnlyBindServiceImplTest {

    @Mock
    private RichBrandAccountService richBrandAccountService;
    @Mock
    private DouYinService douYinService;
    @Mock
    private UserProfileAnalyzeUtil userProfileAnalyzeUtil;

    private AccountOnlyBindServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AccountOnlyBindServiceImpl();
        ReflectionTestUtils.setField(service, "richBrandAccountService", richBrandAccountService);
        ReflectionTestUtils.setField(service, "douYinService", douYinService);
        ReflectionTestUtils.setField(service, "userProfileAnalyzeUtil", userProfileAnalyzeUtil);

        RichBrandSysUser user = new RichBrandSysUser();
        user.setId(10L);
        user.setAccount("tester");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void onlyBindCreatesDeduplicatedAccounts() {
        when(richBrandAccountService.getOne(any(Wrapper.class), eq(false))).thenReturn(null);
        when(richBrandAccountService.save(any(RichBrandAccount.class))).thenReturn(true);
        when(douYinService.getUserDataByUid(eq("111"), eq(""))).thenReturn(buildDouyinProfile("111", "真实昵称", "https://example.com/a.jpg"));

        List<RichBrandAccount> accounts = service.onlyBind("DY", "111, 222\n111\uFF0C333");

        assertEquals(3, accounts.size());
        assertEquals(List.of("111", "222", "333"),
                accounts.stream().map(RichBrandAccount::getUserId).toList());

        ArgumentCaptor<RichBrandAccount> captor = ArgumentCaptor.forClass(RichBrandAccount.class);
        verify(richBrandAccountService, times(3)).save(captor.capture());
        RichBrandAccount firstSaved = captor.getAllValues().get(0);
        assertEquals("DY", firstSaved.getPlatformType());
        assertEquals("真实昵称", firstSaved.getUserName());
        assertEquals("111", firstSaved.getUserId());
        assertEquals("https://example.com/a.jpg", firstSaved.getAvatarUrl());
        assertEquals(0, firstSaved.getPublishStatus());
        assertEquals(0, firstSaved.getTaskStatus());
        assertEquals("", firstSaved.getCookie());
        assertEquals(10L, firstSaved.getCreatedId());
        verify(userProfileAnalyzeUtil).submitAnalyzeForCurrentUser(10L);
    }

    @Test
    void onlyBindReturnsExistingAccountWithoutSavingAgain() {
        RichBrandAccount existing = new RichBrandAccount();
        existing.setId(1L);
        existing.setPlatformType("DY");
        existing.setUserId("111");
        existing.setUserName("111");

        when(richBrandAccountService.getOne(any(Wrapper.class), eq(false))).thenReturn(existing);
        when(douYinService.getUserDataByUid(eq("111"), eq("")))
                .thenReturn(buildDouyinProfile("111", "真实昵称", "https://example.com/a.jpg"));

        List<RichBrandAccount> accounts = service.onlyBind("DY", "111");

        assertEquals(1, accounts.size());
        assertSame(existing, accounts.get(0));
        assertEquals("真实昵称", existing.getUserName());
        assertEquals("https://example.com/a.jpg", existing.getAvatarUrl());
        verify(richBrandAccountService, never()).save(any(RichBrandAccount.class));
        verify(richBrandAccountService).updateById(any(RichBrandAccount.class));
        verify(userProfileAnalyzeUtil).submitAnalyzeForCurrentUser(10L);
    }

    @Test
    void onlyBindDoesNotUseIdAsNicknameWhenProfileNameEqualsInputId() {
        when(richBrandAccountService.getOne(any(Wrapper.class), eq(false))).thenReturn(null);
        when(richBrandAccountService.save(any(RichBrandAccount.class))).thenReturn(true);
        when(douYinService.getUserDataByUid(eq("111"), eq("")))
                .thenReturn(buildDouyinProfile("111", "111", "https://example.com/a.jpg"));

        service.onlyBind("DY", "111");

        ArgumentCaptor<RichBrandAccount> captor = ArgumentCaptor.forClass(RichBrandAccount.class);
        verify(richBrandAccountService).save(captor.capture());
        assertEquals("111", captor.getValue().getUserId());
        assertNull(captor.getValue().getUserName());
        verify(userProfileAnalyzeUtil).submitAnalyzeForCurrentUser(10L);
    }

    @Test
    void onlyBindFallsBackToSecUserIdForDouyinProfile() {
        when(richBrandAccountService.getOne(any(Wrapper.class), eq(false))).thenReturn(null);
        when(richBrandAccountService.save(any(RichBrandAccount.class))).thenReturn(true);
        when(douYinService.getUserDataByUid(eq("sec-111"), eq(""))).thenReturn(null);
        when(douYinService.getUserDataByShortId(eq("sec-111"))).thenReturn(null);
        when(douYinService.getUserDataBySecUserId(eq("sec-111")))
                .thenReturn(buildDouyinProfile("98181619065", "真实昵称", "https://example.com/sec.jpg"));

        service.onlyBind("DY", "sec-111");

        ArgumentCaptor<RichBrandAccount> captor = ArgumentCaptor.forClass(RichBrandAccount.class);
        verify(richBrandAccountService).save(captor.capture());
        assertEquals("真实昵称", captor.getValue().getUserName());
        assertEquals("https://example.com/sec.jpg", captor.getValue().getAvatarUrl());
        assertEquals("sec-111", captor.getValue().getUserId());
    }

    @Test
    void onlyBindRejectsUnsupportedPlatform() {
        assertThrows(ServiceException.class, () -> service.onlyBind("WX", "111"));
    }

    @Test
    void unbindRemovesExistingAccounts() {
        RichBrandAccount first = new RichBrandAccount();
        first.setId(1L);
        first.setPlatformType("DY");
        first.setUserId("111");

        RichBrandAccount second = new RichBrandAccount();
        second.setId(2L);
        second.setPlatformType("DY");
        second.setUserId("222");

        when(richBrandAccountService.list(any(Wrapper.class))).thenReturn(List.of(first, second));
        when(richBrandAccountService.removeBatchByIds(List.of(1L, 2L))).thenReturn(true);

        List<RichBrandAccount> accounts = service.unbind("DY", "111,222");

        assertEquals(List.of("111", "222"), accounts.stream().map(RichBrandAccount::getUserId).toList());
        verify(richBrandAccountService).removeBatchByIds(List.of(1L, 2L));
        verify(userProfileAnalyzeUtil).submitAnalyzeForCurrentUser(10L);
    }

    private RichBrandAccount buildDouyinProfile(String userId, String userName, String avatarUrl) {
        RichBrandAccount account = new RichBrandAccount();
        account.setUserId(userId);
        account.setUserName(userName);
        account.setAvatarUrl(avatarUrl);
        account.setFans(100L);
        return account;
    }
}
