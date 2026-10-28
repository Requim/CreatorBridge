package cn.cqxy.newec.brand.controller;

import cn.cqxy.newec.brand.entity.RichBrandContentPublic;
import cn.cqxy.newec.brand.service.PublicContentService;
import cn.cqxy.newec.brand.vo.RichBrandContentPublicVo;
import cn.cqxy.newec.common.base.mvc.BaseController;
import cn.cqxy.newec.common.base.response.R;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.*;

/**
 * @author 12515
 * @version 1.0
 * @date 2025/12/29 10:36
 * @description: TODO
 */
@Slf4j
@RestController
@RequestMapping(value = "/brand/content/public")
public class PublicContentController extends BaseController<RichBrandContentPublic, RichBrandContentPublicVo, PublicContentService> {
    public PublicContentController(PublicContentService service) {
        super(service);
    }


   // @Autowired
   // private  PublicContentService publicContentService;

    @ResponseBody
    @RequestMapping(value = "/image")
    public R<Object>  publicImage( @RequestBody HashMap<String, Object> params) {
       return service.publicImageTask( params);
    }

    @ResponseBody
    @RequestMapping(value = "/video")
    public R<Object>  publicVideo( @RequestBody HashMap<String, Object> params) {
        return service.publicVideoTask( params);
    }


    /**
     * 根据详情id进行发布
     * @param params
     * @return
     */
    @ResponseBody
    @RequestMapping(value = "/publicByDetailId")
    public R<Object>  publicByDetailId( @RequestBody HashMap<String, Object> params) {
        return service.publicByDetailId( params);
    }

    /**
     * 获取话题
     * @param params
     * @return
     */
    @ResponseBody
    @RequestMapping(value = "/getTopic")
    public R<Object>  getTopic( @RequestBody HashMap<String, Object> params) {
      return   service.getTopic( params);
    }


    /**
     * 润色标题
     * @param params
     * @return
     */
    @ResponseBody
    @RequestMapping(value = "/polishTitle")
    public R<Object>  polishTitle( @RequestBody HashMap<String, Object> params) {

        return  service.polishTitle( params);
    }

    /**
     * 润色内容
     * @param params
     * @return
     */
    @ResponseBody
    @RequestMapping(value = "/polishContent")
    public R<Object>  polishContent( @RequestBody HashMap<String, Object> params) {
        return   service.polishContent( params);
    }

    @ResponseBody
    @RequestMapping(value = "/getKeywordTopicExtract")
    public R<Object>  getKeywordTopicExtract( @RequestBody HashMap<String, Object> params) {
        return   R.ok(service.getKeywordTopicExtract( params));
    }

}
