package cn.cqxy.newec.brand.controller;

import cn.cqxy.newec.brand.entity.RichBrandContentPublic;
import cn.cqxy.newec.brand.entity.RichBrandSysUser;
import cn.cqxy.newec.brand.service.PublicContentService;
import cn.cqxy.newec.brand.service.RichBrandContentPublicDetailsService;
import cn.cqxy.newec.brand.service.RichBrandSysUserService;
import cn.cqxy.newec.brand.vo.RichBrandContentPublicVo;
import cn.cqxy.newec.brand.vo.RichBrandSysUserVo;
import cn.cqxy.newec.common.base.mvc.BaseController;
import cn.cqxy.newec.common.base.response.R;
import cn.cqxy.newec.utils.SecurityUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;

/**
 * @author 12515
 * @version 1.0
 * @date 2026/3/18 16:44
 * @description: TODO
 */
@Slf4j
@RestController
@RequestMapping("/brand/sysUser")
public class RichBrandSysUserController extends BaseController<RichBrandSysUser, RichBrandSysUserVo, RichBrandSysUserService> {
    public RichBrandSysUserController(RichBrandSysUserService service) {
        super(service);
    }

    @Autowired
    private RichBrandSysUserService richSysUserService;
    @GetMapping("/getCurrentUser")
    public R<HashMap<String, Object>> getCurrentUser() {
        Long currentUserId = SecurityUtil.getCurrentUserId();
        RichBrandSysUser byId = richSysUserService.getById(currentUserId);
        HashMap<String, Object> result = new HashMap<>();
        result.put("userName", byId.getUserName());
        result.put("userId", byId.getId());
        result.put("userAccount", byId.getAccount());
        return R.ok(result);
    }
}
