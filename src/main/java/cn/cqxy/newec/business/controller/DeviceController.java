package cn.cqxy.newec.business.controller;


import cn.cqxy.newec.business.dto.TypeUidRequest;
import cn.cqxy.newec.common.base.page.RequestPage;
import cn.cqxy.newec.common.base.response.R;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;
import cn.cqxy.newec.business.service.DeviceService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/business/device")
public class DeviceController {
    private static final Logger log = LoggerFactory.getLogger(DeviceController.class);
    private final DeviceService service;
    public DeviceController(DeviceService service) {
        this.service = service;
    }

    @ResponseBody
    @RequestMapping(value = "/get_all_device", method = RequestMethod.GET)
    public R<Object> getAllDevice() {
        return service.getAllDevice();
    }

    @ResponseBody
    @RequestMapping(value = "/get_all_page_device", method = RequestMethod.POST)
    public R<Object> getAllPageDevice(@RequestBody RequestPage<Map<String,Object>> requestParams) {
        return service.getPageDevice(requestParams);
    }

    @ResponseBody
    @RequestMapping(value = "/get_all_device_task", method = RequestMethod.GET)
    public R<Object> getAllDeviceTask() {
        return service.getAllDeviceTask();
    }

    @ResponseBody
    @RequestMapping(value = "/get_device_account", method = RequestMethod.GET)
    public R<Object> getDeviceAppAccount() {
        return service.getDeviceAppAccount();
    }


    @ResponseBody
    @RequestMapping(value = "/look_chat_script_library")
    public R<Object> lookChatScriptLibrary(@Valid @RequestBody TypeUidRequest typeUidRequest) {
        return service.lookChatScriptLibrary(typeUidRequest);
    }

    @ResponseBody
    @RequestMapping(value = "/look_chat_script_library_three")
    public R<Object> lookChatScriptLibraryThree(@Valid @RequestBody TypeUidRequest typeUidRequest) {
        return service.lookChatScriptLibraryThree(typeUidRequest);
    }

    @ResponseBody
    @RequestMapping(value = "/get_keyword_task")
    public R<Object> getKeyWordTask(@Valid @RequestBody TypeUidRequest typeUidRequest) {
        return service.getKeyWordTask(typeUidRequest);
    }

    @ResponseBody
    @RequestMapping(value = "/insert_keyword_task")
    public R<Object> insertKeyWordTask(@RequestBody Map<String, Object> payload) {
        String account_type = (String) payload.get("account_type");
        String key_word = (String) payload.get("key_word");
        return service.insertKeyWordTask(account_type,key_word);
    }

    @ResponseBody
    @RequestMapping(value = "/frotend_read_device_msg_sync")
    public R<Object> frontendReadDeviceMsgSync(@RequestBody Map<String, Object> payload) {
        List<String> deviceIdList = (List<String>) payload.get("device_id_list");
        return service.frontendReadDeviceMsgSync(deviceIdList);
    }

    @ResponseBody
    @RequestMapping(value = "/update_device_task")
    public R<Object> updateDeviceTask(@RequestBody Map<String, Object> payload) {
        String deviceId = (String) payload.get("device_id");
        String deviceTask = (String) payload.get("device_task");
        return service.updateDeviceTask(deviceId, deviceTask);
    }

    @ResponseBody
    @RequestMapping(value = "/update_all_device_task")
    public R<Object> updateAllDeviceTask(@RequestBody Map<String, Object> payload) {
        String deviceTask = (String) payload.get("device_task");
        return service.updateAllDeviceTask(deviceTask);
    }

    /**
     * 分页获取种草任务设备列表和账号
     * @param requestParams
     * @return
     */
    @ResponseBody
    @RequestMapping(value = "/page_device_and_account")
    public R<Object> pageDeviceAndAccount(@RequestBody RequestPage<Map<String,Object>> requestParams) {
        return service.pageDeviceAndAccount(requestParams);
    }

    @ResponseBody
    @RequestMapping(value = "/insert_chat_script_library")
    public R<Object> insertScriptLibrary(@RequestBody Map<String, Object> payload) {
        String accountType = (String) payload.get("account_type");
        String chatScript = (String) payload.get("chat_script");
        return service.insertScriptLibrary(accountType, chatScript);
    }

    @ResponseBody
    @RequestMapping(value = "/insert_chat_script_library_three")
    public R<Object> insertScriptLibraryThree(@RequestBody Map<String, Object> payload) {
        String accountType = (String) payload.get("account_type");
        String part1 = (String) payload.get("part1");
        String part2 = (String) payload.get("part2");
        String part3 = (String) payload.get("part3");
        return service.insertScriptLibraryThree(accountType, part1, part2, part3);
    }

    @ResponseBody
    @RequestMapping(value = "/delete_script")
    public R<Object> deleteScript(@RequestBody Map<String, Object> payload) {
        String script_atid = (String) payload.get("script_atid");
        try {
            int id = Integer.parseInt(script_atid);
            return service.deleteScript(id);
        }catch (NumberFormatException e){
            if (script_atid.length() == 20 && script_atid.startsWith("t"))
                return service.deleteScriptThree(script_atid);
            return R.fail("请传入正确的script_atid");
        }catch (Exception e){
            e.printStackTrace();
            log.error(e.getMessage());
            return R.fail("未知错误："+e.getMessage());
        }
    }

    @ResponseBody
    @RequestMapping(value = "/del_keyword_task")
    public R<Object> deleteKeyWordTask(@RequestBody Map<String, Object> payload) {
        String katid = (String) payload.get("katid");
        try {
            int id = Integer.parseInt(katid);
            return service.deleteKeyWordTask(id);
        }catch (NumberFormatException e){
            return R.fail("请传入正确的script_atid");
        }catch (Exception e){
            e.printStackTrace();
            log.error(e.getMessage());
            return R.fail("未知错误："+e.getMessage());
        }
    }
}
