package cn.cqxy.newec.business.service.impl;

import cn.cqxy.newec.business.dto.KeyWordTaskSummary;
import cn.cqxy.newec.business.dto.TypeUidRequest;
import cn.cqxy.newec.business.dto.ReplyCountDto;
import cn.cqxy.newec.business.entity.ChatScriptLibrary;
import cn.cqxy.newec.business.entity.EcHkMsgThree;
import cn.cqxy.newec.business.entity.UidAppAccountSendRecord;
import cn.cqxy.newec.business.entity.UidDevice;
import cn.cqxy.newec.business.mapper.UidDeviceMapper;
import cn.cqxy.newec.business.service.DeviceService;
import cn.cqxy.newec.business.vo.EcHkMsgThreeVo;
import cn.cqxy.newec.business.vo.UidDeviceVo;
import cn.cqxy.newec.common.base.page.Pagination;
import cn.cqxy.newec.common.base.page.RequestPage;
import cn.cqxy.newec.common.base.response.BaseEnums;
import cn.cqxy.newec.utils.RedisUtil;
import cn.cqxy.newec.business.vo.ChatScriptLibraryVo;
import cn.cqxy.newec.business.vo.DeviceMsgVo;
import cn.cqxy.newec.common.base.response.R;
import cn.cqxy.newec.utils.SecurityUtil;
import cn.cqxy.newec.utils.SnowFlake;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
public class DeviceServiceImpl implements DeviceService {
    @Resource
    private RedisUtil redisUtil;
    @Resource
    private UidDeviceMapper uidDeviceMapper;

    @Override
    public R<Object> getAllDevice() {
        List<UidDevice> uidDevices = uidDeviceMapper.selectDeviceByUid(SecurityUtil.getCurrentUserAccount());
        if (uidDevices != null && !uidDevices.isEmpty()) {
            return R.ok(uidDevices);
        }
        return R.fail("查询失败或无数据");
    }

    public R<Object> getPageDevice(RequestPage<Map<String,Object>> requestParams) {
        Pagination pagination = requestParams.getPagination();
        //Map<String, Object> filter = requestParams.getFilter();
        Page<UidDevice> page = new Page<>(pagination.getPage(), pagination.getSize());
        Page<UidDevice> pageRes = uidDeviceMapper.selectPageUidDevicePage(page, SecurityUtil.getCurrentUserAccount());
        HashMap<String, Object> resultMap = new HashMap<>();
        resultMap.put("total", pageRes.getTotal());
        resultMap.put("totalPage", pageRes.getPages());
        resultMap.put("page", pageRes.getCurrent());
        resultMap.put("size", pageRes.getSize());
        resultMap.put("list", pageRes.getRecords());
        return R.ok(resultMap);
    }



    @Override
    public R<Object> getDeviceAppAccount() {
        LocalDate today = LocalDate.now();
        Date todayStart = Date.from(today.atStartOfDay(ZoneId.systemDefault()).toInstant());
        List<UidAppAccountSendRecord> uidAppAccountSendRecords = uidDeviceMapper.selectUidAppAccountSendRecordByUid(todayStart, SecurityUtil.getCurrentUserAccount());
        if (uidAppAccountSendRecords != null && !uidAppAccountSendRecords.isEmpty()) {
            return R.ok(uidAppAccountSendRecords);
        }
        return R.fail("查询失败或无数据");
    }


