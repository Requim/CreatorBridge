package cn.cqxy.newec.business.service;

import cn.cqxy.newec.business.dto.TypeUidRequest;
import cn.cqxy.newec.common.base.page.RequestPage;
import cn.cqxy.newec.common.base.response.R;
import java.util.List;
import java.util.Map;

public interface DeviceService {
    R<Object> getAllDevice();
    R<Object> getPageDevice(RequestPage<Map<String,Object>> requestParams);
    // 只查今天的
    R<Object> getDeviceAppAccount();
    R<Object> lookChatScriptLibrary(TypeUidRequest typeUidRequest);
    R<Object> lookChatScriptLibraryThree(TypeUidRequest typeUidRequest);
    R<Object> getKeyWordTask(TypeUidRequest typeUidRequest);
    R<Object> insertKeyWordTask(String account_type, String key_word);
    R<Object> deleteKeyWordTask(int katid);
    R<Object> getAllDeviceTask();
    R<Object> frontendReadDeviceMsgSync(List<String> device_id_list);
    R<Object> updateDeviceTask(String deviceId, String deviceTask);
    R<Object> updateAllDeviceTask(String deviceTask);
    R<Object> pageDeviceAndAccount(RequestPage<Map<String,Object>> requestParams);
    R<Object> insertScriptLibrary(String accountType, String chatScript);
    R<Object> insertScriptLibraryThree(String accountType, String part1, String part2, String part3);
    R<Object> deleteScript(int scriptAtid);
    R<Object> deleteScriptThree(String scriptAtid);
}
