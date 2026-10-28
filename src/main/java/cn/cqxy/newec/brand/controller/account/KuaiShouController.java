package cn.cqxy.newec.brand.controller.account;

import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.brand.service.KuaiShouService;
import cn.cqxy.newec.common.base.response.R;
import cn.hutool.core.util.StrUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 宣品账号矩阵-快手
 * @author 12515
 * @version 1.0
 * @description: TODO
 */
@Slf4j
@RestController
@RequestMapping("/brand/account/kuaishou")
public class KuaiShouController {

    @Resource
    private KuaiShouService kuaiShouService;
    //获取二维码
    @RequestMapping("/getLoginQrCode")
    public R<Object> getLoginQrCode(@RequestParam (required = false)String accountId) {
        return kuaiShouService.getLoginQrCode(accountId);
    }

    @PostMapping("/checkScan")
    public R<Object> checkScan(
            @RequestParam (required = false)String accountId,
            @RequestParam String qrLoginToken,
            @RequestParam String qrLoginSignature) {

        if (StrUtil.isBlank(qrLoginToken) ||  StrUtil.isBlank(qrLoginSignature) ) {
            return R.fail("参数错误");
        }
        return  kuaiShouService.checkScan(accountId,qrLoginToken, qrLoginSignature);

    }

    @PostMapping("/checkLogin")
    public R<Object> checkLogin(
            @RequestParam (required = false)String accountId,
            @RequestParam String cookie)  {

        if ( StrUtil.isBlank(cookie) ) {
            return R.fail("参数错误");
        }

        RichBrandAccount richBrandAccount = null;
        try {
            richBrandAccount = kuaiShouService.checkLogin(accountId, cookie);
        } catch (Exception e) {
            log.error("checkLogin error: {}", e.getMessage());
            return R.fail("错误");
        }
        return R.ok(richBrandAccount);

    }
}