    @Override
    public R<Object> lookChatScriptLibrary(TypeUidRequest typeUidRequest) {
        String uid = SecurityUtil.getCurrentUserAccount();
        // 1. 查脚本列表
        List<ChatScriptLibrary> scripts = uidDeviceMapper.selectPageByCondition(
                uid,
                typeUidRequest.getAccount_type(),
                typeUidRequest.getLimit(),
                (typeUidRequest.getPage()-1)* typeUidRequest.getLimit()
        );
        if (scripts.isEmpty()) {
            return R.ok(Collections.emptyList());
        }

        List<Integer> scriptAtids = scripts.stream()
                .map(ChatScriptLibrary::getScriptAtid)
                .collect(Collectors.toList());

        List<ReplyCountDto> replyCounts = scriptAtids.isEmpty()
                ? Collections.emptyList()
                : uidDeviceMapper.selectReplyCounts(uid, scriptAtids);

        Map<Integer, Long> replyCountMap = replyCounts.stream()
                .collect(Collectors.toMap(
                        ReplyCountDto::getScriptAtid,
                        ReplyCountDto::getReplyCount,
                        (v1, v2) -> v2,
                        HashMap::new
                ));

        List<ChatScriptLibraryVo> results = scripts.stream().map(script -> {
            ChatScriptLibraryVo vo = new ChatScriptLibraryVo();
            vo.setScriptAtid(script.getScriptAtid());
            vo.setBelongUid(script.getBelongUid());
            vo.setAccountType(script.getAccountType());
            vo.setCreateTime(script.getCreateTime());
            vo.setUpMan(script.getUpMan());
            vo.setGetCount(script.getGetCount());
            vo.setIsDelete(script.getIsDelete());
            vo.setChatScript(script.getChatScript());

            Long replyCount = replyCountMap.getOrDefault(script.getScriptAtid(), 0L);
            vo.setReplyCount(replyCount);

            int sendCount = Optional.ofNullable(script.getGetCount()).orElse(1);
            double ratio = (double) replyCount / sendCount;
            vo.setReplyRate(String.format("%.2f%%", ratio * 100));

            return vo;
        }).collect(Collectors.toList());

        Map<String, Object> data = new HashMap<>();
        data.put("data", results);
        data.put("length", uidDeviceMapper.countByCondition(uid, typeUidRequest.getAccount_type()));

        return R.ok(data);
    }

    @Override
    public R<Object> lookChatScriptLibraryThree(TypeUidRequest typeUidRequest) {
        String uid = SecurityUtil.getCurrentUserAccount();
        // 1. 查脚本列表
        List<EcHkMsgThree> scripts = uidDeviceMapper.selectPageByConditionThree(
                uid,
                typeUidRequest.getAccount_type(),
                typeUidRequest.getLimit(),
                (typeUidRequest.getPage()-1)* typeUidRequest.getLimit()
        );
        if (scripts.isEmpty()) {
            return R.ok(Collections.emptyList());
        }

//        List<String> scriptAtids = scripts.stream()
//                .map(EcHkMsgThree::getScriptAtid)
//                .collect(Collectors.toList());

// TODO 现在没有这东西，不知道三段式怎么统计

//        List<ReplyCountDto> replyCounts = scriptAtids.isEmpty()
//                ? Collections.emptyList()
//                : uidDeviceMapper.selectReplyCounts(uid, scriptAtids);
//
//        Map<Integer, Long> replyCountMap = replyCounts.stream()
//                .collect(Collectors.toMap(
//                        ReplyCountDto::getScriptAtid,
//                        ReplyCountDto::getReplyCount,
//                        (v1, v2) -> v2,
//                        HashMap::new
//                ));

        List<EcHkMsgThreeVo> results = scripts.stream().map(script -> {
            EcHkMsgThreeVo vo = new EcHkMsgThreeVo();
            vo.setScriptAtid(script.getScriptAtid());
            vo.setBelongUid(script.getBelongUid());
            vo.setAccountType(script.getAccountType());
            vo.setCreateTime(script.getCreateTime());
            vo.setGetCount(script.getGetCount());
            vo.setIsDelete(script.getIsDelete());
            vo.setPart1(script.getPart1());
            vo.setPart2(script.getPart2());
            vo.setPart3(script.getPart3());

//            Long replyCount = replyCountMap.getOrDefault(script.getScriptAtid(), 0L);
//            vo.setReplyCount(replyCount);
            vo.setReplyCount(0L);

            int sendCount = Optional.ofNullable(script.getGetCount()).orElse(1);
//            double ratio = (double) replyCount / sendCount;
            if (sendCount == 0) {
                vo.setReplyRate("0.00%");
            }else {
                double ratio = (double) 0 / sendCount;
                vo.setReplyRate(String.format("%.2f%%", ratio * 100));
            }


            return vo;
        }).collect(Collectors.toList());

        Map<String, Object> data = new HashMap<>();
        data.put("data", results);
        data.put("length", uidDeviceMapper.countByConditionThree(uid, typeUidRequest.getAccount_type()));

        return R.ok(data);
    }

