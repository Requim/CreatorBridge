package cn.cqxy.newec.brand.controller.account;

import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.brand.service.DouYinService;
import cn.cqxy.newec.common.base.response.R;
import cn.hutool.core.util.StrUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;

/**
 * 宣品账号矩阵-快手
 * @author 12515
 * @version 1.0
 * @description: TODO
 */
@Slf4j
@RestController
@RequestMapping("/brand/account/douyin")
public class DouYinController {

    @Resource
    private DouYinService douYinService;
    //获取二维码
    @RequestMapping("/getLoginQrCode")
    public R<Object> getLoginQrCode(@RequestParam (required = false)String accountId) {
        return douYinService.getLoginQrCode(accountId);
    }

    @PostMapping("/checkScan")
    public R<Object> checkScan(
            @RequestParam (required = false)String accountId,
            @RequestParam String cookie,
            @RequestParam String token,
            @RequestParam(required = false) String pwd) {

        if (StrUtil.isBlank(cookie) ||  StrUtil.isBlank(token) ) {
            return R.fail("参数错误");
        }
        return  douYinService.checkScan(accountId,cookie, token, pwd);

    }

    @PostMapping("/sendVerifyCode")
    public R<Object> sendVerifyCode(@RequestBody HashMap<String,String> reqData)  {
        try {
            return douYinService.sendVerifyCode(reqData);
        } catch (Exception e) {
            log.error("sendVerifyCode error: {}", e.getMessage());
            return R.fail("错误");
        }
    }

    @PostMapping("/verifyCode")
    public R<Object> verifyCode(@RequestBody HashMap<String,String> reqData)  {
        try {
            return douYinService.verifyCode(reqData);
        } catch (Exception e) {
            log.error("verifyCode error: {}", e.getMessage());
            return R.fail("错误");
        }
    }
    /**
     * 发布内容时，发送验证码
     * @param reqData
     * @return
     */
    @PostMapping("/publicSendVerifyCode")
    public R<Object> publicSendVerifyCode(@RequestBody HashMap<String,String> reqData)  {
        try {
            return douYinService.publicSendVerifyCode(reqData);
        } catch (Exception e) {
            log.error("publicSendVerifyCode error: {}", e.getMessage());
            return R.fail("错误");
        }
    }

    /**
     * 发布内容时，校验验证码
     * @param reqData
     * @return
     */
    @PostMapping("/publicVerifyCode")
    public R<Object> publicVerifyCode(@RequestBody HashMap<String,String> reqData)  {
        try {
            return douYinService.publicVerifyCode(reqData);
        } catch (Exception e) {
            log.error("publicVerifyCode error: {}", e.getMessage());
            return R.fail("错误");
        }
    }


    @PostMapping("/getUserDataByUid")
    public R<Object> getUserDataByUid()  {
        RichBrandAccount userDataByUid = douYinService.getUserDataByUid("95173362874", "");
        return R.ok(userDataByUid);
    }
}
