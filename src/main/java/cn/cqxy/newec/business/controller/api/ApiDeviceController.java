package cn.cqxy.newec.business.controller.api;

import cn.cqxy.newec.business.entity.ChatScriptLibrary;
import cn.cqxy.newec.business.entity.EcHkMsgThree;
import cn.cqxy.newec.business.mapper.UidDeviceMapper;
import cn.cqxy.newec.common.base.response.R;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api_client/device")
public class ApiDeviceController {
    @Resource
    private UidDeviceMapper uidDeviceMapper;
    /**
     * 获取话术
     * @param belong_uid
     * @param account_type
     * @return
     */
    @GetMapping("/get_chat_script")
    public R<Object> getTaskTime(@RequestParam(required = true) String belong_uid,
                                 @RequestParam(required = true) String account_type,
                                 @RequestParam(required = true) int is_three
    ) {
        if (is_three==1){
            EcHkMsgThree ecHkMsgThree = uidDeviceMapper.selectChatThree(
                    belong_uid,
                    account_type
            );
            return R.ok(ecHkMsgThree);
        }else if (is_three==0){
            ChatScriptLibrary chatScriptLibrary = uidDeviceMapper.selectChatOne(
                    belong_uid,
                    account_type
            );
            return R.ok(chatScriptLibrary);
        }
        return R.fail("错误的is_three");
    }
}

