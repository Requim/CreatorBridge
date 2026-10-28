package cn.cqxy.newec.brand.service;

import cn.cqxy.newec.brand.bo.account.AccountOnlyBindRequest;
import cn.cqxy.newec.brand.entity.account.RichBrandAccount;

import java.util.List;

/**
 * 仅绑定账号业务
 */
public interface AccountOnlyBindService {
    List<RichBrandAccount> onlyBind(String platformType, String accountIds);
    List<RichBrandAccount> onlyBind(String platformType, List<AccountOnlyBindRequest.AccountItem> accountItems);

    List<RichBrandAccount> unbind(String platformType, String accountIds);
}
