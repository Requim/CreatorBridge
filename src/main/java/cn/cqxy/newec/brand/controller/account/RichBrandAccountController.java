package cn.cqxy.newec.brand.controller.account;

import cn.cqxy.newec.common.base.mvc.BaseController;
import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.brand.service.RichBrandAccountService;

import cn.cqxy.newec.brand.vo.account.RichBrandAccountVo;
import cn.cqxy.newec.common.base.response.R;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


/**
 * 品宣账号矩阵表(RichBrandAccount)表控制层
 *
 * @author makejava
 * @since 2025-12-22 22:34:33
 */
@RestController
@RequestMapping("/brand/account/richBrandAccount")
public class RichBrandAccountController extends BaseController<RichBrandAccount, RichBrandAccountVo,RichBrandAccountService> {
   
   public RichBrandAccountController(RichBrandAccountService service) {
        super(service);
    }
    @GetMapping("/statistics")
    public R< HashMap<String, Object>> statistics() {
        return R.ok(service.statistics());
    }

    /**
     * 统计每个平台能发布的账号数
     * @return
     */
    @GetMapping("/getPlatformPublishAccountCount")
    public R<List<HashMap<String, Object>>> getPlatformPublishAccountCount() {
        return R.ok(service.getPlatformPublishAccountCount(null,new ArrayList<>()));
    }

    @PostMapping("/getPublishAccountCountByPlatform")
    public R<List<HashMap<String, Object>>> getPublishAccountCountByPlatform(@RequestBody(required = false) List<String> platformTypes) {
        return R.ok(service.getPlatformPublishAccountCount(null,platformTypes));
    }

    @GetMapping("/getAccountByCurrentId")
    public R<List<Map<String, Object>>> getAccountByCurrentId() {
        return R.ok(service.getAccountByCurrentId());
    }

}

