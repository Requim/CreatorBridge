package cn.cqxy.newec.brand.controller.account;

import cn.cqxy.newec.brand.service.XiaoHongShuService;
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
@RequestMapping("/brand/account/xhs")
public class XiaoHongShuController {

    @Resource
    private XiaoHongShuService xiaoHongShuService;
    //获取二维码
    @RequestMapping("/getLoginQrCode")
    public R<Object> getLoginQrCode(@RequestParam (required = false)String accountId) {
        return xiaoHongShuService.getLoginQrCode(accountId);
    }

    @PostMapping("/checkScan")
    public R<Object> checkScan(
            @RequestParam (required = false)String accountId,
            @RequestParam String cookie,
            @RequestParam String qrId,
            @RequestParam String code) {

        if (StrUtil.isBlank(cookie) ||  StrUtil.isBlank(qrId) ||  StrUtil.isBlank(code) ) {
            return R.fail("参数错误");
        }
        return  xiaoHongShuService.checkScan(accountId,cookie, qrId, code);

    }

    @PostMapping("/captchaInit")
    public R<Object> captchaInit(@RequestBody HashMap<String,String> reqData)  {
        try {
            return xiaoHongShuService.captchaInit(reqData);
        } catch (Exception e) {
            log.error("captchaInit error: {}", e.getMessage());
            return R.fail("错误");
        }
    }

    @PostMapping("/queryCaptcha")
    public R<Object> queryCaptcha(@RequestBody HashMap<String,String> reqData)  {
        try {
            return xiaoHongShuService.queryCaptcha(reqData);
        } catch (Exception e) {
            log.error("queryCaptcha error: {}", e.getMessage());
            return R.fail("错误");
        }
    }
}
