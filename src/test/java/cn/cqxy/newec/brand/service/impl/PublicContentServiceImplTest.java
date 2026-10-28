package cn.cqxy.newec.brand.service.impl;

import cn.cqxy.newec.brand.entity.RichBrandContentPublic;
import cn.cqxy.newec.brand.entity.RichBrandContentPublicDetails;
import cn.cqxy.newec.brand.entity.RichBrandSysUser;
import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.brand.mapper.RichBrandContentPublicMapper;
import cn.cqxy.newec.brand.service.RichBrandAccountService;
import cn.cqxy.newec.brand.service.RichBrandContentPublicDetailsService;
import cn.cqxy.newec.common.base.response.R;
import cn.cqxy.newec.task.QueueTask.TaskQueueManager;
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

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PublicContentServiceImplTest {

    @Mock
    private RichBrandContentPublicMapper mapper;
    @Mock
    private RichBrandAccountService accountService;
    @Mock
    private RichBrandContentPublicDetailsService detailsService;
    @Mock
    private TaskQueueManager taskQueueManager;

    private PublicContentServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PublicContentServiceImpl(mapper);
        ReflectionTestUtils.setField(service, "baseMapper", mapper);
        ReflectionTestUtils.setField(service, "richBrandAccountService", accountService);
        ReflectionTestUtils.setField(service, "richBrandContentPublicDetailsService", detailsService);
        ReflectionTestUtils.setField(service, "taskQueueManager", taskQueueManager);

        RichBrandSysUser user = new RichBrandSysUser();
        user.setId(99L);
        user.setAccount("tester");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void imageRejectsMissingMediaBeforeQueryingAccounts() {
        HashMap<String, Object> params = baseParams();

        R<Object> result = service.publicImageTask(params);

        assertEquals(400, result.getStatus());
        assertEquals("缺少图片参数", result.getResultMessage());
        verify(accountService, never()).list(any(Wrapper.class));
        verify(mapper, never()).insert(any(RichBrandContentPublic.class));
    }

    @Test
    void selectedAccountsCreateDetailsInRequestedOrder() {
        allowPersistence();
        RichBrandAccount first = account(1L, "DY");
        RichBrandAccount second = account(2L, "KS");
        when(accountService.list(any(Wrapper.class))).thenReturn(new ArrayList<>(List.of(second, first)));
        HashMap<String, Object> params = imageParams();
        params.put("platformTypes", List.of("DY", "KS"));
        params.put("accountIds", List.of("1", "2"));

        R<Object> result = service.publicImageTask(params);

        assertEquals(200, result.getStatus());
        List<RichBrandContentPublicDetails> details = capturedDetails();
        assertEquals(List.of(1L, 2L), details.stream()
                .map(RichBrandContentPublicDetails::getAccountId)
                .toList());
        verify(taskQueueManager).submitTask(any(), any(), any(), any());
    }

    @Test
    void selectedAccountMismatchFailsBeforeWritingTask() {
        when(accountService.list(any(Wrapper.class))).thenReturn(List.of(account(1L, "DY")));
        HashMap<String, Object> params = imageParams();
        params.put("accountIds", List.of("1", "2"));

        R<Object> result = service.publicImageTask(params);

        assertEquals(400, result.getStatus());
        assertTrue(result.getResultMessage().contains("登录失效"));
        verify(mapper, never()).insert(any(RichBrandContentPublic.class));
        verify(taskQueueManager, never()).submitTask(any(), any(), any(), any());
    }

    @Test
    void legacyImageRequestKeepsAllResolvedAccounts() {
        allowPersistence();
        when(accountService.list(any(Wrapper.class)))
                .thenReturn(List.of(account(1L, "DY"), account(2L, "DY")));

        R<Object> result = service.publicImageTask(imageParams());

        assertEquals(200, result.getStatus());
        assertEquals(2, capturedDetails().size());
    }

    @Test
    void noEligibleAccountFailsBeforeWritingTask() {
        when(accountService.list(any(Wrapper.class))).thenReturn(List.of());

        R<Object> result = service.publicImageTask(imageParams());

        assertEquals(400, result.getStatus());
        assertTrue(result.getResultMessage().contains("未找到可发布账号"));
        verify(mapper, never()).insert(any(RichBrandContentPublic.class));
    }

    @Test
    void normalVideoKeepsOriginalUrl() {
        allowPersistence();
        when(accountService.list(any(Wrapper.class))).thenReturn(List.of(account(1L, "DY")));
        HashMap<String, Object> params = baseParams();
        params.put("videoUrl", "https://example.com/video.mp4");
        params.put("accountIds", List.of("1"));

        R<Object> result = service.publicVideoTask(params);

        assertEquals(200, result.getStatus());
        ArgumentCaptor<RichBrandContentPublic> captor = ArgumentCaptor.forClass(RichBrandContentPublic.class);
        verify(mapper).insert(captor.capture());
        assertEquals("https://example.com/video.mp4", captor.getValue().getSendPath());
        assertEquals(1, capturedDetails().size());
    }

    @Test
    void geoVideoKeepsMultipleUrlsAndCreatesMatchingDetails() {
        allowPersistence();
        when(accountService.list(any(Wrapper.class)))
                .thenReturn(List.of(account(1L, "DY"), account(2L, "DY")));
        HashMap<String, Object> params = baseParams();
        params.put("videoUrl", "https://example.com/one.mp4");
        params.put("videoUrls", List.of(
                "https://example.com/one.mp4",
                "https://example.com/two.mp4"));
        params.put("geoTaskId", "geo-1");

        R<Object> result = service.publicVideoTask(params);

        assertEquals(200, result.getStatus());
        ArgumentCaptor<RichBrandContentPublic> captor = ArgumentCaptor.forClass(RichBrandContentPublic.class);
        verify(mapper).insert(captor.capture());
        assertEquals("https://example.com/one.mp4,https://example.com/two.mp4",
                captor.getValue().getSendPath());
        assertEquals(2, capturedDetails().size());
    }

    private void allowPersistence() {
        when(mapper.insert(any(RichBrandContentPublic.class))).thenReturn(1);
    }

    private HashMap<String, Object> baseParams() {
        HashMap<String, Object> params = new HashMap<>();
        params.put("platformTypes", List.of("DY"));
        params.put("title", "发布验证");
        params.put("content", "发布验证内容");
        params.put("topics", List.of());
        return params;
    }

    private HashMap<String, Object> imageParams() {
        HashMap<String, Object> params = baseParams();
        params.put("images", List.of("https://example.com/image.jpg"));
        return params;
    }

    private RichBrandAccount account(Long id, String platformType) {
        RichBrandAccount account = new RichBrandAccount();
        account.setId(id);
        account.setCreatedId(99L);
        account.setPlatformType(platformType);
        account.setPublishStatus(1);
        account.setTaskStatus(1);
        return account;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private List<RichBrandContentPublicDetails> capturedDetails() {
        ArgumentCaptor<Collection> captor = ArgumentCaptor.forClass(Collection.class);
        verify(detailsService).saveBatch(captor.capture());
        return new ArrayList<>((Collection<RichBrandContentPublicDetails>) captor.getValue());
    }
}
