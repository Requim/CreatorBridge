package cn.cqxy.newec.brand.controller;

import cn.cqxy.newec.brand.entity.RichBrandContentPublicDetails;
import cn.cqxy.newec.brand.service.RichBrandContentPublicDetailsService;
import cn.cqxy.newec.brand.vo.RichBrandContentPublicDetailsVo;
import cn.cqxy.newec.common.base.mvc.BaseController;
import cn.cqxy.newec.common.base.response.R;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;

/**
 * (RichBrandContentPublicDetails)表控制层
 *
 * @author makejava
 * @since 2026-01-06 14:30:21
 */
@RestController
@RequestMapping("/brand/content/publicDetails")
public class RichBrandContentPublicDetailsController extends BaseController<RichBrandContentPublicDetails, RichBrandContentPublicDetailsVo,RichBrandContentPublicDetailsService> {
   
   public RichBrandContentPublicDetailsController(RichBrandContentPublicDetailsService service) {
        super(service);
    }

}