    @Override
    public R<Object> getKeyWordTask(TypeUidRequest typeUidRequest) {
        String uid = SecurityUtil.getCurrentUserAccount();
        List<KeyWordTaskSummary> key_tasks = uidDeviceMapper.selectKeyWordTask(
                uid,
                typeUidRequest.getAccount_type(),
                typeUidRequest.getLimit(),
                (typeUidRequest.getPage()-1)*typeUidRequest.getLimit()
        );
        String redisKey = "rich:KeyWordTask:" + uid + ":" + typeUidRequest.getAccount_type();
        Object obj = redisUtil.get(redisKey);
        int len;
        if (obj == null) {
            len = uidDeviceMapper.countKeyWordTask(uid, typeUidRequest.getAccount_type());
            redisUtil.set(redisKey, len, 10, TimeUnit.MINUTES);
        }else
            len = (Integer) obj;

        Map<String, Object> data = new HashMap<>();
        data.put("data", key_tasks);
        data.put("length", len);
        return R.ok(data);
    }

    @Override
    public R<Object> insertKeyWordTask(String accountType, String keyWord) {
        if (uidDeviceMapper.checkKeyWordExists(SecurityUtil.getCurrentUserAccount(),accountType,keyWord)==1)
            return R.fail("关键词已存在");
        if (uidDeviceMapper.insertKeyWordTask(SecurityUtil.getCurrentUserAccount(),accountType,keyWord) == 0)
            return R.fail("插入失败");
        return R.ok();
    }

    @Override
    public R<Object> deleteKeyWordTask(int katid) {
        if (uidDeviceMapper.deleteKeyWord(katid)==0)
            return R.fail("删除失败");
        return R.ok();
    }

    @Override
    public R<Object> getAllDeviceTask() {
        String key = "rich:alldevicetask:"+SecurityUtil.getCurrentUserAccount();
        if (redisUtil.hasKey(key)){
            return R.ok(redisUtil.get(key));
        }
        return R.fail("没找到全局配置");
    }

    @Override
    public R<Object> frontendReadDeviceMsgSync(List<String> deviceIdList) {
        if (deviceIdList == null || deviceIdList.isEmpty()) {
            return R.ok(Map.of("read", List.of(), "set_is_read", 0));
        }

        // 1. 查询
        List<DeviceMsgVo> readList = uidDeviceMapper.selectFrontendMsgByDeviceIds(deviceIdList);

        // 2. 更新已读状态
        int updatedRows = uidDeviceMapper.updateToFrontendIsRead(deviceIdList);

        // 3. 构造返回结果（与 Python 返回结构一致）
        Map<String, Object> result = new HashMap<>();
        result.put("read", readList);
        result.put("set_is_read", updatedRows);

        return R.ok(result);
    }

    @Override
    public R<Object> updateDeviceTask(String deviceId, String deviceTask) {
        if (uidDeviceMapper.updateDeviceTask(deviceId, deviceTask) == 0){
            R.fail("找不到对应的项目");
        }
        Map<String, String> res = new  HashMap<String, String>();
        res.put("msg", "更新成功");
        return R.ok(res);
    }

    @Override
    public R<Object> updateAllDeviceTask(String deviceTask) {
        if (uidDeviceMapper.updateAllDeviceTask(SecurityUtil.getCurrentUserAccount(), deviceTask) == 0){
            return R.fail("更新失败");
        }
        String key = "rich:alldevicetask:"+SecurityUtil.getCurrentUserAccount();
        redisUtil.set(key,deviceTask,1, TimeUnit.DAYS);
        return R.ok();
    }

