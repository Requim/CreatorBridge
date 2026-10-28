package cn.cqxy.newec.brand.controller.account;

import cn.cqxy.newec.brand.bo.account.AccountOnlyBindRequest;
import cn.cqxy.newec.brand.entity.account.RichBrandAccount;
import cn.cqxy.newec.brand.service.AccountOnlyBindService;
import cn.cqxy.newec.common.base.response.BaseEnums;
import cn.cqxy.newec.common.base.response.R;
import cn.hutool.core.util.StrUtil;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 仅绑定账号接口
 */
@RestController
@RequestMapping("/brand/account/only-bind")
public class AccountOnlyBindController {

    @Resource
    private AccountOnlyBindService accountOnlyBindService;

    @PostMapping
    public R<List<RichBrandAccount>> onlyBind(@RequestBody AccountOnlyBindRequest reqData) {
        if (reqData == null) {
            return R.fail(BaseEnums.FAILURE_PARAMS, "参数不能为空", null);
        }

        String platformType = reqData.getPlatformType();
        String accountIds = reqData.getAccountIds();
        if (StrUtil.isBlank(platformType)) {
            return R.fail(BaseEnums.FAILURE_PARAMS, "平台类型不能为空", null);
        }
        if (StrUtil.isBlank(accountIds)) {
            return R.fail(BaseEnums.FAILURE_PARAMS, "账号ID不能为空", null);
        }

        return R.ok("绑定成功", accountOnlyBindService.onlyBind(platformType, reqData.getAccountItems()));
    }

    @PostMapping("/unbind")
    public R<List<RichBrandAccount>> unbind(@RequestBody AccountOnlyBindRequest reqData) {
        if (reqData == null) {
            return R.fail(BaseEnums.FAILURE_PARAMS, "参数不能为空", null);
        }

        String platformType = reqData.getPlatformType();
        String accountIds = reqData.getAccountIds();
        if (StrUtil.isBlank(platformType)) {
            return R.fail(BaseEnums.FAILURE_PARAMS, "平台类型不能为空", null);
        }
        if (StrUtil.isBlank(accountIds)) {
            return R.fail(BaseEnums.FAILURE_PARAMS, "账号ID不能为空", null);
        }

        return R.ok("取消绑定成功", accountOnlyBindService.unbind(platformType, accountIds));
    }
}