    /**
     * 分页查询设备列表和账号列表
     * @param requestParams
     * @return
     */
    public R<Object> pageDeviceAndAccount(RequestPage<Map<String,Object>> requestParams){
        Pagination pagination = requestParams.getPagination();
        Map<String, Object> filter = requestParams.getFilter();
        String accountType="",taskId="";
        if (filter != null && !filter.isEmpty()) {
            accountType = (String) filter.get("accountType");
            taskId = (String) filter.get("taskId");
        }

        if (StrUtil.isBlank(accountType) || StrUtil.isBlank(taskId)){
            return R.fail(BaseEnums.FAILURE_PARAMS,"请选择设备类型和任务");
        }
        LambdaQueryWrapper<UidDevice> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(UidDevice::getUid, SecurityUtil.getCurrentUserAccount());
        Page<UidDeviceVo> page = new Page<>(pagination.getPage(), pagination.getSize());
        Page<UidDeviceVo> pageRes = uidDeviceMapper.selectPageHookTaskConfigUidDevicePage(page,taskId, SecurityUtil.getCurrentUserAccount());
        HashMap<String, Object> resultMap = new HashMap<>();
        resultMap.put("total", pageRes.getTotal());
        resultMap.put("totalPage", pageRes.getPages());
        resultMap.put("page", pageRes.getCurrent());
        resultMap.put("size", pageRes.getSize());
        List<HashMap<String, Object>> list = new ArrayList<HashMap<String, Object>>();
        for (UidDeviceVo item : pageRes.getRecords()){
            HashMap<String, Object> map = new HashMap<String, Object>();
//            if (StrUtil.isNotBlank(item.getDeviceStatus()) && item.getDeviceStatus().equals("0")){
//                if (StrUtil.isBlank(item.getMsgToFrontend())){
//                    item.setDeviceStatus("1");
//                }else {
//                    JSONObject jsonObject = JSONUtil.parseObj(item.getMsgToFrontend());
//                    Boolean object = jsonObject.getBool("device_server_ok");
//                    if (!object) {
//                        item.setDeviceStatus("1");
//                    }
//                }
//            }
            map.put("device", item);
            List<UidAppAccountSendRecord> uidAppAccountSendRecords = uidDeviceMapper.selectUidAppAccountSendRecordByDeviceId(SecurityUtil.getCurrentUserAccount(),item.getDeviceId(), accountType);
            map.put("accounts",uidAppAccountSendRecords);
            list.add(map);
        }
        resultMap.put("list", list);
        return R.ok(resultMap);
    }

    @Override
    public R<Object> insertScriptLibrary(String accountType, String chatScript) {
        if (uidDeviceMapper.checkScriptExists(SecurityUtil.getCurrentUserAccount(),accountType,chatScript)==1)
            return R.fail("话术已存在");
        if (uidDeviceMapper.insertScriptLibrary(SecurityUtil.getCurrentUserAccount(),accountType,chatScript,SecurityUtil.getCurrentUserName()) == 0)
            return R.fail("插入失败");
        return R.ok();
    }

    @Override
    public R<Object> insertScriptLibraryThree(String accountType, String part1, String part2, String part3) {
        // 三段式不写查重
        if (uidDeviceMapper.insertScriptLibraryThree("t"+SnowFlake.nextIdStr(),SecurityUtil.getCurrentUserAccount(),accountType,part1,part2,part3) == 0)
            return R.fail("插入失败");
        return R.ok();
    }

    @Override
    public R<Object> deleteScript(int scriptAtid) {
        if (uidDeviceMapper.deleteScript(scriptAtid) == 0)
            return R.fail("删除失败");
        return R.ok();
    }

    @Override
    public R<Object> deleteScriptThree(String scriptAtid) {
        if (uidDeviceMapper.deleteScriptThree(scriptAtid) == 0)
            return R.fail("删除失败");
        return R.ok();
    }
}
